package com.garmentiva.app

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import com.garmentiva.core.CsvReport
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

internal enum class ReportStatus { IDLE, WRITING, SAVED, FAILED }

/** Owned by the retained ViewModel; an Activity recreation cannot cancel a report write. */
internal class ReportExporter(context: Context, private val scope: CoroutineScope,
    private val snapshot: suspend () -> ReportSnapshot) {
    private val app = context.applicationContext
    val state = MutableStateFlow(ReportStatus.IDLE)
    @Synchronized fun reset() { if (state.value != ReportStatus.WRITING) state.value = ReportStatus.IDLE }
    @Synchronized fun fail() { if (state.value != ReportStatus.WRITING) state.value = ReportStatus.FAILED }
    @Synchronized fun write(uri: Uri, kind: ReportKind, options: ReportOptions, language: String) {
        if (state.value == ReportStatus.WRITING) return
        state.value = ReportStatus.WRITING
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    require(uri.scheme == "content" && language.length in 2..64)
                    val localized = app.createConfigurationContext(Configuration(app.resources.configuration).apply {
                        setLocale(Locale.forLanguageTag(language))
                    })
                    val bytes = ReportCsv.encode(localized, kind, snapshot(), options)
                    CsvReport.write(bytes) { checkNotNull(app.contentResolver.openOutputStream(uri, "wt")) }
                }
                state.value = ReportStatus.SAVED
            } catch (cancelled: CancellationException) { state.value = ReportStatus.IDLE; throw cancelled }
            catch (_: Exception) { state.value = ReportStatus.FAILED }
        }
    }
}
