package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

private const val TAG = "OmAudioFeedback"
private const val SAMPLE_RATE = 22050

object OmAudioFeedback {

    suspend fun playWakeChime() = withContext(Dispatchers.Default) {
        playDualTone(freq1 = 740.0, freq2 = 1108.73, durationMs1 = 75, durationMs2 = 110)
    }

    suspend fun playSuccessChime() = withContext(Dispatchers.Default) {
        playDualTone(freq1 = 880.0, freq2 = 1318.5, durationMs1 = 70, durationMs2 = 120)
    }

    suspend fun playErrorChime() = withContext(Dispatchers.Default) {
        playDualTone(freq1 = 440.0, freq2 = 311.13, durationMs1 = 90, durationMs2 = 140)
    }

    private fun playDualTone(
        freq1: Double,
        freq2: Double,
        durationMs1: Int,
        durationMs2: Int
    ) {
        try {
            val samples1 = (SAMPLE_RATE * durationMs1) / 1000
            val samples2 = (SAMPLE_RATE * durationMs2) / 1000
            val totalSamples = samples1 + samples2
            val buffer = ShortArray(totalSamples)

            for (i in 0 until samples1) {
                val env = fadeEnvelope(i, samples1)
                val angle = 2.0 * PI * i * freq1 / SAMPLE_RATE
                buffer[i] = (sin(angle) * env * 9000.0).toInt().toShort()
            }
            for (i in 0 until samples2) {
                val env = fadeEnvelope(i, samples2)
                val angle = 2.0 * PI * i * freq2 / SAMPLE_RATE
                buffer[samples1 + i] = (sin(angle) * env * 9000.0).toInt().toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(buffer, 0, buffer.size)
            track.play()
            Thread.sleep((durationMs1 + durationMs2 + 30).toLong())
            track.stop()
            track.release()
        } catch (e: Exception) {
            Log.w(TAG, "Audio chime playback skipped: ${e.message}")
        }
    }

    private fun fadeEnvelope(index: Int, length: Int): Double {
        val fadeSamples = (length * 0.2).toInt().coerceAtLeast(1)
        return when {
            index < fadeSamples -> index.toDouble() / fadeSamples
            index > length - fadeSamples -> (length - index).toDouble() / fadeSamples
            else -> 1.0
        }.coerceIn(0.0, 1.0)
    }
}
