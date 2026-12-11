package com.garmentiva.billing.amazon

import org.junit.Assert.*
import org.junit.Test

/** Synthetic protocol tests, not SDK fulfilment or live receipt evidence. */
class VerifiedFulfilmentTest {
    private val receipt = UnverifiedReceipt("customer", "receipt", "sku", false)
    private var owner: Pair<String, String>? = "account" to "customer"
    private var value: VerifiedDelivery? = VerifiedDelivery("receipt", "sku", "account", "customer", "lat")
    private val calls = mutableListOf<String>()
    private var deliver = true
    private var changeDuringDelivery = false
    private var ackFails = false
    private fun coordinator() = VerifiedFulfilment("sku", "lat", { owner },
        { calls += "verify"; value },
        { calls += "deliver"; if (changeDuringDelivery) owner = null; deliver },
        { calls += "notify" },
        { calls += "ack"; if (ackFails) throw IllegalStateException() })

    @Test fun commitsDeliveryBeforeNotifyAndAck() {
        assertEquals(VerifiedFulfilment.Result.CLIENT_REPORTED, coordinator().process(receipt))
        assertEquals(listOf("verify", "deliver", "notify", "ack"), calls)
    }
    @Test fun noVerificationMeansNoDeliveryOrFulfilment() {
        value = null
        assertEquals(VerifiedFulfilment.Result.RETRY, coordinator().process(receipt))
        assertEquals(listOf("verify"), calls)
    }
    @Test fun undeliveredContentCannotBeFulfilled() {
        deliver = false
        assertEquals(VerifiedFulfilment.Result.RETRY, coordinator().process(receipt))
        assertEquals(listOf("verify", "deliver"), calls)
    }
    @Test fun accountSwitchDuringDeliveryBlocksNotify() {
        changeDuringDelivery = true
        assertEquals(VerifiedFulfilment.Result.BLOCKED, coordinator().process(receipt))
        assertEquals(listOf("verify", "deliver"), calls)
    }
    @Test fun wrongIdentityOrEnvironmentCannotDeliver() {
        val original = value!!
        for (wrong in listOf(original.copy(account="other"), original.copy(customer="other"),
            original.copy(receipt="other"), original.copy(sku="other"), original.copy(environment="production"))) {
            calls.clear(); value = wrong
            assertEquals(VerifiedFulfilment.Result.BLOCKED, coordinator().process(receipt))
            assertEquals(listOf("verify"), calls)
        }
    }
    @Test fun cancelledOrDifferentCustomerNeverVerified() {
        for (wrong in listOf(receipt.copy(cancelled=true), receipt.copy(customer="other"), receipt.copy(sku="other")))
            assertEquals(VerifiedFulfilment.Result.BLOCKED, coordinator().process(wrong))
        assertTrue(calls.isEmpty())
    }
    @Test fun lostAckRetriesIdempotentDelivery() {
        ackFails = true
        assertEquals(VerifiedFulfilment.Result.RETRY, coordinator().process(receipt))
        ackFails = false
        assertEquals(VerifiedFulfilment.Result.CLIENT_REPORTED, coordinator().process(receipt))
        assertEquals(listOf("verify", "deliver", "notify", "ack", "verify", "deliver", "notify", "ack"), calls)
    }
}
