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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.garmentiva.core.AmazonOAuthPolicy
import net.openid.appauth.*
import net.openid.appauth.connectivity.ConnectionBuilder
import org.json.JSONObject
import java.net.HttpURLConnection
import java.util.concurrent.Executors

internal enum class TesterSession { UNCONFIGURED, SIGNED_OUT, BUSY, VERIFIED, FAILED }
internal enum class TestDeletion { IDLE, BUSY, DELETED, FAILED }
@Composable fun PrivacyDetailText() { Text(stringResource(R.string.auth_privacy_detail)) }
private val testerControllers = mutableSetOf<TesterSignInController>() // UI-thread lifecycle ownership.

fun clearTesterSessions(context: Context): Boolean = try {
    check(Looper.myLooper() == Looper.getMainLooper())
    testerControllers.toList().forEach { it.signOut() }
    OAuthVault(context).clear()
    QaReceiptPump.signedOut(context)
    true
} catch (_: Exception) { false }

internal class PinnedOAuthConnection(private val policy: AmazonOAuthPolicy) : ConnectionBuilder {
    override fun openConnection(uri: Uri): HttpURLConnection =
        (policy.endpoint(uri.toString()).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false; connectTimeout = 10_000; readTimeout = 10_000
            useCaches = false
        }
}

/** Free public-client Login with Amazon for QA and main-package LAT.
 * A verified sign-in is never a billing entitlement. */
internal class TesterSignInController(private val context: Context) {
    val state = mutableStateOf(TesterSession.SIGNED_OUT)
    val deletion = mutableStateOf(TestDeletion.IDLE)
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val vault = OAuthVault(context)
    private val policy = runCatching { AmazonOAuthPolicy(context.getString(R.string.qa_lat_base_uri), context.getString(R.string.qa_lwa_client_id), context.packageName) }.getOrNull()
    private val connection = policy?.let(::PinnedOAuthConnection)
    private val service = policy?.let { AuthorizationService(context, AppAuthConfiguration.Builder().setConnectionBuilder(connection!!).build()) }
    private var auth: AuthState? = null
    @Volatile private var generation = 0
    @Volatile private var closed = false

    init {
        if (policy == null) state.value = TesterSession.UNCONFIGURED
        else try {
            val saved = vault.read()
            if (saved != null && (saved.optString("resource") != policy.resource || saved.optString("client") != policy.client || saved.optString("provider") != "amazon-lwa-pkce-v1")) vault.clear()
            else saved?.optString("auth")?.takeIf { it.isNotEmpty() }?.let { auth = AuthState.jsonDeserialize(it) }
            auth?.authorizationServiceConfiguration?.let { config ->
                check(policy.configurationMatches(config.authorizationEndpoint.toString(), config.tokenEndpoint.toString(), config.registrationEndpoint?.toString()))
            }
        } catch (_: Exception) { runCatching { vault.clear() }; state.value = TesterSession.FAILED }
        testerControllers += this
    }

    private fun current(run: Int) = !closed && generation == run
    private fun main(run: Int, action: () -> Unit) { handler.post { if (current(run)) action() } }
    private fun save(pending: JSONObject? = null) {
        val active = checkNotNull(policy)
        val value = JSONObject().put("resource", active.resource).put("client", active.client).put("provider", "amazon-lwa-pkce-v1")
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
        if (closed || policy == null || state.value == TesterSession.BUSY || QaReceiptPump.deletionInProgress()) return
        deletion.value = TestDeletion.IDLE
        val run = ++generation
        state.value = TesterSession.BUSY
        val previous = auth
        if (previous?.isAuthorized == true && !previous.needsTokenRefresh) { verifySession(run); return }
        try {
            val config = AuthorizationServiceConfiguration(Uri.parse(policy.authorization), Uri.parse(policy.token))
            auth = AuthState()
            val request = AuthorizationRequest.Builder(config, policy.client, ResponseTypeValues.CODE, Uri.parse(policy.redirect))
                .setScope("profile:user_id").build()
            check(request.codeVerifierChallengeMethod == "S256")
            save(JSONObject().put("state", request.state).put("verifier", request.codeVerifier)
                .put("expires", System.currentTimeMillis() + 300_000))
            launch(service!!.getAuthorizationRequestIntent(request))
        } catch (_: Exception) { failed(run) }
    }

    fun complete(data: Intent?) {
        if (closed || policy == null || QaReceiptPump.deletionInProgress()) return
        val run = ++generation
        try {
            val pending = vault.read()?.optJSONObject("pending")
            val response = data?.let(AuthorizationResponse::fromIntent)
            if (response == null) { save(); state.value = TesterSession.SIGNED_OUT; return }
            check(pending != null && policy.callbackMatches(pending.getString("state"), response.state,
                pending.getString("verifier"), response.request.codeVerifier,
                response.request.clientId, response.request.redirectUri.toString(), pending.getLong("expires"), System.currentTimeMillis()))
            check(policy.configurationMatches(response.request.configuration.authorizationEndpoint.toString(),
                response.request.configuration.tokenEndpoint.toString(), response.request.configuration.registrationEndpoint?.toString()))
            check(response.request.scope == "profile:user_id" && response.request.codeVerifierChallengeMethod == "S256")
            val active = checkNotNull(auth)
            active.update(response, null)
            save() // Consume the pending callback BEFORE exchanging its code; no replay.
            state.value = TesterSession.BUSY
            val exchange = response.createTokenExchangeRequest()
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
        try { vault.clear(); QaReceiptPump.signedOut(context); state.value = if (policy == null) TesterSession.UNCONFIGURED else TesterSession.SIGNED_OUT }
        catch (_: Exception) { state.value = TesterSession.FAILED }
    }
    fun deleteTestBilling() {
        if (closed || state.value != TesterSession.VERIFIED || deletion.value == TestDeletion.BUSY) return
        val credential = QaBillingCredential.capture(context)
        if (credential == null || !QaReceiptPump.beginDeletion(context)) { deletion.value = TestDeletion.FAILED; return }
        val run = ++generation
        deletion.value = TestDeletion.BUSY
        // Completion must outlive this panel/Activity. Its handler is deliberately
        // separate from the controller's cancellable lifecycle callbacks.
        val completion = Handler(Looper.getMainLooper())
        executor.execute {
            val deleted = try { QaBillingTransport().deleteTestRecords(credential) } catch (_: Exception) { false }
            completion.post {
                val owned = current(run)
                try {
                    // A later/other account must never be cleared by this result.
                    val cleared = deleted && credential.current() && clearTesterSessions(context)
                    if (owned && !closed) deletion.value = if (cleared) TestDeletion.DELETED else TestDeletion.FAILED
                } finally { QaReceiptPump.endDeletion() }
            }
        }
    }
    fun resumeStoredSession() {
        val previous = auth ?: return
        if (closed || !previous.isAuthorized) return
        if (previous.needsTokenRefresh) {
            // Expiry ends authentication, not the durable receipt recovery record.
            // Explicit user sign-out/deletion still clears that separate journal.
            generation++; auth = null
            try { vault.clear(); state.value = TesterSession.SIGNED_OUT }
            catch (_: Exception) { state.value = TesterSession.FAILED }
            return
        }
        // Public PKCE clients receive no refresh token. Expiry requires an explicit new browser sign-in.
        signIn { failed(generation) }
    }
    fun close() {
        closed = true; generation++; testerControllers -= this; handler.removeCallbacksAndMessages(null)
        if (deletion.value == TestDeletion.BUSY) executor.shutdown() else executor.shutdownNow()
        service?.dispose()
    }
}

@Composable fun TesterSignInPanel() {
    val context = LocalContext.current
    val controller = remember(context) { TesterSignInController(context.applicationContext) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { controller.complete(it.data) }
    DisposableEffect(controller) { onDispose { controller.close() } }
    LaunchedEffect(controller) { controller.resumeStoredSession() }
    val status by controller.state
    val deletion by controller.deletion
    var confirmDeletion by remember { mutableStateOf(false) }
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
            enabled = deletion != TestDeletion.BUSY && status !in setOf(TesterSession.UNCONFIGURED, TesterSession.BUSY, TesterSession.VERIFIED),
            modifier = Modifier.testTag("tester-sign-in-start")) { Text(stringResource(R.string.auth_sign_in)) }
        OutlinedButton(onClick = controller::signOut, enabled = deletion != TestDeletion.BUSY, modifier = Modifier.testTag("tester-sign-out")) { Text(stringResource(R.string.auth_sign_out)) }
        Text(stringResource(R.string.auth_sign_out_note))
        OutlinedButton(onClick = { confirmDeletion = true }, enabled = status == TesterSession.VERIFIED && deletion != TestDeletion.BUSY,
            modifier = Modifier.testTag("test-billing-delete")) { Text(stringResource(R.string.auth_delete_billing)) }
        when (deletion) {
            TestDeletion.IDLE -> Unit
            else -> Text(stringResource(when (deletion) {
                TestDeletion.BUSY -> R.string.auth_deleting_billing
                TestDeletion.DELETED -> R.string.auth_deleted_billing
                else -> R.string.auth_delete_billing_failed
            }), Modifier.testTag("test-billing-delete-status"))
        }
    }
    if (confirmDeletion) AlertDialog(onDismissRequest = { confirmDeletion = false },
        title = { Text(stringResource(R.string.auth_delete_billing)) },
        text = { Text(stringResource(R.string.auth_delete_billing_confirm)) },
        dismissButton = { TextButton(onClick = { confirmDeletion = false }) { Text(stringResource(R.string.cancel)) } },
        confirmButton = { TextButton(onClick = { confirmDeletion = false; controller.deleteTestBilling() },
            modifier = Modifier.testTag("test-billing-delete-confirm")) { Text(stringResource(R.string.delete)) } })
}
