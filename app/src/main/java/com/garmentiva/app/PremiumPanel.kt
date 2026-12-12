package com.garmentiva.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.unit.dp

enum class PremiumStatus { IDLE, LOADING, READY, UNAVAILABLE, PENDING, UNVERIFIED, RESTORED, FAILED }
data class PremiumState(val status: PremiumStatus = PremiumStatus.IDLE, val price: String? = null, val detail: String? = null)
interface PremiumController {
    val available: Boolean
    val activityOwned: Boolean get() = false
    val state: State<PremiumState>
    fun connect()
    fun restore()
    fun close()
    fun resume() = Unit
    fun pause() = Unit
}

/** Store receipts never constitute a verified entitlement. No local unlock exists. */
@Composable fun PremiumPanel(controller: PremiumController = rememberPremiumController()) {
    Heading(s(R.string.premium))
    Text(s(R.string.premium_detail))
    if (!controller.available) return
    val state by controller.state
    DisposableEffect(controller) { onDispose { if (!controller.activityOwned) controller.close() } }
    Column(Modifier.testTag("premium-panel"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s(R.string.premium_qa_notice))
        val message = when (state.status) {
            PremiumStatus.IDLE -> R.string.premium_load_hint
            PremiumStatus.LOADING -> R.string.premium_loading
            PremiumStatus.READY -> R.string.premium_verification_required
            PremiumStatus.UNAVAILABLE -> R.string.premium_store_unavailable
            PremiumStatus.PENDING -> R.string.premium_pending
            PremiumStatus.UNVERIFIED -> R.string.premium_unverified
            PremiumStatus.RESTORED -> R.string.premium_restore_complete
            PremiumStatus.FAILED -> R.string.premium_failed
        }
        Text(s(message), Modifier.testTag("premium-status"))
        state.detail?.let { Text(it) }
        state.price?.let { Text(s(R.string.premium_store_price, it)) }
        OutlinedButton(onClick = controller::connect, enabled = state.status != PremiumStatus.LOADING,
            modifier = Modifier.testTag("premium-connect")) { Text(s(R.string.premium_load)) }
        OutlinedButton(onClick = controller::restore, enabled = state.status == PremiumStatus.READY || state.status == PremiumStatus.RESTORED || state.status == PremiumStatus.UNVERIFIED,
            modifier = Modifier.testTag("premium-restore")) { Text(s(R.string.premium_restore)) }
        Button(onClick = {}, enabled = false, modifier = Modifier.testTag("premium-buy")) { Text(s(R.string.premium_buy_blocked)) }
    }
}

@Composable private fun rememberPremiumController(): PremiumController {
    val context = LocalContext.current
    return remember(context) { (context as? MainActivity)?.premiumController ?: createPremiumController(context) }
}
