package com.garmentiva.app

import android.content.Context
import com.garmentiva.core.CsvReport
import java.util.Locale

enum class ReportKind { GARMENTS, REPAIRS, WEAR }
data class ReportOptions(val purchaseAmounts: Boolean = false, val repairAmounts: Boolean = false,
    val descriptions: Boolean = false)

/** Stable machine column IDs; localized category/status values; ISO dates and decimal amounts.
 * No photo paths, credentials, receipts or inferred care instructions are exported. */
object ReportCsv {
    fun encode(context: Context, kind: ReportKind, data: ReportSnapshot, options: ReportOptions = ReportOptions()): ByteArray {
        val garments = data.garments.associateBy { it.id }
        require(garments.size == data.garments.size)
        require(data.profiles.all { it.garmentId in garments } && data.repairs.all { it.garmentId in garments } &&
            data.wears.all { it.garmentId in garments })
        fun label(prefix: String, value: String): String {
            val id = context.resources.getIdentifier("${prefix}_${value.lowercase(Locale.ROOT)}", "string", context.packageName)
            return context.getString(if (id == 0) R.string.unknown else id)
        }
        return when (kind) {
            ReportKind.GARMENTS -> {
                val profiles = data.profiles.associateBy { it.garmentId }
                val counts = data.wears.groupingBy { it.garmentId }.eachCount()
                CsvReport.encode(listOf("garment_id", "name", "brand", "size", "category", "archived",
                    "purchase_date_iso", "purchase_amount", "purchase_currency", "recorded_wear_days"),
                    data.garments.asSequence().map { garment ->
                        val profile = profiles[garment.id]
                        listOf(garment.id, garment.name, profile?.brand, profile?.size,
                            label("category", profile?.category ?: "UNKNOWN"), garment.archived.toString(),
                            profile?.purchaseDate, profile?.purchaseAmount?.takeIf { options.purchaseAmounts },
                            profile?.purchaseCurrency?.takeIf { options.purchaseAmounts && profile.purchaseAmount != null }, (counts[garment.id] ?: 0).toString())
                    })
            }
            ReportKind.REPAIRS -> CsvReport.encode(listOf("repair_id", "garment_id", "garment_name", "description",
                "status", "recorded_cost", "currency", "estimated_replacement_cost", "recorded_at_epoch_ms"),
                data.repairs.asSequence().map { repair -> listOf(repair.id, repair.garmentId,
                    garments.getValue(repair.garmentId).name, repair.description.takeIf { options.descriptions }, label("repair_status", repair.status),
                    repair.cost.takeIf { options.repairAmounts && repair.costRecorded }, repair.currency.takeIf { options.repairAmounts },
                    repair.replacement.takeIf { options.repairAmounts }, repair.createdAt.toString()) })
            ReportKind.WEAR -> CsvReport.encode(listOf("wear_id", "garment_id", "garment_name", "worn_on_iso", "recorded_at_epoch_ms"),
                data.wears.asSequence().map { wear -> listOf(wear.id, wear.garmentId,
                    garments.getValue(wear.garmentId).name, wear.wornOn, wear.recordedAt.toString()) })
        }
    }
}
