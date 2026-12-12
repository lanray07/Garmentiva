package com.garmentiva.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.garmentiva.core.ManagedOAuthPolicy
import net.openid.appauth.*
import net.openid.appauth.connectivity.ConnectionBuilder
import org.json.JSONObject
import java.net.HttpURLConnection
import java.util.concurrent.Executors

internal enum class TesterSession { UNCONFIGURED, SIGNED_OUT, BUSY, VERIFIED, FAILED }
@Composable fun PrivacyDetailText() { Text(stringResource(R.string.auth_privacy_detail)) }
private val testerControllers = mutableSetOf<TesterSignInController>() // UI-thread lifecycle ownership.

fun clearTesterSessions(context: Context): Boolean = try {
    check(Looper.myLooper() == Looper.getMainLooper())
    testerControllers.toList().forEach { it.signOut() }
    OAuthVault(context).clear()
    true
} catch (_: Exception) { false }

internal class PinnedOAuthConnection(private val policy: ManagedOAuthPolicy) : ConnectionBuilder {
    override fun openConnection(uri: Uri): HttpURLConnection =
        (policy.endpoint(uri.toString()).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false; connectTimeout = 10_000; readTimeout = 10_000
            useCaches = false
        }
}

/** QA-only managed OAuth. A verified sign-in is never a billing entitlement. */
internal class TesterSignInController(private val context: Context) {
    val state = mutableStateOf(TesterSession.SIGNED_OUT)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val vault = OAuthVault(context)
    private val policy = runCatching { ManagedOAuthPolicy(context.getString(R.string.qa_lat_base_uri), context.getString(R.string.qa_access_issuer)) }.getOrNull()
    private val connection = policy?.let(::PinnedOAuthConnection)
    private val service = policy?.let { AuthorizationService(context, AppAuthConfiguration.Builder().setConnectionBuilder(connection!!).build()) }
    private var auth: AuthState? = null
    @Volatile private var generation = 0
    @Volatile private var closed = false

    init {
        if (policy == null) state.value = TesterSession.UNCONFIGURED
        else try {
            val saved = vault.read()
            if (saved != null && (saved.optString("resource") != policy.resource || saved.optString("issuer") != policy.accessIssuer)) vault.clear()
            else saved?.optString("auth")?.takeIf { it.isNotEmpty() }?.let { auth = AuthState.jsonDeserialize(it) }
            auth?.authorizationServiceConfiguration?.let { config ->
                policy.endpoint(config.authorizationEndpoint.toString()); policy.endpoint(config.tokenEndpoint.toString())
                config.registrationEndpoint?.let { policy.endpoint(it.toString()) }
            }
        } catch (_: Exception) { runCatching { vault.clear() }; state.value = TesterSession.FAILED }
        testerControllers += this
    }

    private fun current(run: Int) = !closed && generation == run
    private fun main(run: Int, action: () -> Unit) { handler.post { if (current(run)) action() } }
    private fun save(pending: JSONObject? = null) {
        val active = checkNotNull(policy)
        val value = JSONObject().put("resource", active.resource).put("issuer", active.accessIssuer)
        auth?.let { value.put("auth", it.jsonSerializeString()) }
        pending?.let { value.put("pending", it) }
        vault.write(value)
    }
    private fun failed(run: Int) { if (current(run)) state.value = TesterSession.FAILED }
    private fun json(uri: String, bearer: String? = null): JSONObject {
        val conn = checkNotNull(connection).openConnection(Uri.parse(uri))
        try {
            conn.setRequestProperty("Accept", "application/json")
            if (bearer != null) {
                require(bearer.length in 1..8192 && bearer.all { it.code in 33..126 })
                conn.requestMethod = "POST"; conn.doOutput = true
                conn.setRequestProperty("Authorization", "Bearer $bearer")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write("{}".toByteArray()) }
            }
            check(conn.responseCode == 200)
            val bytes = ByteArray(65_537)
            var used = 0
            conn.inputStream.use { input ->
                while (used < bytes.size) {
                    val count = input.read(bytes, used, bytes.size - used)
                    if (count < 0) break
                    used += count
                }
            }
            check(used <= 65_536)
            return JSONObject(String(bytes, 0, used, Charsets.UTF_8))
        } finally { conn.disconnect() }
    }
    fun signIn(launch: (Intent) -> Unit) {
        if (closed || policy == null || state.value == TesterSession.BUSY) return
        val run = ++generation
        state.value = TesterSession.BUSY
        val previous = auth
        if (previous?.isAuthorized == true) {
            if (!previous.needsTokenRefresh) { verifySession(run); return }
            if (previous.refreshToken != null) {
                try { service!!.performTokenRequest(previous.createTokenRefreshRequest(mapOf("resource" to policy.resource)), NoClientAuthentication.INSTANCE) { response, error ->
                    if (current(run)) {
                        try { previous.update(response, error); save(); if (response == null) failed(run) else verifySession(run) }
                        catch (_: Exception) { failed(run) }
                    }
                } } catch (_: Exception) { failed(run) }
                return
            }
        }
        executor.execute {
            try {
                val document = json(policy.resource.trimEnd('/') + "/.well-known/oauth-authorization-server")
                val authorization = document.getString("authorization_endpoint")
                val token = document.getString("token_endpoint")
                val registration = document.getString("registration_endpoint")
                val pkce = document.getJSONArray("code_challenge_methods_supported").let { array -> (0 until array.length()).map { array.getString(it) }.toSet() }
                policy.metadata(document.getString("issuer"), authorization, token, registration, pkce)
                val config = AuthorizationServiceConfiguration(Uri.parse(authorization), Uri.parse(token), Uri.parse(registration))
                main(run) {
                    val request = RegistrationRequest.Builder(config, listOf(Uri.parse(policy.redirect)))
                        .setTokenEndpointAuthenticationMethod("none").setResponseTypeValues(listOf("code"))
                        .setGrantTypeValues(listOf("authorization_code", "refresh_token"))
                        .setAdditionalParameters(mapOf("client_name" to "Garmentiva QA")).build()
                    try { service!!.performRegistrationRequest(request) { response, _ ->
                        if (current(run)) {
                            if (response == null || response.clientSecret != null) failed(run)
                            else try {
                                auth = AuthState(response)
                                val authorizationRequest = AuthorizationRequest.Builder(config, response.clientId, ResponseTypeValues.CODE, Uri.parse(policy.redirect))
                                    .setAdditionalParameters(mapOf("resource" to policy.resource)).build()
                                check(authorizationRequest.codeVerifierChallengeMethod == "S256")
                                save(JSONObject().put("state", authorizationRequest.state).put("verifier", authorizationRequest.codeVerifier)
                                    .put("client", response.clientId).put("expires", System.currentTimeMillis() + 600_000))
                                launch(service.getAuthorizationRequestIntent(authorizationRequest))
                            } catch (_: Exception) { failed(run) }
                        }
                    } } catch (_: Exception) { failed(run) }
                }
            } catch (_: Exception) { main(run) { failed(run) } }
        }
    }
    fun complete(data: Intent?) {
        if (closed || policy == null) return
        val run = ++generation
        try {
            val pending = vault.read()?.optJSONObject("pending")
            val response = data?.let(AuthorizationResponse::fromIntent)
            if (response == null) { save(); state.value = TesterSession.SIGNED_OUT; return }
            check(pending != null && policy.callbackMatches(pending.getString("state"), response.state,
                pending.getString("verifier"), response.request.codeVerifier, pending.getString("client"),
                response.request.clientId, response.request.redirectUri.toString(), pending.getLong("expires"), System.currentTimeMillis()))
            val active = checkNotNull(auth)
            active.update(response, null)
            save() // Consume the pending callback BEFORE exchanging its code; no replay.
            state.value = TesterSession.BUSY
            val exchange = response.createTokenExchangeRequest(mapOf("resource" to policy.resource))
            service!!.performTokenRequest(exchange, NoClientAuthentication.INSTANCE) { tokens, error ->
                if (current(run)) try {
                    active.update(tokens, error); save()
                    if (tokens == null) failed(run) else verifySession(run)
                } catch (_: Exception) { failed(run) }
            }
        } catch (_: Exception) { failed(run) }
    }
    private fun verifySession(run: Int) {
        val token = auth?.accessToken ?: return failed(run)
        executor.execute {
            try {
                val result = json(policy!!.resource.trimEnd('/') + "/v1/session", token)
                check(result.opt("authenticated") == true && result.optString("environment") == "lat")
                main(run) { state.value = TesterSession.VERIFIED }
            } catch (_: Exception) { main(run) { failed(run) } }
        }
    }
    fun signOut() {
        generation++; auth = null
        try { vault.clear(); state.value = if (policy == null) TesterSession.UNCONFIGURED else TesterSession.SIGNED_OUT }
        catch (_: Exception) { state.value = TesterSession.FAILED }
    }
    fun resumeStoredSession() {
        val previous = auth ?: return
        if (closed || !previous.isAuthorized) return
        if (previous.needsTokenRefresh && previous.refreshToken == null) { signOut(); return }
        // This path either validates/refreshes an existing token or fails. It never opens a browser.
        signIn { failed(generation) }
    }
    fun close() { closed = true; generation++; testerControllers -= this; handler.removeCallbacksAndMessages(null); executor.shutdownNow(); service?.dispose() }
}

@Composable fun TesterSignInPanel() {
    val context = LocalContext.current
    val controller = remember(context) { TesterSignInController(context.applicationContext) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { controller.complete(it.data) }
    DisposableEffect(controller) { onDispose { controller.close() } }
    LaunchedEffect(controller) { controller.resumeStoredSession() }
    val status by controller.state
    Column(Modifier.testTag("tester-sign-in"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(stringResource(R.string.auth_title))
        Text(stringResource(R.string.auth_detail))
        Text(stringResource(when (status) {
            TesterSession.UNCONFIGURED -> R.string.auth_unconfigured
            TesterSession.SIGNED_OUT -> R.string.auth_signed_out
            TesterSession.BUSY -> R.string.auth_loading
            TesterSession.VERIFIED -> R.string.auth_signed_in
            TesterSession.FAILED -> R.string.auth_failed
        }), Modifier.testTag("tester-sign-in-status"))
        OutlinedButton(onClick = { controller.signIn { launcher.launch(it) } },
            enabled = status !in setOf(TesterSession.UNCONFIGURED, TesterSession.BUSY, TesterSession.VERIFIED),
            modifier = Modifier.testTag("tester-sign-in-start")) { Text(stringResource(R.string.auth_sign_in)) }
        OutlinedButton(onClick = controller::signOut, modifier = Modifier.testTag("tester-sign-out")) { Text(stringResource(R.string.auth_sign_out)) }
        Text(stringResource(R.string.auth_sign_out_note))
    }
}
