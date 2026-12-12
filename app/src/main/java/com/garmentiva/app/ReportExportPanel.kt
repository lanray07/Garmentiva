package com.garmentiva.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.util.Locale

@Composable fun ReportExportPanel(vm: GarmentViewModel) {
    val context = LocalContext.current
    val language = LocalConfiguration.current.locales[0].toLanguageTag()
    val exporter = vm.reportExporter
    val status by exporter.state.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf(ReportKind.GARMENTS.name) }
    var awaitingUri by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var purchase by rememberSaveable { mutableStateOf(false) }
    var repairs by rememberSaveable { mutableStateOf(false) }
    var descriptions by rememberSaveable { mutableStateOf(false) }
    var pendingPurchase by rememberSaveable { mutableStateOf(false) }
    var pendingRepairs by rememberSaveable { mutableStateOf(false) }
    var pendingDescriptions by rememberSaveable { mutableStateOf(false) }
    var pendingLanguage by rememberSaveable { mutableStateOf("en") }
    val busy = awaitingUri || status == ReportStatus.WRITING
    val premium = (context as? MainActivity)?.premiumController
    val reportAccess = premium?.reportsAllowed != false
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        awaitingUri = false
        if (uri != null && premium?.reportsAllowed != false) exporter.write(uri, ReportKind.valueOf(selected),
            ReportOptions(pendingPurchase, pendingRepairs, pendingDescriptions), pendingLanguage)
        else if (uri != null) exporter.fail()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("reports-panel")) {
        Heading(context.getString(R.string.reports_title))
        Text(context.getString(R.string.reports_detail))
        Text(context.getString(R.string.reports_privacy))
        if (!reportAccess) Text(context.getString(R.string.premium_reports_locked))
        ReportOption(context.getString(R.string.reports_purchase), "report-purchase", purchase, !busy) { purchase = it }
        ReportOption(context.getString(R.string.reports_amounts), "report-amounts", repairs, !busy) { repairs = it }
        ReportOption(context.getString(R.string.reports_descriptions), "report-descriptions", descriptions, !busy) { descriptions = it }
        for ((kind, title) in listOf(ReportKind.GARMENTS to R.string.reports_garments,
            ReportKind.REPAIRS to R.string.reports_repairs, ReportKind.WEAR to R.string.reports_wear)) {
            OutlinedButton(enabled = !busy && reportAccess, modifier = Modifier.testTag("export-${kind.name.lowercase(Locale.ROOT)}"), onClick = {
                selected = kind.name; exporter.reset(); confirming = true
            }) { Text(context.getString(title)) }
        }
        val message = when {
            busy -> R.string.reports_busy
            status == ReportStatus.SAVED -> R.string.reports_saved
            status == ReportStatus.FAILED -> R.string.reports_failed
            else -> null
        }
        message?.let { Text(context.getString(it), Modifier.testTag("reports-status")) }
    }
    if (confirming) AlertDialog(modifier = Modifier.testTag("report-confirm-dialog"), onDismissRequest = { confirming = false },
        title = { Text(context.getString(R.string.reports_confirm)) },
        text = { Text(context.getString(R.string.reports_privacy)) },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(context.getString(R.string.cancel)) } },
        confirmButton = { TextButton(modifier = Modifier.testTag("report-confirm-save"), onClick = {
            if (premium?.reportsAllowed == false) { confirming = false; return@TextButton }
            pendingPurchase = purchase; pendingRepairs = repairs; pendingDescriptions = descriptions
            pendingLanguage = language
            confirming = false; awaitingUri = true
            try { launcher.launch("Garmentiva-${selected.lowercase(Locale.ROOT)}-${LocalDate.now()}.csv") }
            catch (_: Exception) { awaitingUri = false; exporter.fail() }
        }) { Text(context.getString(R.string.reports_choose)) } })
}

@Composable private fun ReportOption(label: String, tag: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag).toggleable(checked, enabled, Role.Checkbox, change),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Checkbox(checked, null, enabled = enabled)
        Text(label, Modifier.weight(1f))
    }
}
