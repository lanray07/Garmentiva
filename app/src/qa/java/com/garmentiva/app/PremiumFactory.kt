package com.garmentiva.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import com.garmentiva.billing.amazon.*
import com.garmentiva.core.BindingEvidenceEnvelope
import com.amazon.device.drm.LicensingService
import org.json.JSONObject
import java.util.concurrent.Executors

/** Actual Amazon SDK in the isolated QA app. A missing verifier prevents purchases. */
fun createPremiumController(context: Context): PremiumController = AmazonPremiumController(context.applicationContext, context is MainActivity)

private class AmazonPremiumController(private val context: Context, override val activityOwned: Boolean) : PremiumController {
    override val available = true
    override val state = mutableStateOf(PremiumState())
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var active = true
    private var connected = false
    @Volatile private var foreground = true
    private var sandbox: Boolean? = null
    @Volatile private var customer: String? = null
    private val evidenceExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var evidenceStage = "GVE-01"
    override val evidenceFailureCode: String get() = evidenceStage
    private var checkoutOwner: QaReceiptPump.RestoreOwner? = null
    private var checkoutVerifiedAt = 0L
    private val checkoutRevision = mutableStateOf(0)
    private var restoreOwner: QaReceiptPump.RestoreOwner? = null
    private var restoreCorrelation: String? = null
    private var purchaseOwner: QaReceiptPump.RestoreOwner? = null
    private val commercial = context.packageName == "com.garmentiva.app" && context.resources.getBoolean(R.bool.commercial_lat)
    private val checkout = commercial && context.resources.getBoolean(R.bool.billing_checkout_enabled)
    override val reportsAllowed: Boolean get() { state.value; return !commercial || (sandbox == false && pump?.reportsAllowed() == true) }
    private fun permit(owner: QaReceiptPump.RestoreOwner?): Boolean = runCatching { owner != null && owner.credential.current() &&
        bridge.customerObservation()?.customer == customer &&
        LatInstallation.permit(context).allows(owner.account, customer, owner.customer,
            LicensingService.getAppstoreSDKMode(), LatInstallation.trusted(context), System.currentTimeMillis() / 1000) }.getOrDefault(false)
    override val purchaseAllowed: Boolean get() { checkoutRevision.value; return checkout && sandbox == false && state.value.status == PremiumStatus.READY &&
        android.os.SystemClock.elapsedRealtime() - checkoutVerifiedAt in 0..60_000 && permit(checkoutOwner) }
    private fun clearRestore() { restoreOwner = null; restoreCorrelation = null }
    private var pump: QaReceiptPump? = null
    private fun verifier() = pump ?: QaReceiptPump(context,
        notifyFulfilled = if (commercial) { proof -> bridge.reportFulfilled(proof) } else null,
        accessChanged = { enabled -> if (active && commercial) state.value = state.value.copy(
            status = if (enabled) PremiumStatus.ACTIVE else PremiumStatus.UNVERIFIED) }).also { pump = it }
    private val timeout = Runnable { if (active && state.value.status == PremiumStatus.LOADING) state.value = PremiumState(PremiumStatus.UNAVAILABLE) }
    private val bridge: AmazonIapBridge = AmazonIapBridge(ApprovedAmazonProduct("garmentiva_premium_lifetime", ownerApproved = true, verificationServiceReady = checkout)) { event ->
        handler.post {
            if (active) {
                when (event) {
                    is StoreEvent.SandboxStatus -> {
                        sandbox = event.enabled
                        if (event.enabled) { purchaseOwner = null; clearRestore(); pump?.pause() }
                    }
                    is StoreEvent.CustomerChanged -> {
                        checkoutOwner = null
                        customer = event.customer; purchaseOwner = null; clearRestore(); pump?.customerChanged(customer)
                        state.value = PremiumState(PremiumStatus.LOADING)
                    }
                    is StoreEvent.ProductAvailable -> {
                        state.value = PremiumState(PremiumStatus.READY, event.localizedPrice)
                        if (foreground && sandbox == false) {
                            verifier().resume(customer)
                            if (checkout) verifier().prepareRestore { owner ->
                                checkoutOwner = if (active && foreground && permit(owner)) owner else null
                                checkoutVerifiedAt = android.os.SystemClock.elapsedRealtime()
                                checkoutRevision.value++
                            }
                        }
                    }
                    is StoreEvent.Unavailable -> { clearRestore(); state.value = PremiumState(PremiumStatus.UNAVAILABLE) }
                    is StoreEvent.AwaitingVerification -> {
                        if (event.restoreCorrelation != null && event.restoreCorrelation == restoreCorrelation) {
                            restoreOwner?.let { verifier().accept(event.receipt, it) }
                            state.value = PremiumState(PremiumStatus.UNVERIFIED, state.value.price)
                        } else if (event.restoreCorrelation == null) {
                            purchaseOwner?.let { verifier().accept(event.receipt, it) }
                        }
                    }
                    is StoreEvent.RestoreComplete -> if (event.restoreCorrelation != null && event.restoreCorrelation == restoreCorrelation) {
                        clearRestore()
                        state.value = state.value.copy(status = if (bridgeHasPending()) PremiumStatus.UNVERIFIED else PremiumStatus.RESTORED)
                    }
                    is StoreEvent.PurchaseStatus -> state.value = state.value.copy(status = when (event.status) {
                        "PENDING" -> PremiumStatus.PENDING
                        "SUCCESSFUL", "ALREADY_PURCHASED" -> PremiumStatus.UNVERIFIED
                        else -> PremiumStatus.FAILED
                    })
                }
            }
        }
    }
    override fun purchase() {
        if (!purchaseAllowed) return
        val expectedCustomer = customer
        verifier().prepareRestore { owner ->
            if (active && foreground && purchaseAllowed && permit(owner) && owner != null && owner.customer == expectedCustomer && customer == expectedCustomer) {
                purchaseOwner = owner; bridge.purchase()
            }
        }
    }
    override fun exportBindingEvidence(uri: Uri, completed: (Boolean) -> Unit) {
        val expectedCustomer = customer
        evidenceStage = "GVE-01"
        if (!active || !commercial || expectedCustomer.isNullOrBlank() || uri.scheme != "content") { completed(false); return }
        val resumeDeadline = android.os.SystemClock.elapsedRealtime() + 10_000
        // SAF results may precede onResume. Defer store work until the Activity
        // resumes; never remove the foreground requirement or reuse a stale ID.
        fun afterResume() {
            evidenceStage = "GVE-02"
            if (!active || customer != expectedCustomer) { completed(false); return }
            if (!foreground) {
                if (android.os.SystemClock.elapsedRealtime() < resumeDeadline) handler.postDelayed(::afterResume, 100)
                else completed(false)
                return
            }
            collectBindingEvidence(uri, expectedCustomer, completed)
        }
        handler.post(::afterResume)
    }
    private fun collectBindingEvidence(uri: Uri, expectedCustomer: String, completed: (Boolean) -> Unit) {
        bridge.refreshCustomer() // Require a new actual SDK response, not a cached customer.
        evidenceExecutor.execute {
            val saved = runCatching {
                evidenceStage = "GVE-03"
                var observed: StoreCustomerObservation? = null
                for (attempt in 0 until 40) {
                    check(active && foreground && customer == expectedCustomer)
                    observed = bridge.customerObservation()
                    if (observed != null) break
                    Thread.sleep(250)
                }
                val observation = checkNotNull(observed)
                check(observation.customer == expectedCustomer)
                evidenceStage = "GVE-04"
                check(active && foreground && customer == expectedCustomer && LicensingService.getAppstoreSDKMode() == "PRODUCTION" && LatInstallation.trusted(context))
                evidenceStage = "GVE-05"
                val credential = checkNotNull(QaBillingCredential.capture(context))
                val session = checkNotNull(QaBillingTransport().session(credential))
                val body = JSONObject().put("format", 1).put("environment", "lat").put("package", context.packageName)
                    .put("account_sha256", session.account).put("sdk_customer", expectedCustomer).put("sdk_mode", "PRODUCTION")
                    .put("device_certificate_sha256", LatInstallation.certificate(context)).put("installed_from_amazon", true)
                    .put("observed_at", observation.observedAtSeconds)
                val plain = body.toString().toByteArray(Charsets.UTF_8)
                evidenceStage = "GVE-06"
                val sealed = try { BindingEvidenceEnvelope.encrypt(plain, context.assets.open("binding-evidence-recipient.der").use { it.readBytes() }) }
                    finally { plain.fill(0) }
                try {
                    evidenceStage = "GVE-07"
                    check(active && foreground && customer == expectedCustomer && credential.current() && LatInstallation.trusted(context) &&
                        bridge.customerObservation() == observation)
                    evidenceStage = "GVE-08"
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(sealed); it.flush() }
                } finally { sealed.fill(0) }
                true
            }.getOrDefault(false)
            handler.post { if (active) completed(saved) }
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
    override fun pause() { foreground = false; checkoutOwner = null; clearRestore(); pump?.pause() }
    override fun close() { active = false; checkoutOwner = null; evidenceExecutor.shutdownNow(); purchaseOwner = null; handler.removeCallbacksAndMessages(null); pump?.close(); pump = null; clearRestore(); state.value = PremiumState() }
}
