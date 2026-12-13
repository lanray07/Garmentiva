package com.garmentiva.core

import java.security.MessageDigest

/** A short-lived, exact-owner test permit. A permit never grants an entitlement. */
data class LatPilotPolicy(val account: String, val customerHash: String, val expiresAt: Long) {
    fun allows(currentAccount: String?, customer: String?, serverCustomer: String?, sdkMode: String,
               trustedInstallation: Boolean, now: Long): Boolean =
        account.matches(HEX) && customerHash.matches(HEX) && now > 0 &&
            expiresAt > now && expiresAt - now <= MAX_SECONDS && trustedInstallation &&
            sdkMode == "PRODUCTION" && currentAccount == account && !customer.isNullOrBlank() &&
            serverCustomer == customer && digest(customer) == customerHash

    companion object {
        const val MAX_SECONDS = 7 * 24 * 60 * 60L
        private val HEX = Regex("[a-f0-9]{64}")
        fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
