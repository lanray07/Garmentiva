package com.garmentiva.ocrprobe

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.UUID
import kotlin.math.abs

/** Synthetic numerical conversion/runtime conformance, never garment accuracy. */
class OcrParityTest {
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
    private fun processMemory(): JSONObject {
        val result = JSONObject()
        File("/proc/self/status").useLines { lines ->
            lines.filter { it.startsWith("VmRSS:") || it.startsWith("VmHWM:") }.forEach { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size == 3 && parts[2] == "kB") result.put(parts[0].removeSuffix(":"), parts[1].toLong())
            }
        }
        return result
    }
    @Test fun pinnedConvertedModelMatchesSyntheticPaddleReferencesWithoutNetworkPermission() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName == "com.garmentiva.ocrprobe")
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.INTERNET))
        val assets = instrumentation.context.assets
        fun read(name: String, limit: Int): ByteArray {
            require(name.matches(Regex("[A-Za-z0-9_.-]+")))
            return assets.open(name).use { stream ->
                val buffer = ByteArrayOutputStream(minOf(limit, 65536)); val chunk = ByteArray(8192)
                while (true) {
                    val count = stream.read(chunk); if (count < 0) break
                    require(buffer.size() + count <= limit); buffer.write(chunk, 0, count)
                }
                require(buffer.size() > 0); buffer.toByteArray()
            }
        }
        val report = JSONObject().put("scope", "Eight synthetic text tensors; conversion and CPU runtime conformance only")
            .put("runtime_enabled", false).put("submission_ready", false).put("test_completed", false)
            .put("run_id", InstrumentationRegistry.getArguments().getString("probe_run_id") ?: UUID.randomUUID().toString())
            .put("internet_permission_granted", false).put("care_instructions_produced", false)
            .put("garment_accuracy_measured", false).put("thread_count", 2)
        val results = JSONArray(); report.put("cases", results)
        val model = File(context.cacheDir, "probe-${UUID.randomUUID()}.onnx")
        try {
            val manifestBytes = read("probe.json", 262144)
            val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
            assertEquals(false, manifest.getBoolean("runtime_enabled"))
            assertEquals("2460da90875937c94db97eba74ae3d9e5d4c4c57c42f1f41531c09a26bcc771a", manifest.getString("source_weights_sha256"))
            val modelBytes = read("model.onnx", 64 * 1024 * 1024)
            assertEquals(manifest.getString("model_sha256"), sha(modelBytes))
            model.writeBytes(modelBytes)
            val dictionaryBytes = read("characters.json", 512 * 1024)
            assertEquals(manifest.getString("characters_sha256"), sha(dictionaryBytes))
            val dictionary = JSONArray(String(dictionaryBytes, Charsets.UTF_8))
            assertEquals(18385, dictionary.length())
            val env = OrtEnvironment.getEnvironment()
            env.setTelemetry(false)
            report.put("manifest_sha256", sha(manifestBytes)).put("model_sha256", sha(modelBytes))
                .put("ort_version", env.version).put("process_memory_before_kib", processMemory())
            OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(2); options.setInterOpNumThreads(1)
                options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT)
                val started = SystemClock.elapsedRealtimeNanos()
                env.createSession(model.path, options).use { session ->
                    report.put("session_initialization_ms", (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0)
                    assertEquals(1, session.inputNames.size)
                    val cases = manifest.getJSONArray("cases"); assertEquals(8, cases.length())
                    for (index in 0 until cases.length()) {
                        val case = cases.getJSONObject(index)
                        val inputBytes = read(case.getString("input"), 16 * 1024 * 1024)
                        assertEquals(case.getString("input_sha256"), sha(inputBytes))
                        val shapeJson = case.getJSONArray("input_shape")
                        val shape = LongArray(shapeJson.length()) { shapeJson.getLong(it) }
                        assertTrue(shape.contentEquals(longArrayOf(1, 3, 48, 320)))
                        assertEquals(1 * 3 * 48 * 320 * 4, inputBytes.size)
                        val reference = read(case.getString("reference"), 16 * 1024 * 1024)
                        assertEquals(case.getString("reference_sha256"), sha(reference))
                        val input = ByteBuffer.wrap(inputBytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                        val expected = ByteBuffer.wrap(reference).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                        OnnxTensor.createTensor(env, input, shape).use { tensor ->
                            val inferenceStarted = SystemClock.elapsedRealtimeNanos()
                            session.run(mapOf(session.inputNames.single() to tensor)).use { output ->
                                @Suppress("UNCHECKED_CAST")
                                val values = output[0].value as Array<Array<FloatArray>>
                                val elapsed = (SystemClock.elapsedRealtimeNanos() - inferenceStarted) / 1_000_000.0
                                assertEquals(1, values.size); assertEquals(40, values[0].size)
                                assertEquals(40 * dictionary.length(), expected.remaining())
                                var maxDifference = 0f; var previous = -1
                                val text = StringBuilder(); var score = 0.0; var tokens = 0
                                for (step in values[0]) {
                                    assertEquals(dictionary.length(), step.size)
                                    var best = 0
                                    for (column in step.indices) {
                                        assertTrue(step[column].isFinite())
                                        maxDifference = maxOf(maxDifference, abs(step[column] - expected.get()))
                                        if (step[column] > step[best]) best = column
                                    }
                                    if (best != 0 && best != previous) { text.append(dictionary.getString(best)); score += step[best]; tokens++ }
                                    previous = best
                                }
                                val row = JSONObject().put("fixture", case.getString("fixture"))
                                    .put("transcription", text.toString()).put("max_abs_difference", maxDifference.toDouble())
                                    .put("inference_and_output_copy_ms", elapsed)
                                    .put("mean_selected_ctc_score", if (tokens == 0) JSONObject.NULL else score / tokens)
                                    .put("score_is_safety_confidence", false).put("process_memory_kib", processMemory())
                                results.put(row)
                                assertTrue("Converted CPU output differs from reference", maxDifference <= 0.001f)
                                assertEquals(case.getString("reference_text"), text.toString())
                            }
                        }
                    }
                }
            }
            report.put("test_completed", true)
        } finally {
            model.delete()
            val folder = File(context.getExternalFilesDir(null), "probe").apply { mkdirs() }
            File(folder, "ocr-parity.json").writeText(report.toString(2))
        }
    }
}
