package com.garmentiva.core

import java.net.URI

/** Pinned LAT endpoints. A discovered document cannot send codes/tokens to a new origin. */
class ManagedOAuthPolicy(val resource: String, val accessIssuer: String) {
    val redirect = "com.garmentiva.app.qa://oauth/callback"
    private val resourceUri = clean(resource)
    private val issuerUri = clean(accessIssuer)
    init {
        require(resourceUri.host.matches(Regex("garmentiva-billing-lat\\.[a-z0-9-]+\\.workers\\.dev")))
        require(issuerUri.host.matches(Regex("[a-z0-9-]+\\.cloudflareaccess\\.com")))
        require(resourceUri.path in listOf("", "/") && issuerUri.path in listOf("", "/"))
    }
    fun endpoint(value: String): URI = clean(value).also {
        require(it.host == resourceUri.host || it.host == issuerUri.host) { "Foreign OAuth endpoint" }
    }
    fun metadata(issuer: String, authorization: String, token: String, registration: String, pkce: Set<String>) {
        endpoint(issuer); endpoint(authorization); endpoint(token); endpoint(registration)
        require("S256" in pkce) { "S256 PKCE required" }
    }
    fun callbackMatches(expectedState: String, actualState: String?, expectedVerifier: String,
        actualVerifier: String?, expectedClient: String, actualClient: String, redirectUri: String,
        expiresAt: Long, now: Long): Boolean = expectedState.length >= 16 && expectedVerifier.length in 43..128 &&
        expectedState == actualState && expectedVerifier == actualVerifier && expectedClient == actualClient &&
        redirectUri == redirect && now > 0 && now < expiresAt

    private fun clean(value: String): URI = URI(value).also {
        require(it.scheme == "https" && it.host != null && it.userInfo == null && it.fragment == null &&
            it.rawQuery == null && it.port in listOf(-1, 443)) { "Clean HTTPS endpoint required" }
    }
}
