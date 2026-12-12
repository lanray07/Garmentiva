package com.garmentiva.app

import android.content.res.Configuration
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

/** In-memory Room fixtures only. No product records or user-selected files are changed. */
class ReportExportTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun transactionalReportsPreserveUnknownAmountsCurrenciesAndUnicode() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, GarmentDatabase::class.java).build()
        try {
            val dao = db.dao()
            val garment = Garment(id = "report-garment", name = "=雪,\"linen\"", image = "/private/not-exported.jpg", notes = "private care instructions")
            dao.save(garment)
            dao.saveProfile(GarmentProfile(garment.id, brand = "Étoile", category = "SHIRT"), emptyList())
            dao.recordRepair(Repair(id = "unknown", garmentId = garment.id, description = "@repair", cost = "0", replacement = null,
                currency = "EUR", status = "PLANNED", costRecorded = false))
            dao.recordRepair(Repair(id = "zero", garmentId = garment.id, description = "Free repair", cost = "0", replacement = "25.00",
                currency = "GBP", status = "COMPLETED"))
            dao.recordWear(WearDay(id = "wear", garmentId = garment.id, wornOn = "2020-01-01"))
            val before = dao.reportSnapshot()
            val english = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) })
            val french = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.FRENCH) })
            for (localized in listOf(english, french)) for (kind in ReportKind.entries) {
                val csv = String(ReportCsv.encode(localized, kind, before, ReportOptions(true, true, true)), Charsets.UTF_8)
                assertTrue(csv.startsWith("\uFEFF")); assertTrue(csv.contains("\t=雪,\"\"linen\"\""))
                assertFalse(csv.contains(garment.image!!)); assertFalse(csv.contains(garment.notes))
                if (kind == ReportKind.REPAIRS) {
                    assertTrue(csv.contains("\"\",\"EUR\",\"\"")) // Unknown cost stays blank.
                    assertTrue(csv.contains("\"0\",\"GBP\",\"25.00\"")) // Recorded free is zero.
                    assertTrue(csv.contains("\t@repair"))
                }
                if (kind == ReportKind.GARMENTS) {
                    assertTrue(csv.contains(if (localized == french) "Chemise" else "Shirt"))
                    assertTrue(csv.endsWith("\"\",\"\",\"\",\"1\"\r\n")) // No invented purchase price/currency/date.
                }
                if (kind == ReportKind.WEAR) assertTrue(csv.contains("2020-01-01"))
            }
            assertEquals(before, dao.reportSnapshot())
        } finally { db.close() }
    }
    @Test fun orphanRecordsCannotProduceMisleadingReport() {
        val data = ReportSnapshot(emptyList(), emptyList(), emptyList(),
            listOf(WearDay(garmentId = "missing", wornOn = "2020-01-01")))
        assertThrows(IllegalArgumentException::class.java) { ReportCsv.encode(context, ReportKind.WEAR, data) }
    }
    @Test fun emptyCollectionStillProducesDocumentedHeaderWithoutFakeRows() {
        val data = ReportSnapshot(emptyList(), emptyList(), emptyList(), emptyList())
        for (kind in ReportKind.entries) {
            val text = String(ReportCsv.encode(context, kind, data), Charsets.UTF_8)
            assertEquals(1, text.count { it == '\n' })
            assertTrue(text.startsWith("\uFEFF\"")); assertFalse(text.contains("private"))
        }
    }
    @Test fun financialAmountsAndDescriptionsAreExcludedUntilExplicitlyIncluded() {
        val garment = Garment(id = "privacy-garment", name = "Private garment")
        val data = ReportSnapshot(listOf(garment), listOf(GarmentProfile(garment.id, purchaseAmount = "80.00")),
            listOf(Repair(garmentId = garment.id, description = "private-note-unique", cost = "12.00", replacement = "90.00", currency = "GBP")), emptyList())
        for (kind in listOf(ReportKind.GARMENTS, ReportKind.REPAIRS)) {
            val redacted = String(ReportCsv.encode(context, kind, data), Charsets.UTF_8)
            for (value in listOf("80.00", "12.00", "90.00", "private-note-unique")) assertFalse(redacted.contains(value))
        }
        val garments = String(ReportCsv.encode(context, ReportKind.GARMENTS, data, ReportOptions(purchaseAmounts = true)), Charsets.UTF_8)
        assertTrue(garments.contains("80.00"))
        val repairs = String(ReportCsv.encode(context, ReportKind.REPAIRS, data, ReportOptions(repairAmounts = true, descriptions = true)), Charsets.UTF_8)
        assertTrue(repairs.contains("12.00")); assertTrue(repairs.contains("90.00")); assertTrue(repairs.contains("private-note-unique"))
    }
}
