package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "OmElevenLabsTts"
private const val SAMPLE_RATE_HZ = 16_000
private const val DEFAULT_TTS_MODEL = "eleven_flash_v2_5"

data class ElevenLabsTtsConfig(
    val voiceId: String = "jjObdSBxCdXSCA8AtQ8j",
    val languageCode: String = "hi",
    val streamingEnabled: Boolean = true,
    val speed: Float = 0.95f,
    val stability: Float = 0.65f,
    val similarityBoost: Float = 0.80f,
    val modelId: String = DEFAULT_TTS_MODEL
)

class OmElevenLabsTtsClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    @Volatile
    private var activeCall: Call? = null

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    private val isInterrupted = AtomicBoolean(false)

    fun stopPlayback() {
        isInterrupted.set(true)
        runCatching { activeCall?.cancel() }
        activeCall = null
        val track = activeAudioTrack
        activeAudioTrack = null
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
            }
            runCatching { track.release() }
        }
    }

    fun wasInterrupted(): Boolean = isInterrupted.get()

    suspend fun streamAndPlayPcm(
        apiKey: String,
        text: String,
        config: ElevenLabsTtsConfig
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || text.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Missing ElevenLabs key or text"))
        }

        isInterrupted.set(false)
        val cleanVoiceId = config.voiceId.trim().ifBlank { "jjObdSBxCdXSCA8AtQ8j" }
        val streamSegment = if (config.streamingEnabled) "/stream" else ""
        val url = "https://api.elevenlabs.io/v1/text-to-speech/$cleanVoiceId$streamSegment?output_format=pcm_16000"

        val bodyJson = buildTtsRequestJson(text = text, config = config)
        val request = Request.Builder()
            .url(url)
            .addHeader("xi-api-key", apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        var track: AudioTrack? = null
        try {
            val call = httpClient.newCall(request)
            activeCall = call
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string()?.take(220).orEmpty()
                    Log.w(TAG, "ElevenLabs TTS HTTP ${response.code}: $err")
                    return@withContext Result.failure(
                        IllegalStateException("ElevenLabs TTS HTTP ${response.code}: $err")
                    )
                }

                val stream = response.body?.byteStream()
                    ?: return@withContext Result.failure(IllegalStateException("Empty ElevenLabs audio stream"))

                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val createdTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track = createdTrack
                activeAudioTrack = createdTrack
                createdTrack.play()

                val buffer = ByteArray(4096)
                var leftoverValid = false
                var leftoverByte: Byte = 0
                var totalBytes = 0L

                while (isActive && !isInterrupted.get()) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    if (read <= 0) continue

                    // Maintain 16-bit PCM frame alignment across chunk boundaries
                    val writeBytes: ByteArray
                    val writeCount: Int
                    if (leftoverValid) {
                        val combined = ByteArray(read + 1)
                        combined[0] = leftoverByte
                        System.arraycopy(buffer, 0, combined, 1, read)
                        if (combined.size % 2 != 0) {
                            leftoverByte = combined[combined.size - 1]
                            leftoverValid = true
                            writeBytes = combined
                            writeCount = combined.size - 1
                        } else {
                            leftoverValid = false
                            writeBytes = combined
                            writeCount = combined.size
                        }
                    } else {
                        if (read % 2 != 0) {
                            leftoverByte = buffer[read - 1]
                            leftoverValid = true
                            writeBytes = buffer
                            writeCount = read - 1
                        } else {
                            writeBytes = buffer
                            writeCount = read
                        }
                    }

                    if (writeCount > 0 && !isInterrupted.get()) {
                        var offset = 0
                        while (offset < writeCount && isActive && !isInterrupted.get()) {
                            val written = createdTrack.write(
                                writeBytes,
                                offset,
                                writeCount - offset,
                                AudioTrack.WRITE_BLOCKING
                            )
                            if (written <= 0) break
                            offset += written
                            totalBytes += written
                        }
                    }
                }

                if (totalBytes == 0L && !isInterrupted.get()) {
                    return@withContext Result.failure(IllegalStateException("ElevenLabs returned 0 audio bytes"))
                }
                Result.success(Unit)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            if (isInterrupted.get()) {
                Result.success(Unit)
            } else {
                Log.w(TAG, "ElevenLabs streaming failed: ${e.message}")
                Result.failure(e)
            }
        } finally {
            activeCall = null
            val cleanupTrack = track
            if (cleanupTrack != null) {
                if (activeAudioTrack === cleanupTrack) {
                    activeAudioTrack = null
                }
                runCatching {
                    if (cleanupTrack.playState == AudioTrack.PLAYSTATE_PLAYING && !isInterrupted.get()) {
                        cleanupTrack.stop()
                    }
                }
                runCatching { cleanupTrack.release() }
            }
        }
    }

    suspend fun verifyApiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("API key is empty"))
        val request = Request.Builder()
            .url("https://api.elevenlabs.io/v1/user")
            .addHeader("xi-api-key", clean)
            .get()
            .build()
        try {
            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}: Verification failed"))
                }
                val json = runCatching { JSONObject(raw) }.getOrNull()
                val sub = json?.optJSONObject("subscription")
                val tier = sub?.optString("tier").orEmpty().ifBlank { "active" }
                val used = sub?.optInt("character_count", -1) ?: -1
                val limit = sub?.optInt("character_limit", -1) ?: -1
                val quotaInfo = if (used >= 0 && limit > 0) " ($used/$limit chars used)" else ""
                Result.success("ElevenLabs Verified • Tier: $tier$quotaInfo")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun buildTtsRequestJson(text: String, config: ElevenLabsTtsConfig): String {
            val voiceSettings = JSONObject().apply {
                put("stability", config.stability.coerceIn(0.0f, 1.0f).toDouble())
                put("similarity_boost", config.similarityBoost.coerceIn(0.0f, 1.0f).toDouble())
                put("speed", config.speed.coerceIn(0.70f, 1.20f).toDouble())
                put("use_speaker_boost", true)
            }
            return JSONObject().apply {
                put("text", text)
                put("model_id", config.modelId.ifBlank { DEFAULT_TTS_MODEL })
                if (config.languageCode.isNotBlank()) {
                    put("language_code", config.languageCode.trim().lowercase())
                }
                put("voice_settings", voiceSettings)
            }.toString()
        }
    }
}
