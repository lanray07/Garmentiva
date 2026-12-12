package com.garmentiva.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Opt-in capability measurement. No microphone, speaker playback or paid API.
 * Voices marked as needing a download are never selected.
 * A passing probe with an unavailable engine is NOT a passing synthesis/voice feature. */
class VoiceCapabilityTest {
    @Test fun measureInstalledProvidersAndSynthesizeOnlyInstalledOfflineEnglishVoice() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        check(context.packageName == "com.garmentiva.app.qa")
        val folder = File(context.getExternalFilesDir(null), "qa").apply { mkdirs() }
        val report = JSONObject().put("scope", "Installed-provider probe and optional English offline TTS-to-file only")
            .put("microphone_requested", false).put("speaker_playback_tested", false)
            .put("tts_synthesized", false).put("human_voice_review", false)
            .put("provider_network_activity_measured", false).put("raw_audio_published", false)
        var engine: TextToSpeech? = null
        try {
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.RECORD_AUDIO))
            val providers = context.packageManager.queryIntentActivities(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0)
            report.put("recognition_provider_count", providers.size).put("speech_recognition_tested", false)
            val ready = CountDownLatch(1); var initialized = TextToSpeech.ERROR
            instrumentation.runOnMainSync {
                engine = TextToSpeech(context.applicationContext) { initialized = it; ready.countDown() }
            }
            if (!ready.await(15, TimeUnit.SECONDS) || initialized != TextToSpeech.SUCCESS) {
                report.put("outcome", "INITIALIZATION_UNAVAILABLE"); return
            }
            val tts = checkNotNull(engine)
            report.put("default_engine", tts.defaultEngine ?: JSONObject.NULL)
            val candidates = tts.voices.orEmpty().filter { it.locale.language == "en" &&
                !it.isNetworkConnectionRequired && !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
                .sortedBy { it.name }
            report.put("installed_offline_english_voices", candidates.size)
            val voice = candidates.firstOrNull() ?: run {
                report.put("outcome", "NO_INSTALLED_OFFLINE_ENGLISH_VOICE_LISTED"); return
            }
            assertEquals(TextToSpeech.SUCCESS, tts.setVoice(voice))
            report.put("selected_voice_locale", voice.locale.toLanguageTag()).put("selected_voice_requires_network", false)
            val english = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.UK) })
            val text = english.getString(R.string.stain_do_not_mix)
            report.put("source_key", "stain_do_not_mix").put("source_text_sha256",
                MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) })
            val completed = CountDownLatch(1); var failed = false
            val id = "qa-voice-" + UUID.randomUUID()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { if (utteranceId == id) completed.countDown() }
                @Deprecated("Required legacy callback")
                override fun onError(utteranceId: String?) { if (utteranceId == id) { failed = true; completed.countDown() } }
                override fun onError(utteranceId: String?, errorCode: Int) { if (utteranceId == id) { failed = true; completed.countDown() } }
            })
            val output = File(folder, "$id.wav")
            assertEquals(TextToSpeech.SUCCESS, tts.synthesizeToFile(text, Bundle(), output, id))
            assertTrue("Offline synthesis callback did not finish", completed.await(30, TimeUnit.SECONDS))
            assertFalse("Offline synthesis reported an engine error", failed)
            assertTrue(output.length() in 45..8_388_608)
            val bytes = output.readBytes()
            assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
            fun little32(offset: Int) = (0..3).fold(0L) { value, shift -> value or
                ((bytes[offset + shift].toLong() and 255) shl (shift * 8)) }
            var offset = 12; var dataBytes = 0; var bits = 0
            while (offset + 8 <= bytes.size) {
                val length = little32(offset + 4)
                check(length <= bytes.size - offset - 8)
                val tag = String(bytes, offset, 4, Charsets.US_ASCII)
                if (tag == "fmt " && length >= 16) bits = (bytes[offset + 22].toInt() and 255) or
                    ((bytes[offset + 23].toInt() and 255) shl 8)
                if (tag == "data") {
                    dataBytes += length.toInt()
                    val silence = if (bits == 8) 128 else 0
                    assertTrue("Synthesis contained only silence", (offset + 8 until offset + 8 + length.toInt())
                        .any { (bytes[it].toInt() and 255) != silence })
                }
                offset += 8 + length.toInt() + (length.toInt() and 1)
            }
            assertTrue(dataBytes > 1024)
            report.put("tts_synthesized", true).put("outcome", "OFFLINE_ENGLISH_WAVE_COMPLETED")
                .put("audio_file", output.name).put("audio_bytes", bytes.size).put("audio_data_bytes", dataBytes)
                .put("non_silent_audio_data", true)
                .put("audio_sha256", MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
            assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.RECORD_AUDIO))
        } finally {
            instrumentation.runOnMainSync { engine?.stop(); engine?.shutdown() }
            File(folder, "voice-capability.json").writeText(report.toString(2))
        }
    }
}
