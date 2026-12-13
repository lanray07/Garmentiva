package com.garmentiva.app

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource as s
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.lifecycleScope
import com.garmentiva.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

class MainActivity : ComponentActivity() {
    internal lateinit var premiumController: PremiumController
    private var openLaundry by mutableIntStateOf(0)
    override fun attachBaseContext(base: android.content.Context) {
        val language = base.getSharedPreferences("settings", MODE_PRIVATE).getString("language", "") ?: ""
        val config = Configuration(base.resources.configuration)
        if (language.isNotEmpty()) { val locale = Locale.forLanguageTag(language); config.setLocale(locale); config.setLayoutDirection(locale) }
        super.attachBaseContext(base.createConfigurationContext(config))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        premiumController = createPremiumController(this)
        if (resources.getBoolean(R.bool.store_capture)) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        if (intent.getBooleanExtra(LaundryNotifications.OPEN_LAUNDRY, false)) {
            openLaundry++; intent.removeExtra(LaundryNotifications.OPEN_LAUNDRY)
        }
        setContent { Garmentiva(openLaundry = openLaundry) }
    }
    override fun onResume() {
        super.onResume()
        premiumController.resume()
        lifecycleScope.launch(Dispatchers.IO) { LaundryNotifications.reconcile(applicationContext) }
    }
    override fun onStop() { premiumController.pause(); super.onStop() }
    override fun onDestroy() { premiumController.close(); super.onDestroy() }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(LaundryNotifications.OPEN_LAUNDRY, false)) {
            openLaundry++; intent.removeExtra(LaundryNotifications.OPEN_LAUNDRY)
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && resources.getBoolean(R.bool.store_capture)) {
            WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable fun Garmentiva(vm: GarmentViewModel = viewModel(), openLaundry: Int = 0) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFFA8C5B5), primaryContainer = Color(0xFF244A43), onPrimaryContainer = Color(0xFFF5EBDD),
        secondary = Color(0xFFD4B18D), secondaryContainer = Color(0xFF493D30), onSecondaryContainer = Color(0xFFF5EBDD),
        background = Color(0xFF142723), surface = Color(0xFF20342F), surfaceVariant = Color(0xFF334A43),
        surfaceContainer = Color(0xFF20342F), surfaceContainerHigh = Color(0xFF2B4039), surfaceContainerHighest = Color(0xFF334A43)
    ) else lightColorScheme(
        primary = Color(0xFF244A43), primaryContainer = Color(0xFFDDE9DF), onPrimaryContainer = Color(0xFF244A43),
        secondary = Color(0xFF79512D), secondaryContainer = Color(0xFFEADBC8), onSecondaryContainer = Color(0xFF303840),
        background = Color(0xFFFAF8F3), surface = Color(0xFFFAF8F3), surfaceVariant = Color(0xFFECEFE7),
        surfaceContainer = Color(0xFFF3F0E8), surfaceContainerHigh = Color(0xFFECEFE7), surfaceContainerHighest = Color(0xFFE5EADF)
    )
    MaterialTheme(colorScheme = scheme) {
        val context = LocalContext.current
        val locale = LocalConfiguration.current.locales[0]
        SideEffect {
            (context as? Activity)?.let { activity ->
                WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        val prefs = remember { context.getSharedPreferences("settings", Activity.MODE_PRIVATE) }
        var onboarding by rememberSaveable { mutableStateOf(!prefs.getBoolean("onboarded", false)) }
        var page by rememberSaveable { mutableIntStateOf(0) }
        LaunchedEffect(openLaundry) { if (openLaundry > 0) page = 2 }
        val pageScroll = List(5) { rememberLazyListState() }
        var editing by remember { mutableStateOf<Garment?>(null) }
        var historyGarment by remember { mutableStateOf<Garment?>(null) }
        var detailsGarment by remember { mutableStateOf<Garment?>(null) }
        var editingRepair by remember { mutableStateOf<Repair?>(null) }
        val garments by vm.garments.collectAsStateWithLifecycle()
        val repairs by vm.repairs.collectAsStateWithLifecycle()
        val loads by vm.loads.collectAsStateWithLifecycle()
        val error by vm.error.collectAsStateWithLifecycle()
        var voiceNotice by remember { mutableStateOf(false) }
        val unavailable = s(R.string.voice_unavailable)
        val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.lowercase(Locale.ROOT)
            val command = when (spoken) { "home", "accueil" -> 0; "garments", "vêtements" -> 1; "laundry", "lessive" -> 2; "care", "entretien" -> 3; "more", "plus" -> 4; else -> null }
            if (result.resultCode == Activity.RESULT_OK && command != null) page = command else Toast.makeText(context, unavailable, Toast.LENGTH_LONG).show()
        }
        Surface(Modifier.fillMaxSize()) {
            BoxWithConstraints {
                val tablet = maxWidth >= 700.dp
                val labels = listOf(R.string.home, R.string.garments, R.string.laundry, R.string.care, R.string.more)
                val icons = listOf(Icons.Outlined.Home, Icons.Outlined.Checkroom, Icons.Outlined.LocalLaundryService, Icons.Outlined.FavoriteBorder, Icons.Outlined.Tune)
                Row {
                    if (tablet) NavigationRail(Modifier.fillMaxHeight().width(100.dp), header = { Spacer(Modifier.height(20.dp)); Text("G", fontFamily = FontFamily.Serif, fontSize = 32.sp); Spacer(Modifier.height(20.dp)) }) {
                        labels.forEachIndexed { index, label ->
                            NavigationRailItem(selected = page == index, onClick = { page = index }, icon = { Icon(icons[index], null) }, label = { Text(s(label)) })
                        }
                    }
                    Scaffold(
                        topBar = { Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(s(R.string.presentation_title), fontFamily = FontFamily.Serif, fontSize = 29.sp, color = MaterialTheme.colorScheme.primary); Text(s(R.string.tagline), style = MaterialTheme.typography.labelMedium) }; IconButton(onClick = { voiceNotice = true }) { Icon(Icons.Outlined.MicNone, s(R.string.voice)) } } },
                        bottomBar = { if (!tablet) NavigationBar { labels.forEachIndexed { index, label -> NavigationBarItem(selected = page == index, onClick = { page = index }, icon = { Icon(icons[index], null) }, label = { Text(s(label), maxLines = 1) }) } } }
                    ) { padding ->
                        LazyColumn(Modifier.padding(padding).fillMaxSize(), state = pageScroll[page], contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            when (page) {
                                0 -> {
                                    item { Hero() }
                                    item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Button(onClick = { editing = Garment(name = "") }, Modifier.weight(1f)) { Icon(Icons.Outlined.DocumentScanner, null); Spacer(Modifier.width(8.dp)); Text(s(R.string.scan)) } } }
                                    item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(s(R.string.garment_count, garments.count { !it.archived }))
                                        Text(s(R.string.load_count, loads.count { !it.completed && !it.cancelled }))
                                        Text(s(R.string.repair_count, repairs.size))
                                    } }
                                    item { Section(s(R.string.timer_note)) }
                                    if (garments.isEmpty()) item { EmptyCollection { editing = Garment(name = "") } }
                                    items(loads.filter { !it.completed && !it.cancelled }, key = { it.id }) { LoadCard(it, vm) }
                                }
                                1 -> {
                                    item { Heading(s(R.string.garments)); Button(onClick = { editing = Garment(name = "") }) { Text(s(R.string.add)) } }
                                    if (garments.isEmpty()) item { EmptyCollection { editing = Garment(name = "") } }
                                    items(garments, key = { it.id }) { garment ->
                                        Card(Modifier.fillMaxWidth().testTag("garment-${garment.id}")) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(garment.name, style = MaterialTheme.typography.titleLarge)
                                            Text(s(if (garment.archived) R.string.archived else if (garment.confirmed) R.string.confirmed else R.string.unconfirmed))
                                            Text(enumLabel("wash", garment.wash))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TextButton(onClick = { editing = garment }) { Text(s(R.string.edit)) }; TextButton(onClick = { vm.archive(garment.id, !garment.archived) }) { Text(s(if (garment.archived) R.string.restore else R.string.archive)) } }
                                            TextButton(onClick = { historyGarment = garment }) { Text(s(R.string.care_history)) }
                                            TextButton(onClick = { detailsGarment = garment }) { Text(s(R.string.garment_details)) }
                                        } }
                                    }
                                }
                                2 -> { item { Planner(garments.filter { !it.archived }, vm) }; items(loads, key = { it.id }) { LoadCard(it, vm) } }
                                3 -> {
                                    item { Heading(s(R.string.care)); Button(onClick = { editing = Garment(name = "") }) { Text(s(R.string.scan)) } }
                                    item { Section(s(R.string.recognition_blocked)) }
                                    item { Stains(garments.filter { !it.archived }) }
                                    item { RepairForm(garments, vm) }
                                    items(repairs, key = { it.id }) { repair -> RepairCard(repair, garments.find { it.id == repair.garmentId }?.name.orEmpty()) { editingRepair = repair } }
                                }
                                4 -> item { Settings(vm) }
                            }
                            item { Spacer(Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
        editing?.let { garment -> GarmentEditor(garment, onClose = { editing = null }, onSave = { record, done -> vm.save(record, done) }) }
        historyGarment?.let { garment -> CareHistoryDialog(garment, vm) { historyGarment = null } }
        detailsGarment?.let { garment -> GarmentDetailsDialog(garment, vm) { detailsGarment = null } }
        editingRepair?.let { repair -> RepairEditorDialog(garments, vm, repair) { editingRepair = null } }
        if (onboarding) AlertDialog(onDismissRequest = {}, title = { Text(s(R.string.onboarding_title)) }, text = { Text(s(R.string.onboarding_detail)) }, confirmButton = { TextButton(onClick = { prefs.edit().putBoolean("onboarded", true).apply(); onboarding = false }) { Text(s(R.string.begin)) } })
        if (error) AlertDialog(onDismissRequest = { vm.error.value = false }, text = { Text(s(R.string.operation_error)) }, confirmButton = { TextButton(onClick = { vm.error.value = false }) { Text(s(R.string.close)) } })
        if (voiceNotice) AlertDialog(onDismissRequest = { voiceNotice = false }, title = { Text(s(R.string.voice_notice)) }, text = { Text(s(R.string.voice_detail)) }, dismissButton = { TextButton(onClick = { voiceNotice = false }) { Text(s(R.string.cancel)) } }, confirmButton = { TextButton(onClick = {
            voiceNotice = false
            try { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())) } catch (_: Exception) { Toast.makeText(context, unavailable, Toast.LENGTH_LONG).show() }
        }) { Text(s(R.string.continue_action)) } })
    }
}
@Composable fun Heading(text: String) { Text(text, fontFamily = FontFamily.Serif, fontSize = 28.sp, color = MaterialTheme.colorScheme.primary) }
@Composable fun Section(text: String) { Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) { Text(text, Modifier.padding(20.dp), style = MaterialTheme.typography.bodyLarge) } }
@Composable fun Hero() {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF244A43)), shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.fillMaxWidth().padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Outlined.Checkroom, null, Modifier.size(60.dp), tint = Color(0xFFA8C5B5))
            Text(s(R.string.welcome), fontFamily = FontFamily.Serif, fontSize = 36.sp, lineHeight = 40.sp, color = Color(0xFFFAF8F3))
            Text(s(R.string.intro), color = Color(0xFFF5EBDD), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
@Composable fun EmptyCollection(add: () -> Unit) { Section(s(R.string.empty_detail)); TextButton(onClick = add) { Text(s(R.string.add)) } }
@Composable fun enumLabel(prefix: String, name: String): String {
    val context = LocalContext.current
    val id = context.resources.getIdentifier("${prefix}_${name.lowercase(Locale.ROOT)}", "string", context.packageName)
    return if (id == 0) s(R.string.unknown) else s(id)
}
@Composable fun Choice(label: String, values: List<String>, selected: String, text: @Composable (String) -> String = { it }, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column { Text(label, style = MaterialTheme.typography.labelLarge); Box { OutlinedButton(onClick = { expanded = true }, Modifier.fillMaxWidth()) { Text(text(selected)); Spacer(Modifier.weight(1f)); Icon(Icons.Outlined.ExpandMore, null) }; DropdownMenu(expanded, { expanded = false }) { values.forEach { value -> DropdownMenuItem(text = { Text(text(value)) }, onClick = { onSelect(value); expanded = false }) } } } }
}
@Composable fun Tick(label: String, checked: Boolean, change: (Boolean) -> Unit) { Row(Modifier.fillMaxWidth().clickable { change(!checked) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(checked, { change(it) }); Text(label, Modifier.weight(1f)) } }
@Composable fun GarmentEditor(initial: Garment, onClose: () -> Unit, onSave: (Garment, (Boolean) -> Unit) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initial.name) }; var fabric by remember { mutableStateOf(initial.fabric) }; var colour by remember { mutableStateOf(initial.colour) }
    var wash by remember { mutableStateOf(initial.wash) }; var temperature by remember { mutableStateOf(initial.maxCelsius?.toString().orEmpty()) }; var cycle by remember { mutableStateOf(initial.cycle ?: "UNKNOWN") }
    var bleach by remember { mutableStateOf(initial.bleach) }; var tumble by remember { mutableStateOf(initial.tumble) }; var iron by remember { mutableStateOf(initial.iron) }
    var notes by remember { mutableStateOf(initial.notes) }; var separate by remember { mutableStateOf(initial.separate) }
    var reviewedFields by remember { mutableStateOf<List<Any?>?>(null) }
    var image by remember { mutableStateOf(initial.image?.let(::File)) }; var busy by remember { mutableStateOf(false) }; var failed by remember { mutableStateOf(false) }; var poorLight by remember { mutableStateOf(false) }
    // Confirmation belongs to the exact current form and photo, never a later edit.
    fun reviewFields(): List<Any?> = listOf(name, fabric, colour, separate, wash, temperature, cycle, bleach, tumble, iron, notes, image?.path)
    fun labelChecked() = reviewedFields != null && reviewedFields == reviewFields()
    var cameraFile by remember { mutableStateOf<File?>(null) }
    fun import(uri: android.net.Uri) { scope.launch { busy = true; failed = false; try { val result = withContext(Dispatchers.IO) { LabelImage.import(context, uri) }; image = result; poorLight = withContext(Dispatchers.IO) { LabelImage.poorLighting(result) } } catch (_: Exception) { failed = true }; busy = false } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { import(it) } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success -> if (success) cameraFile?.let { file -> import(FileProvider.getUriForFile(context, "${context.packageName}.files", file)) } }
    Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        StoreCapturePresentation()
        Surface(Modifier.widthIn(max = 720.dp).fillMaxWidth(.94f).fillMaxHeight(.95f), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp)) {
                Heading(s(R.string.edit))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Section(s(R.string.recognition_blocked))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { gallery.launch(arrayOf("image/jpeg", "image/png", "image/webp")) }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text(s(R.string.import_image)) }
                        OutlinedButton(onClick = { try { val file = File(context.cacheDir.resolve("captures").apply { mkdirs() }, "${java.util.UUID.randomUUID()}.jpg"); cameraFile = file; camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", file)) } catch (_: Exception) { failed = true } }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text(s(R.string.capture)) }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (failed) Text(s(R.string.image_error), color = MaterialTheme.colorScheme.error)
                    image?.let { file ->
                        val bitmap = remember(file.path) { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
                        bitmap?.let { Image(it, s(R.string.photo), Modifier.fillMaxWidth().height(180.dp)) }
                        Column { listOf(true to R.string.rotate, false to R.string.crop).forEach { (rotate, label) -> TextButton(enabled = !busy, onClick = { scope.launch { busy = true; try { image = withContext(Dispatchers.IO) { LabelImage.transform(context, file, rotate) } } catch (_: Exception) { failed = true }; busy = false } }) { Text(s(label)) } } }
                    }
                    if (poorLight) Text(s(R.string.quality))
                    OutlinedTextField(name, { name = it.take(120) }, label = { Text(s(R.string.name)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Choice(s(R.string.fabric), listOf("", "cotton", "wool", "silk", "synthetic", "mixed"), fabric, { key -> resourceLabel(key) }) { fabric = it }
                    Choice(s(R.string.colour), listOf("", "white", "light", "dark"), colour, { key -> resourceLabel(key) }) { colour = it }
                    Tick(s(R.string.separate), separate) { separate = it }
                    Choice(s(R.string.wash), Wash.entries.map { it.name }, wash, { enumLabel("wash", it) }) { wash = it }
                    OutlinedTextField(temperature, { temperature = it.filter(Char::isDigit).take(2) }, label = { Text(s(R.string.temperature)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Choice(s(R.string.cycle), listOf("UNKNOWN") + Cycle.entries.map { it.name }, cycle, { enumLabel("cycle", it) }) { cycle = it }
                    listOf(Triple(R.string.bleach, bleach, { value: String -> bleach = value }), Triple(R.string.tumble, tumble, { value: String -> tumble = value }), Triple(R.string.iron, iron, { value: String -> iron = value })).forEach { (label, selected, change) -> Choice(s(label), Restriction.entries.map { it.name }, selected, { enumLabel("restriction", it) }, change) }
                    OutlinedTextField(notes, { notes = it.take(2000) }, label = { Text(s(R.string.notes)) }, modifier = Modifier.fillMaxWidth())
                    Tick(s(R.string.confirmation), labelChecked()) { reviewedFields = if (it) reviewFields() else null }
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                    TextButton(onClick = onClose) { Text(s(R.string.cancel)) }
                    Button(enabled = !busy && labelChecked() && name.isNotBlank() && (temperature.isBlank() || temperature.toIntOrNull() in 1..95), onClick = {
                        // Recheck at click time as well as in the rendered enabled state.
                        if (!labelChecked()) return@Button
                        val selected = Care(Wash.valueOf(wash), temperature.toIntOrNull(), cycle.takeUnless { it == "UNKNOWN" }?.let(Cycle::valueOf), Restriction.valueOf(bleach), Restriction.valueOf(tumble), Restriction.valueOf(iron), specialInstructions = notes)
                        val confirmed = RecognitionReview.confirm(RecognitionResult(Review.UNSUPPORTED), selected, labelChecked())
                        busy = true
                        onSave(initial.copy(name = name.trim(), fabric = fabric, colour = colour, separate = separate, wash = wash, maxCelsius = confirmed.maxCelsius, cycle = confirmed.cycle?.name, bleach = bleach, tumble = tumble, iron = iron, notes = notes.trim(), confirmed = true, confirmedAt = System.currentTimeMillis(), image = image?.path)) { success ->
                            busy = false
                            if (success) onClose()
                        }
                    }) { Text(s(R.string.save)) }
                }
            }
        }
    }
}
@Composable fun resourceLabel(key: String): String { val context = LocalContext.current; val id = context.resources.getIdentifier(key, "string", context.packageName); return if (id != 0) s(id) else s(R.string.unknown) }

@Composable fun Stains(garments: List<Garment>) {
    var id by remember { mutableStateOf("") }; var previous by remember { mutableStateOf(false) }; var products by remember { mutableStateOf(setOf<Product>()) }; var result by remember { mutableStateOf<StainDecision?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(s(R.string.stains)); Text(s(R.string.stain_intro))
        Choice(s(R.string.select_garment), listOf("") + garments.map { it.id }, id, { value -> garments.find { it.id == value }?.name ?: s(R.string.unknown) }) { id = it; result = null }
        Tick(s(R.string.previous), previous) { previous = it; result = null }
        Text(s(R.string.products))
        Product.entries.filter { it != Product.NONE }.forEach { product -> Tick(enumLabel("product", product.name), product in products) { on -> products = if (on) products + product else products - product; result = null } }
        Button(onClick = { val garment = garments.find { it.id == id }; result = StainSafety.assess(garment?.care() ?: Care(), garment?.fabric?.isNotBlank() == true, products, previous) }) { Text(s(R.string.assess)) }
        result?.let { Section(enumLabel("stain", it.name)) }
        Text(s(R.string.safety_source), style = MaterialTheme.typography.bodySmall)
    }
}
fun money(amount: String, code: String, locale: Locale): String {
    val selectedCurrency = requireNotNull(Currency.getInstance(code))
    return NumberFormat.getCurrencyInstance(locale).apply {
        currency = selectedCurrency
        minimumFractionDigits = selectedCurrency.defaultFractionDigits
        maximumFractionDigits = selectedCurrency.defaultFractionDigits
    }.format(BigDecimal(amount))
}
fun parseAmount(text: String, locale: Locale): BigDecimal {
    val separator = java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator
    val normalized = text.trim().replace(separator, '.')
    require(normalized.matches(Regex("[0-9]+(?:\\.[0-9]+)?")))
    return BigDecimal(normalized)
}
@Composable fun RepairForm(garments: List<Garment>, vm: GarmentViewModel, initial: Repair? = null, onSaved: () -> Unit = {}) {
    val locale = LocalConfiguration.current.locales[0]
    var id by remember { mutableStateOf(initial?.garmentId ?: "") }; var description by remember { mutableStateOf(initial?.description ?: "") }; var cost by remember { mutableStateOf(initial?.takeIf { it.costRecorded }?.cost ?: "") }; var replacement by remember { mutableStateOf(initial?.replacement ?: "") }; var currency by remember { mutableStateOf(initial?.currency ?: "GBP") }; var error by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(initial?.status ?: "PLANNED") }
    var saving by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(s(R.string.repairs))
        if (initial == null) Choice(s(R.string.select_garment), listOf("") + garments.map { it.id }, id, { value -> garments.find { it.id == value }?.name ?: s(R.string.unknown) }) { id = it }
        else Text(garments.find { it.id == id }?.name ?: s(R.string.unknown))
        Choice(s(R.string.repair_status), RepairStatus.entries.map { it.name }, status, { enumLabel("repair_status", it) }) { status = it }
        OutlinedTextField(description, { description = it.take(1000) }, label = { Text(s(R.string.repair_description)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(cost, { cost = it.take(18) }, label = { Text(s(R.string.cost)) }, modifier = Modifier.fillMaxWidth())
        Text(s(R.string.repair_cost_notice))
        OutlinedTextField(replacement, { replacement = it.take(18) }, label = { Text(s(R.string.replacement)) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(currency, { currency = it.uppercase(Locale.ROOT).take(3) }, label = { Text(s(R.string.currency)) }, modifier = Modifier.fillMaxWidth())
        if (error) Text(s(R.string.money_error), color = MaterialTheme.colorScheme.error)
        Button(enabled = !saving && garments.any { it.id == id } && description.isNotBlank(), onClick = {
            try {
                val paid = cost.takeIf { it.isNotBlank() }?.let { parseAmount(it, locale) }
                require(status != "COMPLETED" || paid != null)
                val estimate = replacement.takeIf { it.isNotBlank() }?.let { parseAmount(it, locale) }
                Money(paid ?: BigDecimal.ZERO, currency); estimate?.let { Money(it, currency) }
                val record = (initial ?: Repair(garmentId = id, description = "", cost = "0", replacement = null, currency = currency)).copy(description = description.trim(), cost = (paid ?: BigDecimal.ZERO).toPlainString(), costRecorded = paid != null, replacement = estimate?.toPlainString(), currency = currency, status = status)
                saving = true
                vm.repair(record) { success -> saving = false; if (success) { description = ""; cost = ""; replacement = ""; error = false; onSaved() } }
            } catch (_: Exception) { error = true }
        }) { Text(s(R.string.record_repair)) }
    }
}
@Composable fun RepairCard(repair: Repair, garment: String, edit: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    Card(Modifier.fillMaxWidth().testTag("repair-${repair.id}")) { Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(garment, style = MaterialTheme.typography.titleLarge); Text(repair.description)
        Text(enumLabel("repair_status", repair.status))
        Text(if (repair.costRecorded) s(R.string.recorded_cost, money(repair.cost, repair.currency, locale)) else s(R.string.cost_not_recorded))
        if (repair.status == "COMPLETED" && repair.costRecorded) repair.replacement?.let { val avoided = Finances.potentialAvoided(Money(BigDecimal(it), repair.currency), Money(BigDecimal(repair.cost), repair.currency)); Text(s(R.string.avoided, money(avoided.amount.toPlainString(), avoided.currency, locale))) }
        TextButton(onClick = edit) { Text(s(R.string.edit_repair)) }
    } }
}
@Composable fun Settings(vm: GarmentViewModel) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val prefs = remember { context.getSharedPreferences("settings", Activity.MODE_PRIVATE) }
    var delete by remember { mutableStateOf(false) }
    val speechText = s(R.string.stain_do_not_mix)
    val ttsUnavailable = s(R.string.tts_unavailable)
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var speechReady by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { val engine = TextToSpeech(context) { status -> speechReady = status == TextToSpeech.SUCCESS }; tts = engine; onDispose { engine.stop(); engine.shutdown() } }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Heading(s(R.string.more))
        LaundryNotificationSettings()
        val languages = if (context.resources.getBoolean(R.bool.commercial_lat))
            listOf("", "en", "fr", "es", "de", "it", "pt-BR", "nl", "pl", "ar", "hi", "ja", "ko", "zh-Hans", "zh-Hant", "tr", "id", "sv")
            else listOf("", "en", "fr")
        Choice(s(R.string.language), languages, prefs.getString("language", "") ?: "", {
            if (it.isEmpty()) s(R.string.system_language) else Locale.forLanguageTag(it).getDisplayName(Locale.forLanguageTag(it))
        }) { prefs.edit().putString("language", it).apply(); (context as? Activity)?.recreate() }
        Text(s(R.string.language_note))
        Heading(s(R.string.privacy)); PrivacyDetailText()
        OutlinedButton(onClick = { SupportLinks.open(context, SupportLinks.PRIVACY) }) { Text(s(R.string.privacy_policy_link)) }
        OutlinedButton(onClick = { SupportLinks.open(context, SupportLinks.SUPPORT) }) { Text(s(R.string.support_project)) }
        OutlinedButton(onClick = { SupportLinks.open(context, SupportLinks.EMAIL_URI) }) { Text(s(R.string.support_email_link)) }
        Text(s(R.string.support_contact, SupportLinks.EMAIL))
        OutlinedButton(onClick = { val engine = tts; if (speechReady && engine != null && engine.setLanguage(locale) >= 0) engine.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, "safety") else Toast.makeText(context, ttsUnavailable, Toast.LENGTH_LONG).show() }) { Text(s(R.string.speak)) }
        TextButton(onClick = { tts?.stop() }) { Text(s(R.string.stop_speaking)) }
        TesterSignInPanel()
        PremiumPanel()
        ReportExportPanel(vm)
        BackupPanel(vm)
        TextButton(onClick = { delete = true }) { Text(s(R.string.delete_data)) }
    }
    if (delete) AlertDialog(onDismissRequest = { delete = false }, text = { Text(s(R.string.delete_confirm)) }, dismissButton = { TextButton(onClick = { delete = false }) { Text(s(R.string.cancel)) } }, confirmButton = { TextButton(onClick = {
        if (clearTesterSessions(context)) { vm.deleteAll(); delete = false }
        else Toast.makeText(context, context.getString(R.string.operation_error), Toast.LENGTH_LONG).show()
    }) { Text(s(R.string.delete)) } })
}
