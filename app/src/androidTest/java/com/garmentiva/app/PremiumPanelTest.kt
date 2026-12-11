package com.garmentiva.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** UI state simulations are distinct from real Amazon transactions. */
class PremiumPanelTest {
    @get:Rule val compose = createComposeRule()
    private class TestController : PremiumController {
        override val available = true
        override val state = mutableStateOf(PremiumState())
        var restores = 0
        override fun connect() { state.value = PremiumState(PremiumStatus.LOADING) }
        override fun restore() { restores++; state.value = state.value.copy(status = PremiumStatus.LOADING) }
        override fun close() = Unit
    }
    @Test fun purchaseAndRestoreAreBlockedBeforeProductDiscovery() {
        val controller = TestController()
        compose.setContent { MaterialTheme { PremiumPanel(controller) } }
        compose.onNodeWithTag("premium-buy").assertIsNotEnabled()
        compose.onNodeWithTag("premium-restore").assertIsNotEnabled()
        compose.onNodeWithTag("premium-connect").performClick()
        compose.onNodeWithTag("premium-connect").assertIsNotEnabled()
        assertEquals(PremiumStatus.LOADING, controller.state.value.status)
    }
    @Test fun restoreStartsWithStorePriceButNeverEnablesPurchases() {
        val controller = TestController()
        controller.state.value = PremiumState(PremiumStatus.READY, "£4.99")
        compose.setContent { MaterialTheme { PremiumPanel(controller) } }
        compose.onNodeWithText("Store price: £4.99").assertExists()
        compose.onNodeWithTag("premium-buy").assertIsNotEnabled()
        compose.onNodeWithTag("premium-restore").performClick()
        compose.onNodeWithTag("premium-restore").assertIsNotEnabled()
        assertEquals(1, controller.restores)
    }
    @Test fun pendingUnverifiedRestoredAndFailureStatesCannotUnlockPremium() {
        val controller = TestController()
        compose.setContent { MaterialTheme { PremiumPanel(controller) } }
        for (status in listOf(PremiumStatus.PENDING, PremiumStatus.UNVERIFIED, PremiumStatus.RESTORED, PremiumStatus.FAILED)) {
            compose.runOnIdle { controller.state.value = PremiumState(status) }
            compose.onNodeWithTag("premium-status").assertExists()
            compose.onNodeWithTag("premium-buy").assertIsNotEnabled()
        }
    }
    @Test fun realQaStoreLookupTimesOutOrReportsUnavailableWithoutUnlocking() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        val controller = createPremiumController(context)
        compose.setContent { MaterialTheme { PremiumPanel(controller) } }
        compose.onNodeWithTag("premium-connect").performClick()
        compose.waitUntil(25_000) { controller.state.value.status != PremiumStatus.LOADING }
        // AOSP has no Amazon client; this is an unavailable-store check, not a purchase.
        assertEquals(PremiumStatus.UNAVAILABLE, controller.state.value.status)
        compose.onNodeWithTag("premium-buy").assertIsNotEnabled()
        compose.onNodeWithTag("premium-restore").assertIsNotEnabled()
        captureQa("premium-real-sdk-unavailable.png")
    }
}
