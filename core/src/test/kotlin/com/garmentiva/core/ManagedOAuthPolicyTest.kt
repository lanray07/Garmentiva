package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test

class ManagedOAuthPolicyTest {
    private val policy = ManagedOAuthPolicy("https://garmentiva-billing-lat.synthetic.workers.dev/", "https://synthetic.cloudflareaccess.com")
    @Test fun refusesForeignAndNonHttpsEndpoints() {
        for (url in listOf("http://synthetic.cloudflareaccess.com/token", "https://evil.example/token",
            "https://synthetic.cloudflareaccess.com@evil.example/token", "https://synthetic.cloudflareaccess.com:444/token",
            "https://synthetic.cloudflareaccess.com/token?redirect=evil", "https://synthetic.cloudflareaccess.com/token#fragment")) {
            assertThrows(IllegalArgumentException::class.java) { policy.endpoint(url) }
        }
    }
    @Test fun requiresS256AndPinnedDiscovery() {
        val issuer = "https://synthetic.cloudflareaccess.com"
        policy.metadata(issuer, "$issuer/authorize", "$issuer/token", "$issuer/register", setOf("S256"))
        assertThrows(IllegalArgumentException::class.java) { policy.metadata(issuer, "$issuer/authorize", "$issuer/token", "$issuer/register", setOf("plain")) }
        assertThrows(IllegalArgumentException::class.java) { policy.metadata(issuer, "https://evil.example/authorize", "$issuer/token", "$issuer/register", setOf("S256")) }
    }
    @Test fun rejectsChangedExpiredOrUnsolicitedCallbacks() {
        val state = "s".repeat(32); val verifier = "v".repeat(64)
        fun matches(s: String? = state, v: String? = verifier, client: String = "client", uri: String = policy.redirect, now: Long = 1000) =
            policy.callbackMatches(state, s, verifier, v, "client", client, uri, 2000, now)
        assertTrue(matches())
        assertFalse(matches(s = "other")); assertFalse(matches(v = "other"))
        assertFalse(matches(client = "other")); assertFalse(matches(uri = "com.other://callback"))
        assertFalse(matches(now = 2000)); assertFalse(matches(s = null))
    }
}
