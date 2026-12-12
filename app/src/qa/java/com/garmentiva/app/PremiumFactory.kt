package com.garmentiva.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import com.garmentiva.billing.amazon.*

/** Actual Amazon SDK in the isolated QA app. A missing verifier prevents purchases. */
fun createPremiumController(context: Context): PremiumController = AmazonPremiumController(context.applicationContext, context is MainActivity)

private class AmazonPremiumController(private val context: Context, override val activityOwned: Boolean) : PremiumController {
    override val available = true
    override val state = mutableStateOf(PremiumState())
    private val handler = Handler(Looper.getMainLooper())
    private var active = true
    private var connected = false
    private var foreground = true
    private var sandbox: Boolean? = null
    private var customer: String? = null
    private var restoreOwner: QaReceiptPump.RestoreOwner? = null
    private var restoreCorrelation: String? = null
    private fun clearRestore() { restoreOwner = null; restoreCorrelation = null }
    private var pump: QaReceiptPump? = null
    private fun verifier() = pump ?: QaReceiptPump(context).also { pump = it }
    private val timeout = Runnable { if (active && state.value.status == PremiumStatus.LOADING) state.value = PremiumState(PremiumStatus.UNAVAILABLE) }
    private val bridge: AmazonIapBridge = AmazonIapBridge(ApprovedAmazonProduct("garmentiva_premium_lifetime", ownerApproved = true, verificationServiceReady = false)) { event ->
        handler.post {
            if (active) {
                when (event) {
                    is StoreEvent.SandboxStatus -> {
                        sandbox = event.enabled
                        if (event.enabled) { clearRestore(); pump?.pause() }
                    }
                    is StoreEvent.CustomerChanged -> {
                        customer = event.customer; clearRestore(); pump?.customerChanged(customer)
                        state.value = PremiumState(PremiumStatus.LOADING)
                    }
                    is StoreEvent.ProductAvailable -> {
                        state.value = PremiumState(PremiumStatus.READY, event.localizedPrice)
                        if (foreground && sandbox == false) verifier().resume(customer)
                    }
                    is StoreEvent.Unavailable -> { clearRestore(); state.value = PremiumState(PremiumStatus.UNAVAILABLE) }
                    is StoreEvent.AwaitingVerification -> {
                        if (event.restoreCorrelation != null && event.restoreCorrelation == restoreCorrelation) {
                            restoreOwner?.let { verifier().accept(event.receipt, it) }
                            state.value = PremiumState(PremiumStatus.UNVERIFIED, state.value.price)
                        }
                    }
                    is StoreEvent.RestoreComplete -> if (event.restoreCorrelation != null && event.restoreCorrelation == restoreCorrelation) {
                        clearRestore()
                        state.value = state.value.copy(status = if (bridgeHasPending()) PremiumStatus.UNVERIFIED else PremiumStatus.RESTORED)
                    }
                    is StoreEvent.PurchaseStatus -> state.value = state.value.copy(status = if (event.status == "PENDING") PremiumStatus.PENDING else if (event.status == "SUCCESSFUL") PremiumStatus.UNVERIFIED else PremiumStatus.FAILED)
                }
            }
        }
    }
    private fun bridgeHasPending(): Boolean = bridge.pendingVerification().isNotEmpty()
    init { bridge.prepare(context) }
    override fun connect() {
        active = true
        connected = true
        state.value = PremiumState(PremiumStatus.LOADING)
        handler.removeCallbacks(timeout); handler.postDelayed(timeout, 20_000)
        bridge.connect(context)
    }
    override fun restore() {
        active = true
        clearRestore()
        if (sandbox != false) {
            state.value = state.value.copy(status = PremiumStatus.UNVERIFIED,
                detail = context.getString(R.string.premium_verification_required))
            return
        }
        state.value = state.value.copy(status = PremiumStatus.LOADING)
        handler.removeCallbacks(timeout); handler.postDelayed(timeout, 20_000)
        val verification = verifier()
        verification.resume(customer)
        verification.prepareRestore { owner ->
            if (active) {
                if (owner == null) state.value = state.value.copy(status = PremiumStatus.UNVERIFIED,
                    detail = context.getString(R.string.auth_sign_in))
                else {
                    val correlation = java.util.UUID.randomUUID().toString()
                    restoreOwner = owner; restoreCorrelation = correlation
                    if (!bridge.restore(correlation)) clearRestore()
                }
            }
        }
    }
    override fun resume() {
        foreground = true
        if (active && connected) {
            pump?.pause(); clearRestore()
            state.value = state.value.copy(status = PremiumStatus.LOADING)
            handler.removeCallbacks(timeout); handler.postDelayed(timeout, 20_000)
            bridge.refreshCustomer()
        }
    }
    override fun pause() { foreground = false; clearRestore(); pump?.pause() }
    override fun close() { active = false; handler.removeCallbacksAndMessages(null); pump?.close(); pump = null; clearRestore(); state.value = PremiumState() }
}
