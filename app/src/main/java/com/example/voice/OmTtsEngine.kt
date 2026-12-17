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

    @Volatile
    private var cachedCatalog: List<OmVoiceOption> = OmVoiceCatalog.curatedPresets

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureDefaultLocale()
                cachedCatalog = OmVoiceCatalog.buildCombinedCatalog(tts)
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
            Locale.forLanguageTag("hi-IN"),
            Locale.forLanguageTag("en-IN"),
            Locale.US
        )
        for (locale in preferredLocales) {
            val res = engine.setLanguage(locale)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                break
            }
        }
    }

    suspend fun getAvailableVoices(): List<OmVoiceOption> {
        val ready = withTimeoutOrNull(1800L) { readyDeferred.await() } ?: false
        val engine = tts
        if (ready && engine != null) {
            cachedCatalog = OmVoiceCatalog.buildCombinedCatalog(engine)
        }
        return cachedCatalog
    }

    private fun applyUnifiedSelectedVoice(
        engine: TextToSpeech,
        option: OmVoiceOption
    ): Boolean {
        val resolvedVoice = OmVoiceCatalog.resolveAndroidVoice(engine, option)
        if (resolvedVoice != null) {
            val setRes = runCatching { engine.voice = resolvedVoice }.getOrDefault(TextToSpeech.ERROR)
            if (setRes == TextToSpeech.SUCCESS) {
                val lang = resolvedVoice.locale?.language.orEmpty()
                val country = resolvedVoice.locale?.country.orEmpty()
                return lang.equals("hi", true) || country.equals("IN", true) || option.preferIndian
            }
        }

        // Fallback if OEM engine doesn't expose Voice objects
        val preferredTag = option.preferredLocaleTag.ifBlank { "hi-IN" }
        val res = engine.setLanguage(Locale.forLanguageTag(preferredTag))
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            val hiRes = engine.setLanguage(Locale.forLanguageTag("hi-IN"))
            if (hiRes == TextToSpeech.LANG_MISSING_DATA || hiRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                val enInRes = engine.setLanguage(Locale.forLanguageTag("en-IN"))
                if (enInRes == TextToSpeech.LANG_MISSING_DATA || enInRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                    return false
                }
            }
        }
        return preferredTag.startsWith("hi", true) || preferredTag.endsWith("IN", true) || option.preferIndian
    }

    suspend fun speakAndAwait(
        text: String,
        languageHint: String = "en-IN",
        selectedVoiceId: String = OmVoiceCatalog.DEFAULT_VOICE_ID,
        voicePitch: Float = 1.0f,
        speechRate: Float = 1.0f
    ) {
        if (text.isBlank()) return
        val isReady = withTimeoutOrNull(2500L) { readyDeferred.await() } ?: false
        val engine = tts
        if (!isReady || engine == null) {
            Log.w(TAG, "TTS not ready, skipping spoken output: $text")
            return
        }

        cachedCatalog = OmVoiceCatalog.buildCombinedCatalog(engine)
        val selectedOption = OmVoiceCatalog.findOption(selectedVoiceId, cachedCatalog)
        val supportsHindiPhonetics = applyUnifiedSelectedVoice(engine, selectedOption)

        val spokenText = OmHindiSpeechNormalizer.normalizeForSpeech(
            text = text,
            allowHindiNormalization = supportsHindiPhonetics || languageHint.startsWith("hi", true)
        )
        if (spokenText.isBlank()) return

        val effectivePitch = (selectedOption.defaultPitch * voicePitch).coerceIn(0.65f, 1.50f)
        val effectiveRate = (speechRate * selectedOption.defaultRate).coerceIn(0.70f, 1.55f)
        engine.setPitch(effectivePitch)
        engine.setSpeechRate(effectiveRate)

        val estimatedMs = (spokenText.length * 90L).coerceIn(2400L, 16000L)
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
                val res = engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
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
