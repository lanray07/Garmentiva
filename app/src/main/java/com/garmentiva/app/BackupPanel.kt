package com.garmentiva.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garmentiva.core.PortableVault
import java.text.NumberFormat
import java.time.LocalDate

@Composable fun BackupPanel(vm: GarmentViewModel) {
    val manager = vm.backupManager
    val status by manager.state.collectAsStateWithLifecycle()
    val preview by manager.preview.collectAsStateWithLifecycle()
    var mode by remember { mutableStateOf<String?>(null) }
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<CharArray?>(null) }
    var choosing by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { pending?.fill('\u0000'); pending = null } }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        choosing = false; val secret = pending; pending = null
        if (uri != null && secret != null) manager.write(uri, secret) else secret?.fill('\u0000')
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        choosing = false; val secret = pending; pending = null
        if (uri != null && secret != null) manager.read(uri, secret) else secret?.fill('\u0000')
    }
    val busy = choosing || status == BackupStatus.BUSY
    val capacityNumbers = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("backup-panel")) {
        Heading(s(R.string.backup_title)); Text(s(R.string.backup_detail)); Text(s(R.string.backup_privacy))
        Text(s(R.string.backup_device_limit,capacityNumbers.format(RecordBackup.transferCapacity()/1024/1024)))
        OutlinedButton(enabled = !busy, modifier = Modifier.testTag("backup-create"), onClick = { manager.discard(); mode = "save" }) { Text(s(R.string.backup_create)) }
        OutlinedButton(enabled = !busy, modifier = Modifier.testTag("backup-open"), onClick = { manager.discard(); mode = "open" }) { Text(s(R.string.backup_restore)) }
        val text = when (status) {
            BackupStatus.BUSY -> R.string.backup_busy
            BackupStatus.SAVED -> R.string.backup_saved
            BackupStatus.RESTORED -> R.string.backup_restored
            BackupStatus.FAILED -> R.string.backup_failed
            else -> null
        }
        if (text != null) Text(s(text), Modifier.testTag("backup-status"))
    }
    if (mode != null) {
        val saving = mode == "save"
        fun close() { mode = null; password = ""; repeated = "" }
        AlertDialog(onDismissRequest = { close() }, title = { Text(s(if (saving) R.string.backup_create else R.string.backup_restore)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s(R.string.backup_password_rule))
                OutlinedTextField(password, { password = it.take(128) }, label = { Text(s(R.string.backup_password)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), modifier = Modifier.testTag("backup-password"))
                if (saving) OutlinedTextField(repeated, { repeated = it.take(128) }, label = { Text(s(R.string.backup_repeat)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), modifier = Modifier.testTag("backup-repeat"))
                Text(s(R.string.backup_privacy))
            } },
            dismissButton = { TextButton(onClick = { close() }) { Text(s(R.string.cancel)) } },
            confirmButton = { TextButton(enabled = PortableVault.validPassword(password.toCharArray()) && (!saving || password == repeated), modifier = Modifier.testTag("backup-choose"), onClick = {
                pending = password.toCharArray(); choosing = true; close()
                try { if (saving) save.launch("Garmentiva-${LocalDate.now()}.garmvault") else open.launch(arrayOf("*/*")) }
                catch (_: Exception) { pending?.fill('\u0000'); pending = null; choosing = false; manager.fail() }
            }) { Text(s(if (saving) R.string.backup_choose_save else R.string.backup_choose_open)) } })
    }
    if (status == BackupStatus.READY && preview != null) {
        val value = preview!!; val numbers = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
        AlertDialog(onDismissRequest = { manager.discard() }, title = { Text(s(R.string.backup_preview)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s(R.string.backup_counts, numbers.format(value.garmentCount), numbers.format(value.repairCount), numbers.format(value.loadCount), numbers.format(value.imageCount)))
                Text(s(R.string.backup_empty_only))
            } }, dismissButton = { TextButton(onClick = { manager.discard() }) { Text(s(R.string.cancel)) } },
            confirmButton = { TextButton(modifier = Modifier.testTag("backup-confirm-restore"), onClick = { manager.restore() }) { Text(s(R.string.backup_confirm_restore)) } })
    }
}
