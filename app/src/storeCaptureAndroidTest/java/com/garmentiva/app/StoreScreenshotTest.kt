package com.garmentiva.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import org.json.JSONObject
import org.json.JSONArray
import java.security.MessageDigest

/** Only compiled when -PstoreCapture=true. Never targets the personal or QA package. */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private var language = "en"
    private fun text(en: String, fr: String) = if (language == "fr") fr else en
    private fun dialogText(value: String) = compose.onNode(hasText(value) and hasAnyAncestor(isDialog()))
    private fun list() = compose.onNode(hasScrollToIndexAction() and !hasAnyAncestor(isDialog()))
    private fun database() = Room.databaseBuilder(context, GarmentDatabase::class.java, "garmentiva.db").addMigrations(*GarmentDatabase.ALL_MIGRATIONS).build()

    private fun seed(locale: String): String {
        check(context.packageName == "com.garmentiva.app.preview") { "Only the isolated preview package may contain demonstration data" }
        LaundryNotifications.setEnabled(context, false)
        language = locale
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("language", locale).putBoolean("onboarded", true).commit()
        val db = database()
        val loadId = runBlocking {
            val dao = db.dao(); dao.deleteAll()
            val anchor = LocalDate.of(2026, 12, 1)
            val now = anchor.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            val shirt = Garment(id = "sample-shirt", name = text("Everyday cotton shirt", "Chemise en coton"), colour = "dark", fabric = "cotton", wash = "MACHINE", maxCelsius = 40, cycle = "NORMAL", bleach = "FORBIDDEN", tumble = "FORBIDDEN", iron = "ALLOWED", confirmed = true, confirmedAt = now - 86400000)
            dao.saveConfirmed(shirt, now - 86400000)
            dao.saveConfirmed(shirt.copy(maxCelsius = 30, cycle = "GENTLE", confirmedAt = now), now)
            val tee = shirt.copy(id = "sample-tee", name = text("Navy cotton T-shirt", "T-shirt bleu marine"), maxCelsius = 30, cycle = "GENTLE", confirmedAt = now)
            val wool = shirt.copy(id = "sample-wool", name = text("Favourite wool jumper", "Pull en laine préféré"), colour = "light", fabric = "wool", wash = "HAND", maxCelsius = 20, cycle = null, confirmedAt = now)
            val scarf = shirt.copy(id = "sample-scarf", name = text("Silk scarf", "Foulard en soie"), colour = "light", fabric = "silk", wash = "PROFESSIONAL_ONLY", maxCelsius = null, cycle = null, confirmedAt = now)
            listOf(tee, wool, scarf).forEach { dao.saveConfirmed(it, now) }
            val currency = if (locale == "fr") "EUR" else "GBP"
            dao.saveProfile(GarmentProfile(shirt.id, size = "M", category = "SHIRT", purchaseAmount = "60", purchaseCurrency = currency, purchaseDate = anchor.minusDays(40).toString(), compositionSource = "LABEL_TRANSCRIPTION"), listOf(FabricPart(shirt.id, "COTTON", "100")))
            dao.saveProfile(GarmentProfile(tee.id, compositionSource = "LABEL_TRANSCRIPTION"), listOf(FabricPart(tee.id, "COTTON", "100")))
            repeat(30) { day -> dao.recordWear(WearDay(id = "sample-wear-$day", garmentId = shirt.id, wornOn = anchor.minusDays(day.toLong()).toString(), recordedAt = now)) }
            dao.recordRepair(Repair(id = "sample-button", garmentId = shirt.id, description = text("Replace a missing button", "Remplacer un bouton manquant"), cost = "15", replacement = "80", currency = currency, createdAt = now, status = "COMPLETED"))
            dao.recordRepair(Repair(id = "sample-seam", garmentId = wool.id, description = text("Repair a loose seam", "Réparer une couture défaite"), cost = "0", replacement = null, currency = currency, createdAt = now - 1000, status = "IN_PROGRESS", costRecorded = false))
            dao.recordRepair(Repair(id = "sample-hem", garmentId = scarf.id, description = text("Mend a small snag", "Réparer un petit accroc"), cost = "0", replacement = null, currency = currency, createdAt = now - 2000, status = "PLANNED", costRecorded = false))
            dao.recordRepair(Repair(id = "sample-edge", garmentId = tee.id, description = text("Reinforce a hem", "Renforcer un ourlet"), cost = "0", replacement = null, currency = currency, createdAt = now - 3000, status = "PLANNED", costRecorded = false))
            dao.createLoad(listOf(shirt.id, tee.id), text("Everyday darks", "Lessive de couleurs foncées"), 45)
            dao.loads().first().single().id
        }
        db.close()
        return loadId
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        instrumentation.waitForIdleSync()
        instrumentation.uiAutomation.waitForIdle(800, 10000)
        val image = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            assertEquals("Capture only the verified landscape Fire configuration", 1920, image.width)
            assertEquals(1200, image.height)
            val path = File(context.getExternalFilesDir(null), "store/$language/$name.png")
            path.parentFile!!.mkdirs()
            path.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { image.recycle() }
    }

    private fun icons() {
        val dir = File(context.getExternalFilesDir(null), "store/icons").apply { mkdirs() }
        for (size in listOf(114, 512)) {
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val drawable = checkNotNull(context.getDrawable(R.drawable.ic_garmentiva))
            drawable.setBounds(0, 0, size, size)
            drawable.draw(Canvas(bitmap))
            File(dir, "icon-$size.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
        }
    }

    private fun provenance() {
        val dir = File(context.getExternalFilesDir(null), "store/$language")
        val files = dir.listFiles { file -> file.extension == "png" }!!.sortedBy { it.name }
        assertEquals(8, files.size)
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName!!
        val digest = MessageDigest.getInstance("SHA-256")
        File(context.applicationInfo.sourceDir).inputStream().use { input ->
            val buffer = ByteArray(32768)
            while (true) { val count = input.read(buffer); if (count < 0) break; digest.update(buffer, 0, count) }
        }
        val apkHash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val data = JSONObject().put("package", context.packageName).put("app_version", version)
            .put("apk_sha256", apkHash)
            .put("product_version", version.removeSuffix("-preview")).put("locale", language)
            .put("device_model", android.os.Build.MODEL).put("api", android.os.Build.VERSION.SDK_INT)
            .put("width", 1920).put("height", 1200).put("captured_at_utc", Instant.now().toString())
            .put("fixture", "Fictional demonstration records; no personal household data")
            .put("images", JSONArray(files.map { it.name }))
        File(dir, "capture-provenance.json").writeText(data.toString(2) + "\n")
    }

    private fun scenes(locale: String) {
        val loadId = seed(locale)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText("Garmentiva").assertExists()
            compose.waitUntil(10000) { compose.onAllNodesWithText(text("Active garments: 4", "Vêtements actifs : 4")).fetchSemanticsNodes().isNotEmpty() }
            icons()
            capture("01-home")

            compose.onNodeWithText(text("Garments", "Vêtements")).performClick()
            list().performScrollToIndex(0)
            capture("02-garments")
            fun garmentAction(label: String) {
                list().performScrollToNode(hasTestTag("garment-sample-shirt"))
                compose.onNode(hasText(label) and hasAnyAncestor(hasTestTag("garment-sample-shirt"))).performScrollTo().performClick()
            }
            garmentAction(text("Edit care record", "Modifier la fiche"))
            dialogText(text("Save confirmed record", "Enregistrer la fiche confirmée")).assertIsNotEnabled()
            capture("03-manual-label-review")
            dialogText(text("Cancel", "Annuler")).performClick()

            compose.onNodeWithText(text("Laundry", "Lessive")).performClick()
            list().performScrollToIndex(0)
            compose.onNodeWithText(text("Everyday cotton shirt", "Chemise en coton")).performScrollTo().performClick()
            compose.onNodeWithText(text("Navy cotton T-shirt", "T-shirt bleu marine")).performScrollTo().performClick()
            compose.onNodeWithText(text("Save planned load", "Enregistrer la lessive prévue")).performScrollTo().assertIsEnabled()
            capture("04-laundry-planner")
            list().performScrollToNode(hasTestTag("load-$loadId"))
            compose.onNode(hasText(text("Edit planned load", "Modifier la lessive prévue")) and hasAnyAncestor(hasTestTag("load-$loadId"))).performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithTag("edit-load-name").fetchSemanticsNodes().isNotEmpty() }
            capture("05-planned-load")
            dialogText(text("Cancel", "Annuler")).performClick()

            compose.onNodeWithText(text("Garments", "Vêtements")).performClick()
            garmentAction(text("Details, wears & costs", "Détails, ports et coûts"))
            compose.waitUntil(10000) { compose.onAllNodesWithTag("profile-content").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("profile-content").performScrollToIndex(0)
            capture("06-cost-per-wear")
            dialogText(text("Close", "Fermer")).performClick()

            compose.onNodeWithText(text("Care", "Entretien")).performClick()
            list().performScrollToIndex(4)
            list().performSemanticsAction(SemanticsActions.ScrollBy) { action -> action(0f, 8f * context.resources.displayMetrics.density) }
            compose.onNodeWithTag("repair-sample-button").assertExists()
            capture("07-repair-journal")

            compose.onNodeWithText(text("Garments", "Vêtements")).performClick()
            garmentAction(text("Confirmed label history", "Historique des étiquettes confirmées"))
            compose.waitUntil(10000) { compose.onAllNodes(hasText(text("Care record 2", "Fiche d’entretien 2")) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
            capture("08-care-history")
            dialogText(text("Close", "Fermer")).performClick()
        }
        provenance()
    }

    @Test fun englishScreenshots() = scenes("en")
    @Test fun frenchScreenshots() = scenes("fr")
}
