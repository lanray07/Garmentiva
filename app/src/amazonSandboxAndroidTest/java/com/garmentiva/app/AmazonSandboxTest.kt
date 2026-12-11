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
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle
import com.amazon.device.iap.PurchasingService
import com.amazon.device.iap.model.FulfillmentResult
import android.accessibilityservice.AccessibilityServiceInfo

/** Opt-in Fire App Tester check. No real purchase is ever permitted. */
class AmazonSandboxTest {
    private lateinit var scenario: ActivityScenario<MainActivity>
    @Before fun foregroundQaActivity() { scenario = ActivityScenario.launch(MainActivity::class.java) }
    @After fun closeQaActivity() {
        // Cancel only our own unfinished App Tester dialog; preserve other test apps.
        if (LicensingService.getAppstoreSDKMode() == "SANDBOX") sandboxDialog()?.let { root ->
            root.findAccessibilityNodeInfosByText("Cancel").firstOrNull { it.text?.toString() == "Cancel" && it.isClickable }
                ?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        if (LicensingService.getAppstoreSDKMode() == "SANDBOX") closeSandboxCompletion()
        scenario.close()
    }
    private fun sdkRoots(): List<AccessibilityNodeInfo> {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val info = automation.serviceInfo
        val flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
            AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
        if ((info.flags and flags) != flags) { info.flags = info.flags or flags; automation.serviceInfo = info }
        return (listOfNotNull(automation.rootInActiveWindow) + automation.windows.mapNotNull { it.root })
            .distinctBy { it.windowId }
    }
    private fun sandboxDialog(): AccessibilityNodeInfo? {
        return sdkRoots().firstOrNull { root ->
            root.packageName?.toString() in setOf("com.amazon.sdktestclient", "com.garmentiva.app.qa") &&
                root.findAccessibilityNodeInfosByText("Garmentiva Premium").any { it.text?.toString() == "Garmentiva Premium" } &&
                root.findAccessibilityNodeInfosByText("Get Item").any { it.text?.toString() == "Get Item" && it.isClickable }
        }
    }
    private fun sandboxCompletion(): AccessibilityNodeInfo? {
        return sdkRoots().firstOrNull { root ->
            root.packageName?.toString() == "com.amazon.sdktestclient" &&
                (root.findAccessibilityNodeInfosByViewId("com.amazon.sdktestclient:id/thankyou_close_button").any { it.isClickable } ||
                    root.findAccessibilityNodeInfosByViewId("com.amazon.sdktestclient:id/error_message").any {
                        val message = it.text?.toString().orEmpty()
                        message == "You already own this item." || message.startsWith("This purchase cannot be completed because a previous purchase has not been fulfilled.")
                    })
        }
    }
    private fun closeSandboxCompletion() {
        val root = sandboxCompletion() ?: return
        assertEquals("SANDBOX", LicensingService.getAppstoreSDKMode())
        val close = root.findAccessibilityNodeInfosByText("Close").first { it.text?.toString() == "Close" && it.isClickable }
        assertTrue(close.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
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
        waitUntil { events.any { it is StoreEvent.ProductAvailable || it is StoreEvent.Unavailable } }
        assertTrue("No sandbox product callback: " + events.filterIsInstance<StoreEvent.Unavailable>().map { it.reason },
            events.any { it is StoreEvent.ProductAvailable })
        assertEquals("SANDBOX", LicensingService.getAppstoreSDKMode())
        assertTrue(events.any { it == StoreEvent.SandboxStatus(true) })
        closeSandboxCompletion()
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
    @Test fun actualSandboxPurchaseAndRestoreKeepReceiptUnverified() {
        var bridge = connect(allowTestPurchase = true)
        // Both this assertion and the bridge's per-call gate require the real SDK mode.
        assertEquals("SANDBOX", LicensingService.getAppstoreSDKMode())
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Reject only this QA SKU's old synthetic receipts as unavailable. This is
        // negative test-fixture cleanup, never FULFILLED or an entitlement grant.
        instrumentation.runOnMainSync { bridge.restore() }
        waitUntil { events.contains(StoreEvent.RestoreComplete) }
        instrumentation.runOnMainSync {
            assertEquals("com.garmentiva.app.qa", instrumentation.targetContext.packageName)
            assertEquals("SANDBOX", LicensingService.getAppstoreSDKMode())
            bridge.pendingVerification().forEach {
                assertEquals("garmentiva_premium_lifetime", it.sku)
                PurchasingService.notifyFulfillment(it.receiptId, FulfillmentResult.UNAVAILABLE)
            }
        }
        events.clear()
        bridge = connect(allowTestPurchase = true)
        sandboxDialog()?.let { root ->
            val cancel = root.findAccessibilityNodeInfosByText("Cancel").first { it.text?.toString() == "Cancel" && it.isClickable }
            assertTrue(cancel.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            waitUntil { sandboxDialog() == null }
        }
        instrumentation.runOnMainSync { bridge.purchase() }
        captureQa("premium-sandbox-purchase-requested.png")
        waitUntil { events.any { it is StoreEvent.PurchaseStatus } || sandboxDialog() != null }
        if (events.none { it is StoreEvent.PurchaseStatus }) {
            assertEquals("SANDBOX", LicensingService.getAppstoreSDKMode())
            val button = sandboxDialog()!!.findAccessibilityNodeInfosByText("Get Item")
                .first { it.text?.toString() == "Get Item" && it.isClickable }
            assertTrue(button.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        }
        waitUntil { events.any { it is StoreEvent.PurchaseStatus } || sandboxCompletion() != null }
        sandboxCompletion()?.let {
            captureQa("premium-sandbox-purchase-result.png")
            closeSandboxCompletion()
        }
        waitUntil { events.any { it is StoreEvent.PurchaseStatus } }
        val status = events.filterIsInstance<StoreEvent.PurchaseStatus>().last().status
        instrumentation.sendStatus(2, Bundle().apply { putString("garmentiva_sandbox_purchase_status", status) })
        assertTrue("Sandbox purchase status: " + status, status in setOf("SUCCESSFUL", "ALREADY_PURCHASED"))
        waitUntil { events.any { it is StoreEvent.AwaitingVerification } }
        if (status == "SUCCESSFUL") instrumentation.runOnMainSync { bridge.restore() }
        waitUntil { events.contains(StoreEvent.RestoreComplete) }
        instrumentation.runOnMainSync {
            assertTrue(bridge.pendingVerification().any { it.sku == "garmentiva_premium_lifetime" && !it.cancelled })
        }
        // The adapter never grants access or sends a FULFILLED acknowledgement.
        captureQa("premium-sandbox-unverified-after-restore.png")
        instrumentation.runOnMainSync {
            assertEquals("SANDBOX", LicensingService.getAppstoreSDKMode())
            bridge.pendingVerification().forEach {
                assertEquals("garmentiva_premium_lifetime", it.sku)
                PurchasingService.notifyFulfillment(it.receiptId, FulfillmentResult.UNAVAILABLE)
            }
        }
    }
}
