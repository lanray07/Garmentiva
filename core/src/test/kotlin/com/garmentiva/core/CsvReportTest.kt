package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test
import java.io.OutputStream
import java.io.IOException

class CsvReportTest {
    private fun csv(vararg cells: String?) = String(CsvReport.encode(cells.indices.map { "c$it" }, sequenceOf(cells.toList())), Charsets.UTF_8)
    @Test fun preservesUnicodeQuotesCommasMultilineAndUnknownValues() {
        val text = csv("雪,é", "a\"b\nnext", null, "0", "2026-12-12")
        assertTrue(text.startsWith("\uFEFF\"c0\""))
        assertTrue(text.endsWith("\"雪,é\",\"a\"\"b\nnext\",\"\",\"0\",\"2026-12-12\"\r\n"))
    }
    @Test fun neutralizesFormulaPrefixesEvenAfterWhitespaceOrBom() {
        for (value in listOf("=HYPERLINK(\"bad\")", "+1", "-1", "@SUM(1)", "  =1", "\uFEFF=1", "\ttext", "\rtext", "\ntext", "＝1", "＋1", "－1", "＠SUM(1)"))
            assertTrue(csv(value).endsWith("\"\t" + value.replace("\"", "\"\"") + "\"\r\n"))
        assertTrue(csv("shirt-1").endsWith("\"shirt-1\"\r\n"))
    }
    @Test fun malformedShapeAndOversizedCellsRejectBeforeDelivery() {
        assertThrows(IllegalArgumentException::class.java) { CsvReport.encode(listOf("x"), sequenceOf(listOf("a", "b"))) }
        assertThrows(IllegalArgumentException::class.java) { csv("a\u0000b") }
        assertThrows(IllegalArgumentException::class.java) { csv("x".repeat(65_537)) }
        assertThrows(IllegalArgumentException::class.java) { CsvReport.encode(listOf("x", "x"), emptySequence()) }
    }
    @Test fun boundsRowsAndEncodedBytesIncludingMultibyteText() {
        assertThrows(IllegalArgumentException::class.java) {
            CsvReport.encode(listOf("x"), generateSequence { listOf("x") }.take(CsvReport.MAX_ROWS + 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CsvReport.encode(listOf("x"), generateSequence { listOf("雪".repeat(65_536)) }.take(100))
        }
    }
    @Test fun failedWriteFlushOrCloseNeverReturnsSuccessAndAlwaysCloses() {
        for (failure in listOf("none", "write", "flush", "close")) {
            val events = mutableListOf<String>()
            val stream = object : OutputStream() {
                override fun write(value: Int) { events += "write"; if (failure == "write") throw IOException() }
                override fun flush() { events += "flush"; if (failure == "flush") throw IOException() }
                override fun close() { events += "close"; if (failure == "close") throw IOException() }
            }
            if (failure == "none") CsvReport.write(byteArrayOf(1, 2, 3)) { stream }
            else assertThrows(IOException::class.java) { CsvReport.write(byteArrayOf(1, 2, 3)) { stream } }
            assertEquals("close", events.last())
            if (failure == "none") assertEquals(listOf("write", "write", "write", "flush", "close"), events)
        }
    }
}
