package com.garmentiva.core

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/** RFC 4180 UTF-8 CSV with spreadsheet formula neutralization. Not a backup. */
object CsvReport {
    const val MAX_ROWS = 10_000
    const val MAX_BYTES = 16 * 1024 * 1024

    /** Success follows flush AND close; all provider errors propagate to the UI. */
    fun write(bytes: ByteArray, open: () -> OutputStream) {
        require(bytes.size in 3..MAX_BYTES)
        open().use { output -> output.write(bytes); output.flush() }
    }

    fun encode(headers: List<String>, rows: Sequence<List<String?>>): ByteArray {
        require(headers.isNotEmpty() && headers.size <= 64 && headers.distinct().size == headers.size)
        val output = ByteArrayOutputStream()
        // BOM improves UTF-8 detection in spreadsheet applications.
        output.write(byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()))
        fun line(cells: List<String?>) {
            require(cells.size == headers.size)
            val text = cells.joinToString(",") { value ->
                val raw = value.orEmpty()
                require(raw.length <= 65_536 && '\u0000' !in raw)
                // Quoting alone does not prevent spreadsheet formula execution.
                val first = raw.dropWhile { it.isWhitespace() || it == '\uFEFF' }.firstOrNull()
                val sensitive = first in listOf('=', '+', '-', '@', '＝', '＋', '－', '＠') ||
                    raw.firstOrNull() in listOf('\t', '\r', '\n')
                // Tab is retained as data. Spreadsheet implementations differ;
                // this report is not a byte-exact backup or a safe formula format.
                val safe = if (sensitive) "\t$raw" else raw
                "\"" + safe.replace("\"", "\"\"") + "\""
            } + "\r\n"
            val bytes = text.toByteArray(Charsets.UTF_8)
            require(output.size().toLong() + bytes.size <= MAX_BYTES)
            output.write(bytes)
        }
        line(headers)
        var count = 0
        for (row in rows) { require(++count <= MAX_ROWS); line(row) }
        return output.toByteArray()
    }
}
