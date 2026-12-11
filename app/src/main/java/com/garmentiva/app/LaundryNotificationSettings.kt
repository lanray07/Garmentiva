package com.garmentiva.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable fun LaundryNotificationSettings() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(LaundryNotifications.enabled(context)) }
    var permitted by remember { mutableStateOf(LaundryNotifications.permitted(context)) }
    var failed by remember { mutableStateOf(LaundryNotifications.failed(context)) }
    var denied by remember { mutableStateOf(false) }
    var settingsFailed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val enableLabel = s(R.string.notifications_enable)
    fun update(value: Boolean) {
        scope.launch {
            busy = true
            try {
                kotlinx.coroutines.withContext(Dispatchers.IO) {
                    LaundryNotifications.setEnabled(context, value)
                    LaundryNotifications.reconcile(context)
                }
                enabled = LaundryNotifications.enabled(context)
                permitted = LaundryNotifications.permitted(context)
                failed = LaundryNotifications.failed(context)
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { failed = true }
            finally { busy = false }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) update(true)
    }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) {
            permitted = LaundryNotifications.permitted(context)
            failed = LaundryNotifications.failed(context)
        } }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s(R.string.notifications_title), style = MaterialTheme.typography.titleMedium)
        Text(s(R.string.timer_availability))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(enableLabel, modifier = Modifier.weight(1f))
            Switch(modifier = Modifier.semantics { contentDescription = enableLabel }, checked = enabled, enabled = !busy, onCheckedChange = { value ->
                denied = false
                if (value && Build.VERSION.SDK_INT >= 33 && !permitted) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else update(value)
            })
        }
        if (denied || enabled && !permitted) Text(s(R.string.notifications_blocked))
        if (failed || settingsFailed) Text(s(R.string.notifications_failed))
        OutlinedButton(onClick = {
            try {
                context.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, LaundryNotifications.CHANNEL))
            } catch (_: android.content.ActivityNotFoundException) { settingsFailed = true }
            catch (_: SecurityException) { settingsFailed = true }
        }) { Text(s(R.string.notifications_settings)) }
    }
}
