package com.garmentiva.billing.amazon

import org.junit.Assert.*
import org.junit.Test

class ReceiptInboxTest {
    private fun receipt(user: String = "u", id: String = "r", sku: String = "test.sku", cancelled: Boolean = false) = UnverifiedReceipt(user, id, sku, cancelled)
    @Test fun noCustomerNeverAccepts() { assertFalse(ReceiptInbox("test.sku").accept(receipt())) }
    @Test fun duplicatesAreNotForwardedTwice() {
        val inbox = ReceiptInbox("test.sku"); inbox.switchCustomer("u")
        assertTrue(inbox.accept(receipt())); assertFalse(inbox.accept(receipt())); assertEquals(1, inbox.pending().size)
    }
    @Test fun accountChangeDropsPriorUnverifiedReceipts() {
        val inbox = ReceiptInbox("test.sku"); inbox.switchCustomer("u"); inbox.accept(receipt()); inbox.switchCustomer("v")
        assertTrue(inbox.pending().isEmpty()); assertFalse(inbox.accept(receipt()))
    }
    @Test fun wrongSkuBlankAndWrongCustomerRejected() {
        val inbox = ReceiptInbox("test.sku"); inbox.switchCustomer("u")
        assertFalse(inbox.accept(receipt(sku="other"))); assertFalse(inbox.accept(receipt(id=""))); assertFalse(inbox.accept(receipt(user="v")))
    }
    @Test fun cancellationSupersedesButCannotBeReversedByStaleSuccess() {
        val inbox = ReceiptInbox("test.sku"); inbox.switchCustomer("u"); inbox.accept(receipt())
        assertTrue(inbox.accept(receipt(cancelled=true))); assertFalse(inbox.accept(receipt())); assertTrue(inbox.pending().single().cancelled)
    }
    @Test fun approvedConfigurationDefaultsDisabled() {
        val product = ApprovedAmazonProduct("garmentiva_premium_lifetime")
        assertFalse(product.ownerApproved); assertFalse(product.verificationServiceReady)
        assertFalse(product.sandboxPurchaseTesting)
        assertThrows(IllegalArgumentException::class.java) { ApprovedAmazonProduct("bad sku") }
    }
    @Test fun disconnectedBridgeCannotStartPurchaseOrRestore() {
        val events = mutableListOf<StoreEvent>()
        val bridge = AmazonIapBridge(ApprovedAmazonProduct("test.sku"), events::add)
        bridge.purchase(); bridge.restore()
        assertEquals(listOf(StoreEvent.Unavailable("PURCHASE_NOT_READY"), StoreEvent.Unavailable("RESTORE_NOT_READY")), events)
        assertTrue(bridge.pendingVerification().isEmpty())
    }
}
