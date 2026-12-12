package com.garmentiva.core

import java.net.URI

/** Public-client PKCE. Amazon requires an HTTPS redirect; the relay has a fixed app link. */
class AmazonOAuthPolicy(base: String, val client: String, val applicationId: String = "com.garmentiva.app.qa",
    val environment: String = "lat") {
    val resource = base.trimEnd('/')
    val authorization = "https://www.amazon.com/ap/oa"
    val token = "https://api.amazon.com/auth/o2/token"
    val redirect = "$resource/oauth/amazon/callback"
    val appRedirect = "$applicationId://oauth/callback"
    init {
        val origin = clean(base)
        require(applicationId in setOf("com.garmentiva.app.qa", "com.garmentiva.app"))
        require(environment in setOf("lat", "production"))
        require(environment != "production" || applicationId == "com.garmentiva.app")
        val host = if (environment == "lat") "garmentiva-billing-lat" else "garmentiva-billing"
        require(origin.host.matches(Regex("$host\\.[a-z0-9-]+\\.workers\\.dev")))
        require(origin.path in listOf("", "/") && origin.port == -1)
        require(client.length <= 100 && client.matches(Regex("amzn1\\.(application-oa2-client|o2-client|oa2-client)\\.[A-Za-z0-9_-]{1,64}")))
    }
    fun endpoint(value: String): URI = clean(value).also {
        require(value == token || value == "$resource/v1/session") { "Unpinned back-channel endpoint" }
    }
    fun configurationMatches(auth: String, exchange: String, registration: String?) =
        auth == authorization && exchange == token && registration == null

    fun callbackMatches(expectedState: String, actualState: String?, expectedVerifier: String,
        actualVerifier: String?, actualClient: String, redirectUri: String, expiresAt: Long, now: Long): Boolean =
        expectedState.length >= 16 && expectedVerifier.length in 43..128 &&
        expectedState == actualState && expectedVerifier == actualVerifier && actualClient == client &&
        redirectUri == redirect && now > 0 && now < expiresAt

    private fun clean(value: String): URI = URI(value).also {
        require(it.scheme == "https" && it.host != null && it.userInfo == null && it.fragment == null &&
            it.rawQuery == null && it.port == -1) { "Clean HTTPS endpoint required" }
    }
}
