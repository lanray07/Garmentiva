package com.garmentiva.app

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.garmentiva.core.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable fun DateChoice(label: String, value: String?, pastOnly: Boolean = false, onChange: (String?) -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(value?.let { LocalDate.parse(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)) } ?: s(R.string.date_not_recorded))
        Row {
            OutlinedButton(onClick = {
                val initial = value?.let(LocalDate::parse) ?: LocalDate.now()
                DatePickerDialog(context, { _, y, m, d -> onChange(LocalDate.of(y, m + 1, d).toString()) }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                    if (pastOnly) datePicker.maxDate = System.currentTimeMillis()
                    show()
                }
            }) { Text(s(R.string.choose_date)) }
            if (value != null && !pastOnly) TextButton(onClick = { onChange(null) }) { Text(s(R.string.clear_date)) }
        }
    }
}

@Composable fun GarmentDetailsDialog(garment: Garment, vm: GarmentViewModel, close: () -> Unit) {
    var details by remember(garment.id) { mutableStateOf<ProfileDetails?>(null) }
    var failed by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var recordingWear by remember { mutableStateOf(false) }
    var removingWear by remember { mutableStateOf<WearDay?>(null) }
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0]
    fun reload() { scope.launch { try { details = vm.profileDetails(garment.id); failed = false } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { failed = true } } }
    LaunchedEffect(garment.id) { try { details = vm.profileDetails(garment.id) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { failed = true } }
    Dialog(onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        StoreCapturePresentation()
        Surface(Modifier.widthIn(max = 760.dp).fillMaxWidth(.94f).fillMaxHeight(.94f), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading(s(R.string.garment_details)); Text(garment.name, style = MaterialTheme.typography.titleLarge)
                if (failed) Text(s(R.string.operation_error), color = MaterialTheme.colorScheme.error)
                val data = details
                if (data == null) {
                    if (failed) TextButton(onClick = { reload() }) { Text(s(R.string.retry_load)) }
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.weight(1f))
                }
                else {
                    val purchase = data.profile.purchaseAmount?.let { Money(BigDecimal(it), data.profile.purchaseCurrency) }
                    val expenses = data.repairs.mapNotNull { repair -> repair.paid()?.let { Expense(repair.id, it) } }
                    val costs = GarmentCosts.overview(purchase, expenses, data.wears.size)
                    LazyColumn(Modifier.weight(1f).testTag("profile-content"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(pluralStringResource(R.plurals.recorded_wear_days, data.wears.size, data.wears.size), style = MaterialTheme.typography.titleMedium)
                                Text(costs.purchasePerWear?.let { s(R.string.purchase_per_wear, money(it.toPlainString(), costs.currency!!, locale)) } ?: s(R.string.per_wear_unavailable))
                                Text(costs.totalPerWear?.let { s(R.string.total_per_wear, money(it.toPlainString(), costs.currency!!, locale)) } ?: s(if (costs.mixedCurrencies) R.string.mixed_currency_cost else R.string.per_wear_unavailable))
                                Text(s(R.string.cost_scope), style = MaterialTheme.typography.bodySmall)
                                costs.repairTotals.forEach { (currency, amount) -> Text(s(R.string.repair_total, money(amount.toPlainString(), currency, locale))) }
                                Text(enumLabel("category", data.profile.category))
                                if (data.profile.brand.isNotBlank()) Text(s(R.string.brand) + ": " + data.profile.brand)
                                if (data.profile.size.isNotBlank()) Text(s(R.string.garment_size) + ": " + data.profile.size)
                                purchase?.let { Text(s(R.string.purchase_price) + ": " + money(it.amount.toPlainString(), it.currency, locale)) }
                                data.profile.purchaseDate?.let { Text(s(R.string.purchase_date) + ": " + LocalDate.parse(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))) }
                                TextButton(onClick = { editing = true }) { Text(s(R.string.edit_details)) }
                                Text(s(R.string.composition), style = MaterialTheme.typography.titleMedium)
                                Text(enumLabel("composition_source", data.profile.compositionSource))
                                if (data.parts.isEmpty()) Text(s(R.string.unknown))
                                data.parts.forEach { part ->
                                    val percent = part.percent?.let { NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 2 }.format(BigDecimal(it).movePointLeft(2)) } ?: s(R.string.percent_unknown)
                                    Text(enumLabel("fibre", part.material) + " · " + percent)
                                }
                                Text(s(R.string.composition_notice), style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(enabled = !garment.archived, onClick = { recordingWear = true }) { Text(s(R.string.record_wear)) }
                                Text(s(R.string.wear_day_notice), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        items(data.wears, key = { it.id }) { wear ->
                            val formattedDate = LocalDate.parse(wear.wornOn).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
                            val removeLabel = s(R.string.remove_wear_on, formattedDate)
                            Row(Modifier.fillMaxWidth()) {
                                Text(formattedDate, Modifier.weight(1f))
                                TextButton(modifier = Modifier.semantics { contentDescription = removeLabel }, onClick = { removingWear = wear }) { Text(s(R.string.remove_wear)) }
                            }
                        }
                    }
                }
                TextButton(onClick = close) { Text(s(R.string.close)) }
            }
        }
    }
    details?.let { data ->
        if (editing) ProfileEditorDialog(data, vm, { editing = false }) { editing = false; reload() }
    }
    if (recordingWear) WearRecordDialog(garment.id, vm, { recordingWear = false }) { recordingWear = false; reload() }
    removingWear?.let { wear -> AlertDialog(onDismissRequest = { removingWear = null }, text = { Text(s(R.string.remove_wear_confirm)) }, dismissButton = { TextButton(onClick = { removingWear = null }) { Text(s(R.string.cancel)) } }, confirmButton = { TextButton(onClick = { vm.removeWear(wear.id) { success -> if (success) { removingWear = null; reload() } } }) { Text(s(R.string.remove_wear)) } }) }
}

@Composable private fun ProfileEditorDialog(data: ProfileDetails, vm: GarmentViewModel, close: () -> Unit, saved: () -> Unit) {
    val initial = data.profile
    var brand by remember { mutableStateOf(initial.brand) }; var size by remember { mutableStateOf(initial.size) }
    var category by remember { mutableStateOf(initial.category) }
    var amount by remember { mutableStateOf(initial.purchaseAmount ?: "") }; var currency by remember { mutableStateOf(initial.purchaseCurrency) }
    var date by remember { mutableStateOf(initial.purchaseDate) }; var source by remember { mutableStateOf(initial.compositionSource) }
    var rows by remember { mutableStateOf(data.parts.map { it.material to (it.percent ?: "") }) }
    var labelChecked by remember { mutableStateOf(initial.compositionSource == "LABEL_TRANSCRIPTION") }
    var saving by remember { mutableStateOf(false) }; var error by remember { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val parsed = runCatching { rows.map { (fibre, percent) -> FibreShare(Fibre.valueOf(fibre), percent.takeIf { it.isNotBlank() }?.let { parseAmount(it, locale) }) }.also(Composition::validate) }.getOrNull()
    val validSource = source != "UNKNOWN" || rows.isEmpty()
    Dialog(onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 720.dp).fillMaxWidth(.94f).fillMaxHeight(.94f), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading(s(R.string.edit_details))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(brand, { brand = it.take(120) }, label = { Text(s(R.string.brand)) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(size, { size = it.take(40) }, label = { Text(s(R.string.garment_size)) }, modifier = Modifier.fillMaxWidth())
                    Choice(s(R.string.category), GarmentCategory.entries.map { it.name }, category, { enumLabel("category", it) }) { category = it }
                    OutlinedTextField(amount, { amount = it.take(18) }, label = { Text(s(R.string.purchase_price)) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(currency, { currency = it.uppercase(Locale.ROOT).take(3) }, label = { Text(s(R.string.currency)) }, modifier = Modifier.fillMaxWidth())
                    DateChoice(s(R.string.purchase_date), date) { date = it }
                    Heading(s(R.string.composition))
                    Text(s(R.string.composition_notice))
                    Choice(s(R.string.composition_source), CompositionSource.entries.map { it.name }, source, { enumLabel("composition_source", it) }) { source = it; labelChecked = false }
                    rows.forEachIndexed { index, row ->
                        Choice(s(R.string.fibre), Fibre.entries.map { it.name }, row.first, { enumLabel("fibre", it) }) { value -> rows = rows.toMutableList().also { it[index] = value to row.second }; labelChecked = false }
                        OutlinedTextField(row.second, { value -> rows = rows.toMutableList().also { it[index] = row.first to value.take(8) }; labelChecked = false }, label = { Text(s(R.string.percent_optional)) }, modifier = Modifier.fillMaxWidth())
                        TextButton(onClick = { rows = rows.filterIndexed { i, _ -> i != index }; labelChecked = false }) { Text(s(R.string.remove_fibre)) }
                    }
                    OutlinedButton(enabled = rows.size < Fibre.entries.size, onClick = { rows = rows + ("UNKNOWN" to ""); labelChecked = false }) { Text(s(R.string.add_fibre)) }
                    if (parsed == null || !validSource) Text(s(R.string.composition_error), color = MaterialTheme.colorScheme.error)
                    if (source == "LABEL_TRANSCRIPTION") Tick(s(R.string.composition_confirmation), labelChecked) { labelChecked = it }
                    if (error) Text(s(R.string.money_error), color = MaterialTheme.colorScheme.error)
                }
                Row {
                    TextButton(onClick = close) { Text(s(R.string.cancel)) }
                    Button(enabled = !saving && parsed != null && validSource && (source != "LABEL_TRANSCRIPTION" || labelChecked), onClick = {
                        try {
                            val price = amount.takeIf { it.isNotBlank() }?.let { parseAmount(it, locale) }
                            Money(price ?: BigDecimal.ZERO, currency)
                            val next = initial.copy(brand = brand.trim(), size = size.trim(), category = category, purchaseAmount = price?.toPlainString(), purchaseCurrency = currency, purchaseDate = date, compositionSource = source)
                            val parts = parsed!!.map { FabricPart(initial.garmentId, it.fibre.name, it.percent?.toPlainString()) }
                            saving = true
                            vm.saveProfile(next, parts) { success -> saving = false; if (success) saved() }
                        } catch (_: Exception) { error = true }
                    }) { Text(s(R.string.save_details)) }
                }
            }
        }
    }
}

@Composable private fun WearRecordDialog(id: String, vm: GarmentViewModel, close: () -> Unit, saved: () -> Unit) {
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var saving by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = close, title = { Text(s(R.string.record_wear)) }, text = {
        Column { DateChoice(s(R.string.worn_on), date, true) { if (it != null) date = it }; Text(s(R.string.wear_day_notice)) }
    }, dismissButton = { TextButton(onClick = close) { Text(s(R.string.cancel)) } }, confirmButton = {
        TextButton(enabled = !saving, onClick = { saving = true; vm.recordWear(WearDay(garmentId = id, wornOn = date)) { success -> saving = false; if (success) saved() } }) { Text(s(R.string.confirm_wear)) }
    })
}

@Composable fun RepairEditorDialog(garments: List<Garment>, vm: GarmentViewModel, repair: Repair, close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 720.dp).fillMaxWidth(.94f).fillMaxHeight(.94f), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { RepairForm(garments, vm, repair, close) }
                TextButton(onClick = close) { Text(s(R.string.close)) }
            }
        }
    }
}
