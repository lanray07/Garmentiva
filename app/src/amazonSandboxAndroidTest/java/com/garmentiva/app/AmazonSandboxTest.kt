package com.garmentiva.app

import androidx.test.platform.app.InstrumentationRegistry
import com.amazon.device.drm.LicensingService
import com.garmentiva.billing.amazon.*
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*
import org.junit.Test
import org.junit.Before
import org.junit.After
import androidx.test.core.app.ActivityScenario

/** Opt-in Fire App Tester check. No real purchase is ever permitted. */
class AmazonSandboxTest {
    private lateinit var scenario: ActivityScenario<MainActivity>
    @Before fun foregroundQaActivity() { scenario = ActivityScenario.launch(MainActivity::class.java) }
    @After fun closeQaActivity() { scenario.close() }
    private val events = CopyOnWriteArrayList<StoreEvent>()
    private fun waitUntil(predicate: () -> Boolean) {
        val end = System.currentTimeMillis() + 30_000
        while (!predicate() && System.currentTimeMillis() < end) Thread.sleep(100)
        val diagnostics = events.map { if (it is StoreEvent.Unavailable) "Unavailable:" + it.reason else it.javaClass.simpleName }
        assertTrue("Expected sandbox SDK callback was not received; events=" + diagnostics, predicate())
    }
    private fun connect(allowTestPurchase: Boolean = false): AmazonIapBridge {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        val bridge = AmazonIapBridge(ApprovedAmazonProduct("garmentiva_premium_lifetime", ownerApproved = true,
            sandboxPurchaseTesting = allowTestPurchase), events::add)
        instrumentation.runOnMainSync { bridge.connect(context) }
        waitUntil { events.any { it is StoreEvent.ProductAvailable } }
        assertEquals("SANDBOX", LicensingService.getAppstoreSDKMode())
        assertTrue(events.any { it == StoreEvent.SandboxStatus(true) })
        return bridge
    }
    @Test fun actualSandboxDiscoveryAndRestoreCallbacks() {
        val bridge = connect()
        val product = events.filterIsInstance<StoreEvent.ProductAvailable>().single()
        assertEquals("garmentiva_premium_lifetime", product.sku)
        assertTrue(product.localizedPrice.isNotBlank())
        InstrumentationRegistry.getInstrumentation().runOnMainSync { bridge.restore() }
        waitUntil { StoreEvent.RestoreComplete in events }
        // Receipt presence does not grant entitlement; there is no unlock API.
    }
    @Test fun actualSandboxCannotPurchaseWithoutVerifierOrExplicitTestGate() {
        val bridge = connect()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { bridge.purchase() }
        assertTrue(events.contains(StoreEvent.Unavailable("PURCHASE_NOT_READY")))
        assertFalse(events.any { it is StoreEvent.PurchaseStatus })
    }
}
