package com.garmentiva.app

import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

/** Actual ContentResolver writes to unique app-private QA fixtures, never user documents. */
class ReportFileTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == "com.garmentiva.app.qa")
    }
    private val snapshot = ReportSnapshot(listOf(Garment(id = "report-fixture", name = "Fixture garment")), emptyList(), emptyList(), emptyList())
    private fun file() = File(context.cacheDir, "captures/qa-report-${UUID.randomUUID()}.csv").also { check(it.parentFile!!.mkdirs() || it.parentFile!!.isDirectory) }
    private suspend fun finished(exporter: ReportExporter) = withTimeout(15_000) {
        while (exporter.state.value == ReportStatus.WRITING) delay(20)
    }
    @Test fun actualContentProviderWriteClosesSuccessfullyAndFileUriIsRejected() = runBlocking {
        val output = file(); val forbidden = file()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val exporter = ReportExporter(context, scope) { snapshot }
        try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".files", output)
            exporter.write(uri, ReportKind.GARMENTS, ReportOptions(), "en")
            finished(exporter); assertEquals(ReportStatus.SAVED, exporter.state.value)
            assertArrayEquals(ReportCsv.encode(context, ReportKind.GARMENTS, snapshot), output.readBytes())
            exporter.write(Uri.fromFile(forbidden), ReportKind.GARMENTS, ReportOptions(), "en")
            finished(exporter); assertEquals(ReportStatus.FAILED, exporter.state.value)
            assertFalse(forbidden.exists())
        } finally { scope.cancel(); output.delete(); forbidden.delete() }
    }
    @Test fun activityRecreationRetainsOwnerAndFinishesPendingWrite() = runBlocking {
        val output = file(); val gate = CompletableDeferred<Unit>()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            lateinit var owner: GarmentViewModel
            lateinit var exporter: ReportExporter
            scenario.onActivity { activity ->
                owner = ViewModelProvider(activity)[GarmentViewModel::class.java]
                exporter = ReportExporter(context, owner.viewModelScope) { gate.await(); snapshot }
                val uri = FileProvider.getUriForFile(context, context.packageName + ".files", output)
                exporter.write(uri, ReportKind.GARMENTS, ReportOptions(), "en")
                assertEquals(ReportStatus.WRITING, exporter.state.value)
            }
            scenario.recreate()
            scenario.onActivity { assertSame(owner, ViewModelProvider(it)[GarmentViewModel::class.java]) }
            assertEquals(ReportStatus.WRITING, exporter.state.value)
            gate.complete(Unit); finished(exporter)
            assertEquals(ReportStatus.SAVED, exporter.state.value)
            assertTrue(output.length() > 3)
        } finally { gate.complete(Unit); scenario.close(); output.delete() }
    }
}
