package com.example.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

private const val TAG = "OmTtsEngine"

class OmTtsEngine(context: Context) {

    private var tts: TextToSpeech? = null
    private val readyDeferred = CompletableDeferred<Boolean>()
    private val pendingUtterances = ConcurrentHashMap<String, () -> Unit>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureDefaultLocale()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        utteranceId?.let { pendingUtterances.remove(it)?.invoke() }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        utteranceId?.let { pendingUtterances.remove(it)?.invoke() }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        utteranceId?.let { pendingUtterances.remove(it)?.invoke() }
                    }
                })
                readyDeferred.complete(true)
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                readyDeferred.complete(false)
            }
        }
    }

    private fun configureDefaultLocale() {
        val engine = tts ?: return
        val preferredLocales = listOf(
            Locale.forLanguageTag("en-IN"),
            Locale.forLanguageTag("hi-IN"),
            Locale.US
        )
        for (locale in preferredLocales) {
            val res = engine.setLanguage(locale)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                break
            }
        }
    }

    private fun selectLocaleForText(text: String, languageHint: String) {
        val engine = tts ?: return
        val detectedScriptTag = when {
            text.any { it in '\u0900'..'\u097F' } -> if (languageHint.startsWith("mr", true)) "mr-IN" else "hi-IN"
            text.any { it in '\u0980'..'\u09FF' } -> "bn-IN"
            text.any { it in '\u0B80'..'\u0BFF' } -> "ta-IN"
            text.any { it in '\u0C00'..'\u0C7F' } -> "te-IN"
            text.any { it in '\u0A80'..'\u0AFF' } -> "gu-IN"
            text.any { it in '\u0A00'..'\u0A7F' } -> "pa-IN"
            text.any { it in '\u0C80'..'\u0CFF' } -> "kn-IN"
            text.any { it in '\u0D00'..'\u0D7F' } -> "ml-IN"
            text.any { it in '\u0600'..'\u06FF' } -> "ur-IN"
            else -> null
        }

        val tag = detectedScriptTag ?: languageHint.ifBlank { "en-IN" }
        val targetLocale = Locale.forLanguageTag(tag)
        val result = engine.setLanguage(targetLocale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            val fallbackIn = engine.setLanguage(Locale.forLanguageTag("en-IN"))
            if (fallbackIn == TextToSpeech.LANG_MISSING_DATA || fallbackIn == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
        }
    }

    suspend fun speakAndAwait(
        text: String,
        languageHint: String = "en-IN",
        speechRate: Float = 1.05f
    ) {
        if (text.isBlank()) return
        val isReady = withTimeoutOrNull(2500L) { readyDeferred.await() } ?: false
        val engine = tts
        if (!isReady || engine == null) {
            Log.w(TAG, "TTS not ready, skipping spoken output: $text")
            return
        }

        selectLocaleForText(text, languageHint)
        engine.setSpeechRate(speechRate.coerceIn(0.75f, 1.5f))
        engine.setPitch(0.98f)

        val estimatedMs = (text.length * 85L).coerceIn(2200L, 14000L)
        withTimeoutOrNull(estimatedMs) {
            suspendCancellableCoroutine<Unit> { cont ->
                val utteranceId = UUID.randomUUID().toString()
                pendingUtterances[utteranceId] = {
                    if (cont.isActive) cont.resume(Unit)
                }
                cont.invokeOnCancellation {
                    pendingUtterances.remove(utteranceId)
                    engine.stop()
                }
                val res = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                if (res != TextToSpeech.SUCCESS) {
                    pendingUtterances.remove(utteranceId)
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
    }

    fun stop() {
        pendingUtterances.clear()
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }
}
