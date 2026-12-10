package com.garmentiva.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.DateFormat
import java.util.Date

@Composable fun CareHistoryDialog(garment: Garment, vm: GarmentViewModel, close: () -> Unit) {
    val revisions by remember(garment.id) { vm.history(garment.id) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val locale = LocalConfiguration.current.locales[0]
    Dialog(onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        StoreCapturePresentation()
        Surface(Modifier.widthIn(max = 720.dp).fillMaxWidth(.94f).fillMaxHeight(.92f), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Heading(s(R.string.care_history))
                Text(garment.name, style = MaterialTheme.typography.titleLarge)
                Text(s(R.string.history_notice))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (revisions.isEmpty()) item { Text(s(R.string.history_empty)) }
                    items(revisions, key = { it.id }) { revision ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(s(R.string.history_version, revision.version), style = MaterialTheme.typography.titleMedium)
                                Text(s(when (revision.provenance) {
                                    "LEGACY_USER_CONFIRMATION" -> R.string.history_legacy
                                    "MANUAL_CONFIRMATION" -> R.string.history_manual
                                    else -> R.string.unknown
                                }))
                                Text(revision.confirmedAt?.let { timestamp ->
                                    s(R.string.history_confirmed_at, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(timestamp)))
                                } ?: s(R.string.history_date_unknown))
                                Text(enumLabel("wash", revision.wash))
                                revision.maxCelsius?.let { Text(s(R.string.history_temperature, it)) }
                                revision.cycle?.let { Text(s(R.string.cycle) + ": " + enumLabel("cycle", it)) }
                                Text(s(R.string.bleach) + ": " + enumLabel("restriction", revision.bleach))
                                Text(s(R.string.tumble) + ": " + enumLabel("restriction", revision.tumble))
                                Text(s(R.string.iron) + ": " + enumLabel("restriction", revision.iron))
                                if (revision.notes.isNotBlank()) Text(revision.notes)
                            }
                        }
                    }
                }
                TextButton(onClick = close) { Text(s(R.string.close)) }
            }
        }
    }
}
