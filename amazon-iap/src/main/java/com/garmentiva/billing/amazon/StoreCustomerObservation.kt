package com.garmentiva.billing.amazon

/** Immutable SDK response observation; refreshing invalidates the previous snapshot. */
data class StoreCustomerObservation(val customer: String, val observedAtSeconds: Long, val elapsedMillis: Long) {
    fun fresh(nowElapsedMillis: Long): Boolean = customer.isNotBlank() && observedAtSeconds > 0 &&
        elapsedMillis >= 0 && nowElapsedMillis >= elapsedMillis && nowElapsedMillis - elapsedMillis <= 60_000
}
