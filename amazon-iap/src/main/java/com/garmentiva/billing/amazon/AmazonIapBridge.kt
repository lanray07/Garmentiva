package com.garmentiva.billing.amazon

import android.content.Context
import com.amazon.device.iap.PurchasingListener
import com.amazon.device.iap.PurchasingService
import com.amazon.device.iap.model.*
import com.amazon.device.drm.LicensingService

data class ApprovedAmazonProduct(val sku: String, val ownerApproved: Boolean = false, val verificationServiceReady: Boolean = false,
    val sandboxPurchaseTesting: Boolean = false) {
    init { require(sku.matches(Regex("[A-Za-z0-9_.-]{1,150}"))) }
}

sealed interface StoreEvent {
    data class Unavailable(val reason: String) : StoreEvent
    data class CustomerChanged(val customer: String?) : StoreEvent
    data class ProductAvailable(val sku: String, val title: String, val localizedPrice: String) : StoreEvent
    data class PurchaseStatus(val status: String) : StoreEvent
    data class AwaitingVerification(val receipt: UnverifiedReceipt, val restoreCorrelation: String? = null) : StoreEvent
    data class RestoreComplete(val restoreCorrelation: String? = null) : StoreEvent
    data class SandboxStatus(val enabled: Boolean) : StoreEvent
}

/**
 * Real SDK adapter for QA and the explicitly selected main-package LAT candidate.
 * Receipts never grant access. LAT fulfilment requires the caller's verified durable delivery.
 * Call on the main thread; marshal callback events to an authenticated verifier.
 * One process-wide SDK listener is supported. No credentials or prices are embedded.
 */
class AmazonIapBridge(private val product: ApprovedAmazonProduct, private val emit: (StoreEvent) -> Unit) : PurchasingListener {
    private val inbox = ReceiptInbox(product.sku)
    private var connected = false
    private var readyProduct = false
    private var userRequest: String? = null
    @Volatile private var observation: StoreCustomerObservation? = null
    fun customerObservation(): StoreCustomerObservation? = observation?.takeIf { it.fresh(android.os.SystemClock.elapsedRealtime()) }
    private data class Request(val operation: String, val customer: String, val restore: ReceiptRestoreBatch? = null)
    private val requests = mutableMapOf<String, Request>()
    private var restoring = false
    private var purchasing = false

    /** Register during Activity.onCreate, before the first onResume. No customer query. */
    fun prepare(context: Context): Boolean {
        if (!product.ownerApproved) { emit(StoreEvent.Unavailable("PRODUCT_NOT_APPROVED")); return false }
        val hasKey = try {
            context.assets.open("AppstoreAuthenticationKey.pem").use { it.readBytes().isNotEmpty() }
        } catch (_: Exception) { false }
        if (!hasKey) { emit(StoreEvent.Unavailable("APP_PUBLIC_KEY_MISSING")); return false }
        try {
            PurchasingService.registerListener(context.applicationContext, this)
            connected = true
            return true
        } catch (error: Exception) { connected = false; emit(StoreEvent.Unavailable("SDK_REGISTRATION_FAILED:" + error.javaClass.simpleName)); return false }
    }
    fun connect(context: Context) {
        if (!connected && !prepare(context)) return
        try {
            LicensingService.verifyLicense(context.applicationContext) {
                emit(StoreEvent.SandboxStatus(LicensingService.getAppstoreSDKMode() == "SANDBOX"))
            }
            // Initializing DRM identifies SDK mode; its asynchronous license response
            // is not an IAP entitlement and must not stall read-only store discovery.
            emit(StoreEvent.SandboxStatus(LicensingService.getAppstoreSDKMode() == "SANDBOX"))
            refreshCustomer()
        } catch (error: Exception) { connected = false; emit(StoreEvent.Unavailable("SDK_LICENSE_INITIALIZATION_FAILED:" + error.javaClass.simpleName)) }
    }

    fun refreshCustomer() {
        observation = null
        if (!connected) return
        try { userRequest = PurchasingService.getUserData().toString() }
        catch (_: Exception) { clearCustomer(); emit(StoreEvent.Unavailable("CUSTOMER_LOOKUP_FAILED")) }
    }

    private fun clearCustomer() {
        observation = null
        inbox.switchCustomer(null); requests.clear(); readyProduct = false; restoring = false; purchasing = false
        emit(StoreEvent.CustomerChanged(null))
    }

    override fun onUserDataResponse(response: UserDataResponse) {
        if (response.requestId.toString() != userRequest) return
        userRequest = null
        val customer = response.userData?.userId
        if (response.requestStatus != UserDataResponse.RequestStatus.SUCCESSFUL || customer.isNullOrBlank()) {
            clearCustomer(); emit(StoreEvent.Unavailable("CUSTOMER_UNAVAILABLE")); return
        }
        observation = StoreCustomerObservation(customer, System.currentTimeMillis() / 1000, android.os.SystemClock.elapsedRealtime())
        if (customer != inbox.customer) {
            requests.clear(); readyProduct = false; restoring = false; purchasing = false
            inbox.switchCustomer(customer); emit(StoreEvent.CustomerChanged(customer))
        }
        try { requests[PurchasingService.getProductData(setOf(product.sku)).toString()] = Request("product", customer) }
        catch (_: Exception) { emit(StoreEvent.Unavailable("PRODUCT_LOOKUP_FAILED")) }
    }

    override fun onProductDataResponse(response: ProductDataResponse) {
        val binding = requests.remove(response.requestId.toString()) ?: return
        if (binding.operation != "product" || binding.customer != inbox.customer) return
        val item = response.productData?.get(product.sku)
        readyProduct = response.requestStatus == ProductDataResponse.RequestStatus.SUCCESSFUL &&
            item?.productType == ProductType.ENTITLED && item.sku == product.sku && !item.price.isNullOrBlank() && !item.title.isNullOrBlank()
        if (readyProduct) emit(StoreEvent.ProductAvailable(item!!.sku, item.title, item.price))
        else emit(StoreEvent.Unavailable("PRODUCT_UNAVAILABLE"))
    }

    fun purchase() {
        val customer = inbox.customer
        if (!connected || !readyProduct || customer == null || purchasing || restoring) {
            emit(StoreEvent.Unavailable("PURCHASE_NOT_READY")); return
        }
        val permitted = product.verificationServiceReady ||
            (product.sandboxPurchaseTesting && LicensingService.getAppstoreSDKMode() == "SANDBOX")
        if (!permitted) {
            emit(StoreEvent.Unavailable("PURCHASE_NOT_READY")); return
        }
        try {
            purchasing = true
            requests[PurchasingService.purchase(product.sku).toString()] = Request("purchase", customer)
        } catch (_: Exception) { purchasing = false; emit(StoreEvent.PurchaseStatus("FAILED")) }
    }

    fun restore(correlation: String? = null): Boolean {
        val customer = inbox.customer
        if (!connected || customer == null || restoring || purchasing) {
            emit(StoreEvent.Unavailable("RESTORE_NOT_READY")); return false
        }
        val batch = ReceiptRestoreBatch(customer, correlation, product.sku)
        restoring = true
        return requestRestore(true, batch)
    }
    private fun requestRestore(reset: Boolean, batch: ReceiptRestoreBatch): Boolean {
        if (batch.customer != inbox.customer) { restoring = false; return false }
        return try {
            requests[PurchasingService.getPurchaseUpdates(reset).toString()] = Request("restore", batch.customer, batch)
            true
        } catch (_: Exception) { restoring = false; emit(StoreEvent.Unavailable("RESTORE_FAILED")); false }
    }
    private fun forward(customer: String?, receipt: Receipt?, batch: ReceiptRestoreBatch? = null) {
        if (customer == null || receipt == null || receipt.productType != ProductType.ENTITLED) return
        val unverified = UnverifiedReceipt(customer, receipt.receiptId, receipt.sku, receipt.isCanceled)
        val accepted = if (batch == null) inbox.accept(unverified) else batch.accept(unverified, inbox)
        if (accepted) emit(StoreEvent.AwaitingVerification(unverified, batch?.correlation))
    }
    override fun onPurchaseResponse(response: PurchaseResponse) {
        val binding = requests.remove(response.requestId.toString()) ?: return
        if (binding.operation != "purchase" || binding.customer != inbox.customer) return
        purchasing = false
        val responseCustomer = response.userData?.userId
        if (responseCustomer != null && responseCustomer != inbox.customer) {
            emit(StoreEvent.Unavailable("CUSTOMER_CHANGED")); refreshCustomer(); return
        }
        emit(StoreEvent.PurchaseStatus(response.requestStatus.name))
        if (response.requestStatus == PurchaseResponse.RequestStatus.SUCCESSFUL) {
            if (responseCustomer == null) { emit(StoreEvent.Unavailable("CUSTOMER_UNAVAILABLE")); refreshCustomer() }
            else forward(responseCustomer, response.receipt)
        }
        if (response.requestStatus == PurchaseResponse.RequestStatus.ALREADY_PURCHASED) restore()
    }
    override fun onPurchaseUpdatesResponse(response: PurchaseUpdatesResponse) {
        val binding = requests.remove(response.requestId.toString()) ?: return
        if (binding.operation != "restore" || binding.customer != inbox.customer) return
        val batch = binding.restore ?: return
        if (response.requestStatus != PurchaseUpdatesResponse.RequestStatus.SUCCESSFUL || response.userData?.userId != inbox.customer) {
            restoring = false; emit(StoreEvent.Unavailable("RESTORE_FAILED")); return
        }
        response.receipts.orEmpty().forEach { forward(response.userData.userId, it, batch) }
        if (response.hasMore()) requestRestore(false, batch)
        else { restoring = false; emit(StoreEvent.RestoreComplete(batch.correlation)) }
    }
    fun pendingVerification(): List<UnverifiedReceipt> = inbox.pending()

    /** Caller must first verify and durably deliver the exact receipt. Never use for App Tester. */
    fun reportFulfilled(delivery: VerifiedDelivery) {
        check(connected && product.ownerApproved && delivery.environment == "lat" &&
            delivery.customer == inbox.customer && delivery.sku == product.sku &&
            inbox.pending().any { it.receiptId == delivery.receipt && !it.cancelled } &&
            LicensingService.getAppstoreSDKMode() == "PRODUCTION")
        PurchasingService.notifyFulfillment(delivery.receipt, FulfillmentResult.FULFILLED)
    }
}
