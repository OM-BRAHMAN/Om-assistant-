package com.example.voice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import kotlin.math.sqrt

private const val TAG = "OmShakeDetector"

enum class ShakeSensitivity(
    val label: String,
    val description: String,
    val gThreshold: Float
) {
    LOW("Low (Firm Shake)", "Requires two strong shakes; avoids pocket/car triggers", 2.85f),
    MEDIUM("Medium (Balanced)", "Detects intentional wrist shake with pocket protection", 2.25f),
    HIGH("High (Responsive)", "Opens quickly on light double-shake", 1.75f)
}

/**
 * Battery-conscious accelerometer shake detector using SENSOR_DELAY_UI (~60ms).
 * Automatically pauses when the screen turns off to minimize background power draw,
 * and requires two acceleration spikes within 700ms plus a cooldown window to avoid false triggers.
 */
class OmShakeDetector(
    private val context: Context,
    private val onShakeDetected: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private var isStarted = false
    private var isSensorRegistered = false
    private var isScreenReceiverRegistered = false
    private var sensitivity: ShakeSensitivity = ShakeSensitivity.MEDIUM
    private var pauseWhenScreenOff: Boolean = true

    private var lastSpikeMillis = 0L
    private var spikeCount = 0
    private var lastTriggeredMillis = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (!isStarted || !pauseWhenScreenOff) return
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> unregisterSensorOnly()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> registerSensorIfScreenActive()
            }
        }
    }

    fun isHardwareAvailable(): Boolean = accelerometer != null

    fun configure(
        enabled: Boolean,
        sensitivity: ShakeSensitivity,
        pauseOnScreenOff: Boolean = true
    ) {
        this.sensitivity = sensitivity
        this.pauseWhenScreenOff = pauseOnScreenOff
        if (enabled) {
            start()
        } else {
            stop()
        }
    }

    fun start() {
        if (accelerometer == null) {
            Log.w(TAG, "No accelerometer hardware available for shake activation.")
            return
        }
        if (!isStarted) {
            isStarted = true
            registerScreenReceiver()
        }
        registerSensorIfScreenActive()
    }

    fun stop() {
        isStarted = false
        unregisterSensorOnly()
        unregisterScreenReceiver()
        spikeCount = 0
    }

    private fun registerSensorIfScreenActive() {
        val interactive = powerManager?.isInteractive ?: true
        if (pauseWhenScreenOff && !interactive) {
            unregisterSensorOnly()
            return
        }
        if (!isSensorRegistered && accelerometer != null) {
            val ok = sensorManager?.registerListener(
                this,
                accelerometer,
                SensorManager.SENSOR_DELAY_UI
            ) ?: false
            isSensorRegistered = ok
        }
    }

    private fun unregisterSensorOnly() {
        if (isSensorRegistered) {
            runCatching { sensorManager?.unregisterListener(this) }
            isSensorRegistered = false
        }
    }

    private fun registerScreenReceiver() {
        if (isScreenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(screenReceiver, filter)
            }
            isScreenReceiverRegistered = true
        }
    }

    private fun unregisterScreenReceiver() {
        if (!isScreenReceiverRegistered) return
        runCatching { context.unregisterReceiver(screenReceiver) }
        isScreenReceiverRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        processSample(values[0], values[1], values[2], System.currentTimeMillis())
    }

    internal fun processSample(x: Float, y: Float, z: Float, nowMillis: Long): Boolean {
        val gX = x / SensorManager.GRAVITY_EARTH
        val gY = y / SensorManager.GRAVITY_EARTH
        val gZ = z / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)

        if (gForce < sensitivity.gThreshold) return false

        if (lastTriggeredMillis > 0L && nowMillis - lastTriggeredMillis < COOLDOWN_MS) {
            return false
        }

        if (nowMillis - lastSpikeMillis > SHAKE_WINDOW_MS) {
            spikeCount = 0
        }

        // Require small gap between distinct peaks so one bump doesn't count twice
        if (nowMillis - lastSpikeMillis < MIN_SPIKE_GAP_MS && spikeCount > 0) {
            return false
        }

        lastSpikeMillis = nowMillis
        spikeCount++

        if (spikeCount >= REQUIRED_SPIKES) {
            spikeCount = 0
            lastTriggeredMillis = nowMillis
            onShakeDetected()
            return true
        }
        return false
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    companion object {
        private const val SHAKE_WINDOW_MS = 750L
        private const val MIN_SPIKE_GAP_MS = 110L
        private const val COOLDOWN_MS = 2200L
        private const val REQUIRED_SPIKES = 2
    }
}
