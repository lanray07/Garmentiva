package com.garmentiva.billing.amazon

import org.junit.Assert.*
import org.junit.Test

class StoreCustomerObservationTest {
    @Test fun staleFutureAndInvalidCustomerObservationsFailClosed() {
        val observation = StoreCustomerObservation("synthetic-owner", 1000, 2000)
        assertTrue(observation.fresh(2000)); assertTrue(observation.fresh(62000))
        assertFalse(observation.fresh(62001)); assertFalse(observation.fresh(1999))
        assertFalse(observation.copy(customer="").fresh(2000))
        assertFalse(observation.copy(observedAtSeconds=0).fresh(2000))
        assertFalse(observation.copy(elapsedMillis=-1).fresh(2000))
    }
}
