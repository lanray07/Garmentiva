package com.garmentiva.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.garmentiva.core.*
import kotlinx.coroutines.delay
import java.util.Locale

@Composable fun PlanDecision(decision: LoadDecision) {
    if (decision.allowed) Section(s(R.string.candidate, decision.maxCelsius!!, enumLabel("cycle", decision.cycle!!.name)))
    else {
        Text(s(R.string.blocked), style = MaterialTheme.typography.titleMedium)
        decision.issues.forEach { Text("• " + resourceLabel("issue_${it.lowercase(Locale.ROOT)}")) }
    }
}

@Composable fun Planner(garments: List<Garment>, vm: GarmentViewModel) {
    var selected by remember { mutableStateOf(setOf<String>()) }
    val defaultName = s(R.string.load_name)
    var name by rememberSaveable { mutableStateOf(defaultName) }
    var duration by rememberSaveable { mutableStateOf("60") }
    var saving by remember { mutableStateOf(false) }
    val current = garments.filter { it.id in selected }
    val parts by vm.fabricParts.collectAsStateWithLifecycle()
    val decision = LaundrySafety.machineLoad(current.map { it.candidate(parts) })
    val minutes = duration.toIntOrNull()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading(s(R.string.planner_title))
        Text(s(R.string.planner_intro))
        OutlinedTextField(name, { name = it.take(120) }, label = { Text(s(R.string.load_title)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(duration, { duration = it.filter(Char::isDigit).take(4) }, label = { Text(s(R.string.duration_minutes)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        garments.forEach { garment -> Tick(garment.name, garment.id in selected) { on -> selected = if (on) selected + garment.id else selected - garment.id } }
        PlanDecision(decision)
        Button(enabled = !saving && decision.allowed && name.isNotBlank() && minutes in 1..1440, onClick = {
            saving = true
            vm.createLoad(current.map { it.id }, name.trim(), minutes!!) { success ->
                saving = false
                if (success) selected = emptySet()
            }
        }) { Text(s(R.string.create_load)) }
    }
}

@Composable fun LoadCard(load: LaundryLoad, vm: GarmentViewModel) {
    val members by remember(load.id) { vm.loadGarments(load.id) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val parts by vm.fabricParts.collectAsStateWithLifecycle()
    val decision = load.review(members, parts)
    val reminder = load.reminder()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var cancelConfirmation by remember { mutableStateOf(false) }
    LaunchedEffect(load.endsAt, reminder.status) {
        now = System.currentTimeMillis()
        while (reminder.status == ReminderStatus.RUNNING) {
            delay(15000)
            now = System.currentTimeMillis()
        }
    }
    val remaining = reminder.remaining(now)
    Card(Modifier.fillMaxWidth().testTag("load-${load.id}")) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(load.name, style = MaterialTheme.typography.titleLarge)
            if (members.isNotEmpty()) Text(members.joinToString { it.name })
            if (reminder.status in setOf(ReminderStatus.PLANNED, ReminderStatus.RUNNING, ReminderStatus.PAUSED)) PlanDecision(decision)
            Text(s(R.string.timer_note))
            Text(s(R.string.timer_availability), style = MaterialTheme.typography.bodySmall)
            when (reminder.status) {
                ReminderStatus.PLANNED -> {
                    Text(s(R.string.timer_duration, load.durationMinutes))
                    OutlinedButton(enabled = decision.allowed, onClick = { vm.start(load.id) }) { Text(s(R.string.timer_start)) }
                }
                ReminderStatus.RUNNING, ReminderStatus.PAUSED -> {
                    if (reminder.status == ReminderStatus.PAUSED) Text(s(R.string.timer_paused))
                    val minutes = ((remaining + 59999) / 60000).toInt()
                    Text(if (remaining == 0L) s(R.string.timer_due) else pluralStringResource(R.plurals.reminder_minutes, minutes, minutes))
                    if (reminder.status == ReminderStatus.RUNNING) TextButton(enabled = remaining > 0, onClick = { vm.pause(load.id) }) { Text(s(R.string.timer_pause)) }
                    else TextButton(enabled = decision.allowed && remaining > 0, onClick = { vm.resume(load.id) }) { Text(s(R.string.timer_resume)) }
                    TextButton(enabled = remaining <= Reminder.MAX_REMAINING - 15 * 60_000L, onClick = { vm.extend(load.id, 15) }) { Text(s(R.string.timer_extend)) }
                    TextButton(onClick = { vm.complete(load.id) }) { Text(s(R.string.complete)) }
                }
                ReminderStatus.COMPLETED -> Text(s(R.string.timer_completed))
                ReminderStatus.CANCELLED -> Text(s(R.string.timer_cancelled))
            }
            if (reminder.status in setOf(ReminderStatus.PLANNED, ReminderStatus.RUNNING, ReminderStatus.PAUSED)) {
                TextButton(onClick = { cancelConfirmation = true }) { Text(s(R.string.timer_cancel)) }
            }
        }
    }
    if (cancelConfirmation) AlertDialog(
        onDismissRequest = { cancelConfirmation = false },
        title = { Text(s(R.string.timer_cancel_title)) },
        text = { Text(s(R.string.timer_cancel_detail)) },
        dismissButton = { TextButton(onClick = { cancelConfirmation = false }) { Text(s(R.string.close)) } },
        confirmButton = { TextButton(onClick = { vm.cancel(load.id); cancelConfirmation = false }) { Text(s(R.string.timer_cancel)) } }
    )
}
