package com.example.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.WakeSensitivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log10
import kotlin.math.sqrt

private const val TAG = "OmElevenLabsStt"
private const val STT_SAMPLE_RATE = 16_000
private const val FRAME_SAMPLES = 1600 // 100ms chunks at 16kHz

/**
 * Real-time ElevenLabs Scribe STT client over WebSocket (wss://api.elevenlabs.io/v1/speech-to-text/realtime).
 * Uses VOICE_RECOGNITION audio source + RMS background voice filtering, Hindi/Hinglish recognition,
 * automatic model fallback (scribe_v3_live -> scribe_v2_realtime), and caller fallback callback
 * for Android SpeechRecognizer if offline or unavailable.
 */
class OmElevenLabsSttClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) {
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.IO) }
    private val mainScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

    private var webSocket: WebSocket? = null
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null

    private val isRunning = AtomicBoolean(false)
    private val finalDelivered = AtomicBoolean(false)

    fun isActive(): Boolean = isRunning.get()

    fun startStreaming(
        context: Context,
        apiKey: String,
        modelId: String = "scribe_v3_live",
        languageCode: String = "hi",
        noiseGateEnabled: Boolean = true,
        sensitivity: WakeSensitivity = WakeSensitivity.BALANCED,
        onAudioLevelDb: (Float) -> Unit,
        onPartialTranscript: (String) -> Unit,
        onFinalTranscript: (String) -> Unit,
        onFallbackToAndroid: (reason: String) -> Unit
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onFallbackToAndroid("Microphone permission missing")
            return
        }
        if (apiKey.isBlank()) {
            onFallbackToAndroid("ElevenLabs API key not configured")
            return
        }

        stop()
        connectInternal(
            context = context,
            apiKey = apiKey,
            modelId = modelId.ifBlank { "scribe_v3_live" },
            languageCode = languageCode.ifBlank { "hi" },
            noiseGateEnabled = noiseGateEnabled,
            sensitivity = sensitivity,
            allowModelFallback = modelId.equals("scribe_v3_live", ignoreCase = true),
            onAudioLevelDb = onAudioLevelDb,
            onPartialTranscript = onPartialTranscript,
            onFinalTranscript = onFinalTranscript,
            onFallbackToAndroid = onFallbackToAndroid
        )
    }

    private fun connectInternal(
        context: Context,
        apiKey: String,
        modelId: String,
        languageCode: String,
        noiseGateEnabled: Boolean,
        sensitivity: WakeSensitivity,
        allowModelFallback: Boolean,
        onAudioLevelDb: (Float) -> Unit,
        onPartialTranscript: (String) -> Unit,
        onFinalTranscript: (String) -> Unit,
        onFallbackToAndroid: (reason: String) -> Unit
    ) {
        isRunning.set(true)
        finalDelivered.set(false)

        val wsUrl = buildRealtimeUrl(modelId = modelId, languageCode = languageCode)
        val request = Request.Builder()
            .url(wsUrl)
            .addHeader("xi-api-key", apiKey.trim())
            .build()

        var latestPartial = ""
        var retriedFallbackModel = false

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                if (!isRunning.get()) {
                    ws.close(1000, "Stopped")
                    return
                }
                startAudioCaptureLoop(
                    context = context,
                    ws = ws,
                    noiseGateEnabled = noiseGateEnabled,
                    sensitivity = sensitivity,
                    onAudioLevelDb = onAudioLevelDb,
                    onCommitTriggered = {
                        scope.launch {
                            delay(900L)
                            if (isRunning.get() && !finalDelivered.get()) {
                                val fallbackText = latestPartial.trim()
                                finalDelivered.set(true)
                                stop()
                                mainScope.launch {
                                    if (fallbackText.isNotEmpty()) {
                                        onFinalTranscript(fallbackText)
                                    } else {
                                        onFallbackToAndroid("No committed speech from Scribe")
                                    }
                                }
                            }
                        }
                    },
                    onMicError = { err ->
                        stop()
                        mainScope.launch { onFallbackToAndroid(err) }
                    }
                )
            }

            override fun onMessage(ws: WebSocket, text: String) {
                val parsed = parseScribeMessage(text) ?: return
                when (parsed.type) {
                    "partial_transcript" -> {
                        if (parsed.text.isNotBlank()) {
                            latestPartial = parsed.text
                            mainScope.launch { onPartialTranscript(parsed.text) }
                        }
                    }

                    "committed_transcript", "committed_transcript_with_timestamps" -> {
                        val finalText = parsed.text.ifBlank { latestPartial }.trim()
                        if (finalDelivered.compareAndSet(false, true)) {
                            stop()
                            mainScope.launch {
                                if (finalText.isNotEmpty()) {
                                    onFinalTranscript(finalText)
                                } else {
                                    onFallbackToAndroid("Empty transcript from Scribe")
                                }
                            }
                        }
                    }

                    "error", "auth_error", "input_error" -> {
                        Log.w(TAG, "Scribe WS error ($modelId): ${parsed.errorMessage}")
                        if (allowModelFallback && !retriedFallbackModel) {
                            retriedFallbackModel = true
                            stop()
                            connectInternal(
                                context = context,
                                apiKey = apiKey,
                                modelId = "scribe_v2_realtime",
                                languageCode = languageCode,
                                noiseGateEnabled = noiseGateEnabled,
                                sensitivity = sensitivity,
                                allowModelFallback = false,
                                onAudioLevelDb = onAudioLevelDb,
                                onPartialTranscript = onPartialTranscript,
                                onFinalTranscript = onFinalTranscript,
                                onFallbackToAndroid = onFallbackToAndroid
                            )
                        } else if (finalDelivered.compareAndSet(false, true)) {
                            stop()
                            mainScope.launch {
                                onFallbackToAndroid(parsed.errorMessage.ifBlank { "ElevenLabs Scribe error" })
                            }
                        }
                    }
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (!isRunning.get()) return
                Log.w(TAG, "Scribe WS failed (${response?.code}): ${t.message}")
                if (allowModelFallback && !retriedFallbackModel) {
                    retriedFallbackModel = true
                    stop()
                    connectInternal(
                        context = context,
                        apiKey = apiKey,
                        modelId = "scribe_v2_realtime",
                        languageCode = languageCode,
                        noiseGateEnabled = noiseGateEnabled,
                        sensitivity = sensitivity,
                        allowModelFallback = false,
                        onAudioLevelDb = onAudioLevelDb,
                        onPartialTranscript = onPartialTranscript,
                        onFinalTranscript = onFinalTranscript,
                        onFallbackToAndroid = onFallbackToAndroid
                    )
                } else if (finalDelivered.compareAndSet(false, true)) {
                    stop()
                    mainScope.launch {
                        onFallbackToAndroid(t.message ?: "WebSocket connection failed")
                    }
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (isRunning.get() && finalDelivered.compareAndSet(false, true)) {
                    val partial = latestPartial.trim()
                    isRunning.set(false)
                    mainScope.launch {
                        if (partial.isNotEmpty()) {
                            onFinalTranscript(partial)
                        } else {
                            onFallbackToAndroid("Scribe session closed")
                        }
                    }
                }
            }
        })
    }

    private fun startAudioCaptureLoop(
        context: Context,
        ws: WebSocket,
        noiseGateEnabled: Boolean,
        sensitivity: WakeSensitivity,
        onAudioLevelDb: (Float) -> Unit,
        onCommitTriggered: () -> Unit,
        onMicError: (String) -> Unit
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onMicError("Microphone permission denied")
            return
        }

        val minBuf = AudioRecord.getMinBufferSize(
            STT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAME_SAMPLES * 4)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                STT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder?.release() }
            onMicError("AudioRecord initialization failed")
            return
        }

        audioRecord = recorder
        captureJob = scope.launch {
            val shortBuf = ShortArray(FRAME_SAMPLES)
            var speechStarted = false
            var lastVoiceMillis = System.currentTimeMillis()
            var hangoverUntilMillis = 0L
            val startedAtMillis = System.currentTimeMillis()

            try {
                recorder.startRecording()
                while (isActive && isRunning.get()) {
                    val readCount = recorder.read(shortBuf, 0, shortBuf.size)
                    if (readCount <= 0) continue

                    val now = System.currentTimeMillis()
                    val rmsDbfs = computeRmsDbfs(shortBuf, readCount)
                    val passesGate = passesBackgroundFilter(rmsDbfs, noiseGateEnabled, sensitivity)

                    val mappedRmsForHud = ((rmsDbfs + 55f) / 4.5f).coerceIn(-2f, 10f)
                    mainScope.launch { onAudioLevelDb(if (passesGate) mappedRmsForHud else -2f) }

                    if (passesGate) {
                        speechStarted = true
                        lastVoiceMillis = now
                        hangoverUntilMillis = now + 900L
                    }

                    val inActiveWindow = !noiseGateEnabled || passesGate || now <= hangoverUntilMillis
                    val pcmBytes = if (inActiveWindow) {
                        shortsToLittleEndianBytes(shortBuf, readCount)
                    } else {
                        // Send quiet silence padding during noise-gated idle gaps to keep WS alive cleanly
                        ByteArray(readCount * 2)
                    }

                    val chunkMsg = buildAudioChunkJson(pcmBytes, commit = false)
                    ws.send(chunkMsg)

                    // Auto-commit after speech pauses for 1.5s, or timeout after 10s if no speech
                    if (speechStarted && now - lastVoiceMillis >= 1500L) {
                        ws.send(buildAudioChunkJson(ByteArray(0), commit = true))
                        onCommitTriggered()
                        break
                    } else if (!speechStarted && now - startedAtMillis >= 9500L) {
                        ws.send(buildAudioChunkJson(ByteArray(0), commit = true))
                        onCommitTriggered()
                        break
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Audio capture error: ${e.message}")
                onMicError(e.message ?: "Audio capture error")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (audioRecord === recorder) audioRecord = null
            }
        }
    }

    fun commitAndFinish() {
        val ws = webSocket
        if (ws != null && isRunning.get()) {
            runCatching { ws.send(buildAudioChunkJson(ByteArray(0), commit = true)) }
        }
    }

    fun stop() {
        isRunning.set(false)
        captureJob?.cancel()
        captureJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        runCatching { webSocket?.close(1000, "Stopped") }
        webSocket = null
    }

    data class ScribeEvent(
        val type: String,
        val text: String = "",
        val languageCode: String = "",
        val errorMessage: String = ""
    )

    companion object {
        fun buildRealtimeUrl(modelId: String = "scribe_v3_live", languageCode: String = "hi"): String {
            val cleanModel = modelId.trim().ifBlank { "scribe_v3_live" }
            val cleanLang = languageCode.trim().ifBlank { "hi" }
            return "wss://api.elevenlabs.io/v1/speech-to-text/realtime" +
                "?model_id=$cleanModel&audio_format=pcm_16000&language_code=$cleanLang"
        }

        fun buildAudioChunkJson(pcmBytes: ByteArray, commit: Boolean): String {
            val b64 = if (pcmBytes.isEmpty()) "" else Base64.encodeToString(pcmBytes, Base64.NO_WRAP)
            return JSONObject().apply {
                put("message_type", "input_audio_chunk")
                put("audio_base_64", b64)
                put("commit", commit)
                put("sample_rate", STT_SAMPLE_RATE)
            }.toString()
        }

        fun parseScribeMessage(rawJson: String): ScribeEvent? {
            return runCatching {
                val obj = JSONObject(rawJson)
                ScribeEvent(
                    type = obj.optString("message_type").ifBlank { obj.optString("type") },
                    text = obj.optString("text"),
                    languageCode = obj.optString("language_code"),
                    errorMessage = obj.optString("error").ifBlank { obj.optString("message") }
                )
            }.getOrNull()
        }

        fun computeRmsDbfs(samples: ShortArray, count: Int): Float {
            if (count <= 0) return -90f
            var sumSq = 0.0
            for (i in 0 until count) {
                val norm = samples[i] / 32768.0
                sumSq += norm * norm
            }
            val rms = sqrt(sumSq / count)
            return if (rms <= 1e-6) -90f else (20.0 * log10(rms)).toFloat()
        }

        fun passesBackgroundFilter(
            rmsDbfs: Float,
            noiseGateEnabled: Boolean,
            sensitivity: WakeSensitivity
        ): Boolean {
            if (!noiseGateEnabled) return true
            val thresholdDb = when (sensitivity) {
                WakeSensitivity.HIGH -> -46f
                WakeSensitivity.BALANCED -> -38f
                WakeSensitivity.STRICT -> -31f
            }
            return rmsDbfs >= thresholdDb
        }

        private fun shortsToLittleEndianBytes(samples: ShortArray, count: Int): ByteArray {
            val bytes = ByteArray(count * 2)
            for (i in 0 until count) {
                val s = samples[i].toInt()
                bytes[i * 2] = (s and 0xFF).toByte()
                bytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
            }
            return bytes
        }
    }
}
