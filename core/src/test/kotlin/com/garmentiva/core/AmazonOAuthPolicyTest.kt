package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test

class AmazonOAuthPolicyTest {
    private val policy = AmazonOAuthPolicy("https://garmentiva-billing-lat.synthetic.workers.dev/", "amzn1.application-oa2-client.synthetic")
    @Test fun pinsExactTokenAndSessionPaths() {
        policy.endpoint(policy.token); policy.endpoint(policy.resource + "/v1/session")
        for (value in listOf("http://api.amazon.com/auth/o2/token", "https://api.amazon.com/user/profile",
            "https://api.amazon.com/auth/o2/token?redirect=evil", "https://evil.example/token", policy.token + "#fragment"))
            assertThrows(IllegalArgumentException::class.java) { policy.endpoint(value) }
    }
    @Test fun rejectsForeignOriginOrInvalidPublicClient() {
        assertThrows(IllegalArgumentException::class.java) { AmazonOAuthPolicy("https://foreign.example/", policy.client) }
        assertThrows(IllegalArgumentException::class.java) { AmazonOAuthPolicy(policy.resource, "") }
        assertThrows(IllegalArgumentException::class.java) { AmazonOAuthPolicy(policy.resource + "/path", policy.client) }
        assertFalse(policy.configurationMatches(policy.authorization, "https://evil.example/token", null))
        assertTrue(policy.configurationMatches(policy.authorization, policy.token, null))
    }
    @Test fun relayRedirectRemainsHttpsWhileAppLinkIsFixed() {
        assertEquals(policy.resource + "/oauth/amazon/callback", policy.redirect)
        assertEquals("com.garmentiva.app.qa://oauth/callback", policy.appRedirect)
    }
    @Test fun rejectsUnsolicitedExpiredAndMixedCallbacks() {
        val state = "s".repeat(32); val verifier = "v".repeat(64)
        fun matches(s: String? = state, v: String? = verifier, client: String = policy.client,
            redirect: String = policy.redirect, now: Long = 1000) =
            policy.callbackMatches(state, s, verifier, v, client, redirect, 2000, now)
        assertTrue(matches()); assertFalse(matches(s = "foreign")); assertFalse(matches(v = "wrong"))
        assertFalse(matches(client = "foreign")); assertFalse(matches(redirect = policy.appRedirect))
        assertFalse(matches(now = 2000)); assertFalse(matches(s = null))
    }
    @Test fun mainPackageLatUsesMainCallbackWithLatReceiptHost() {
        val main = AmazonOAuthPolicy(policy.resource, policy.client, "com.garmentiva.app")
        assertEquals("com.garmentiva.app://oauth/callback", main.appRedirect)
        assertEquals(policy.resource, main.resource)
        assertEquals("lat", main.environment)
    }
    @Test fun productionCannotReuseQaPackageOrLatHost() {
        assertThrows(IllegalArgumentException::class.java) {
            AmazonOAuthPolicy(policy.resource, policy.client, "com.garmentiva.app", "production")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AmazonOAuthPolicy("https://garmentiva-billing.synthetic.workers.dev", policy.client,
                "com.garmentiva.app.qa", "production")
        }
        val main = AmazonOAuthPolicy("https://garmentiva-billing.synthetic.workers.dev", policy.client,
            "com.garmentiva.app", "production")
        assertEquals("com.garmentiva.app://oauth/callback", main.appRedirect)
        assertThrows(IllegalArgumentException::class.java) { AmazonOAuthPolicy(policy.resource, policy.client, "foreign.app") }
    }
}
