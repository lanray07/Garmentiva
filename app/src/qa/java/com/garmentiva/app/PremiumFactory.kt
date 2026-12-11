package com.garmentiva.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import com.garmentiva.billing.amazon.*

/** Actual Amazon SDK in the isolated QA app. A missing verifier prevents purchases. */
fun createPremiumController(context: Context): PremiumController = AmazonPremiumController(context.applicationContext)

private class AmazonPremiumController(private val context: Context) : PremiumController {
    override val available = true
    override val state = mutableStateOf(PremiumState())
    private val handler = Handler(Looper.getMainLooper())
    private var active = true
    private val timeout = Runnable { if (active && state.value.status == PremiumStatus.LOADING) state.value = PremiumState(PremiumStatus.UNAVAILABLE) }
    private val bridge: AmazonIapBridge = AmazonIapBridge(ApprovedAmazonProduct("garmentiva_premium_lifetime", ownerApproved = true, verificationServiceReady = false)) { event ->
        handler.post {
            if (active) {
                when (event) {
                    is StoreEvent.SandboxStatus -> Unit // No app purchase UI until verification exists.
                    is StoreEvent.CustomerChanged -> state.value = PremiumState(PremiumStatus.LOADING)
                    is StoreEvent.ProductAvailable -> state.value = PremiumState(PremiumStatus.READY, event.localizedPrice)
                    is StoreEvent.Unavailable -> state.value = PremiumState(PremiumStatus.UNAVAILABLE)
                    is StoreEvent.AwaitingVerification -> state.value = PremiumState(PremiumStatus.UNVERIFIED, state.value.price)
                    is StoreEvent.RestoreComplete -> if (bridgeHasPending()) state.value = state.value.copy(status = PremiumStatus.UNVERIFIED) else state.value = state.value.copy(status = PremiumStatus.RESTORED)
                    is StoreEvent.PurchaseStatus -> state.value = state.value.copy(status = if (event.status == "PENDING") PremiumStatus.PENDING else if (event.status == "SUCCESSFUL") PremiumStatus.UNVERIFIED else PremiumStatus.FAILED)
                }
            }
        }
    }
    private fun bridgeHasPending(): Boolean = bridge.pendingVerification().isNotEmpty()
    init { bridge.prepare(context) }
    override fun connect() {
        active = true
        state.value = PremiumState(PremiumStatus.LOADING)
        handler.removeCallbacks(timeout); handler.postDelayed(timeout, 20_000)
        bridge.connect(context)
    }
    override fun restore() {
        active = true
        state.value = state.value.copy(status = PremiumStatus.LOADING)
        handler.removeCallbacks(timeout); handler.postDelayed(timeout, 20_000)
        bridge.restore()
    }
    override fun close() { active = false; handler.removeCallbacksAndMessages(null); state.value = PremiumState() }
}
