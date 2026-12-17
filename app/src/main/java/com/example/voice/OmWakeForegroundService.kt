package com.example.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.AssistantPhase
import com.example.data.OmLanguageMode
import com.example.data.OmPreferencesRepository
import com.example.data.WakeSensitivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "OmWakeForegroundService"
private const val CHANNEL_ID = "om_wake_channel"
private const val NOTIFICATION_ID = 1001

class OmWakeForegroundService : Service() {

    private enum class ListenMode {
        WAKE_PHRASE,
        COMMAND_CAPTURE,
        PAUSED
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var listenMode: ListenMode = ListenMode.PAUSED
    private var currentSensitivity: WakeSensitivity = WakeSensitivity.BALANCED
    private var currentLanguageMode: OmLanguageMode = OmLanguageMode.AUTO
    private var currentNoiseGateEnabled: Boolean = true
    private var sessionPeakRmsDb: Float = -2f
    private var consecutiveIdleCycles: Int = 0
    private var recognizerIsForCommand: Boolean? = null
    private lateinit var overlayHost: OmFloatingOverlayHost
    private lateinit var shakeDetector: OmShakeDetector

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForegroundCompat(getString(R.string.wake_notification_listening))
        OmCommandCoordinator.updateServiceFlags(wakeRunning = true)
        shakeDetector = OmShakeDetector(applicationContext) {
            OmCommandCoordinator.showOverlay()
            if (hasRecordAudioPermission()) {
                triggerManualActivation()
            }
        }
        overlayHost = OmFloatingOverlayHost(
            context = applicationContext,
            onActivateMic = { triggerManualActivation() },
            onEmergencyStop = {
                OmCommandCoordinator.emergencyStop()
                listenMode = ListenMode.WAKE_PHRASE
                consecutiveIdleCycles = 0
                scheduleListenRestart(800L)
            },
            onSubmitTypedCommand = { cmd ->
                handleCommandCaptured(cmd)
            }
        )
        serviceScope.launch {
            val prefsRepo = OmPreferencesRepository(applicationContext)
            combine(
                OmCommandCoordinator.sessionState,
                prefsRepo.settingsFlow
            ) { state, settings ->
                currentSensitivity = settings.wakeSensitivity
                currentLanguageMode = settings.languageMode
                currentNoiseGateEnabled = settings.noiseGateEnabled
                shakeDetector.configure(
                    enabled = settings.shakeEnabled,
                    sensitivity = settings.shakeSensitivity,
                    pauseOnScreenOff = true
                )
                state.isOverlayVisible && settings.floatingOverlayEnabled
            }.collect { shouldShowOverlay ->
                if (shouldShowOverlay && overlayHost.canDrawOverlays()) {
                    overlayHost.show()
                } else {
                    overlayHost.dismiss()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopWakeEngineAndSelf()
                return START_NOT_STICKY
            }

            ACTION_EMERGENCY_STOP -> {
                OmCommandCoordinator.emergencyStop()
                listenMode = ListenMode.WAKE_PHRASE
                updateNotification("OM STOP executed • Listening for Hey Om")
                scheduleListenRestart(400L)
                return START_STICKY
            }

            ACTION_ACTIVATE_NOW -> {
                triggerManualActivation()
                return START_STICKY
            }

            else -> {
                if (hasRecordAudioPermission()) {
                    serviceScope.launch {
                        val settings = OmPreferencesRepository(applicationContext).settingsFlow.first()
                        currentSensitivity = settings.wakeSensitivity
                        currentNoiseGateEnabled = settings.noiseGateEnabled
                    }
                    if (listenMode == ListenMode.PAUSED) {
                        listenMode = ListenMode.WAKE_PHRASE
                        consecutiveIdleCycles = 0
                        OmCommandCoordinator.setPhase(
                            AssistantPhase.WAKE_LISTENING,
                            "Listening in background for \"Hey Om\"..."
                        )
                        scheduleListenRestart(delayMs = 450L)
                    }
                } else {
                    Log.w(TAG, "RECORD_AUDIO missing; pausing wake listener")
                    updateNotification("Microphone permission required to listen for Hey Om")
                }
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        if (::shakeDetector.isInitialized) {
            shakeDetector.stop()
        }
        if (::overlayHost.isInitialized) {
            overlayHost.release()
        }
        OmCommandCoordinator.updateServiceFlags(wakeRunning = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopWakeEngineAndSelf() {
        listenMode = ListenMode.PAUSED
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        serviceScope.launch {
            OmPreferencesRepository(applicationContext).setWakeServiceEnabled(false)
        }
        OmCommandCoordinator.updateServiceFlags(wakeRunning = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun triggerManualActivation() {
        if (!hasRecordAudioPermission()) return
        listenMode = ListenMode.PAUSED
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()

        serviceScope.launch {
            updateNotification("Om: Batayo...")
            OmCommandCoordinator.announceBatayoAndWait(applicationContext)
            listenMode = ListenMode.COMMAND_CAPTURE
            startListeningOnce(isCommandCapture = true)
        }
    }

    private fun scheduleListenRestart(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (listenMode == ListenMode.WAKE_PHRASE) {
                startListeningOnce(isCommandCapture = false)
            } else if (listenMode == ListenMode.COMMAND_CAPTURE) {
                startListeningOnce(isCommandCapture = true)
            }
        }, delayMs)
    }

    private fun nextWakeCooldownMs(): Long {
        if (!currentNoiseGateEnabled) return 450L
        consecutiveIdleCycles = (consecutiveIdleCycles + 1).coerceAtMost(4)
        return when (consecutiveIdleCycles) {
            1 -> 1500L
            2 -> 2400L
            else -> 3600L
        }
    }

    private fun startListeningOnce(isCommandCapture: Boolean) {
        if (!hasRecordAudioPermission()) {
            listenMode = ListenMode.PAUSED
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.w(TAG, "SpeechRecognizer unavailable on this device.")
            updateNotification("Speech recognition unavailable on device")
            return
        }

        if (speechRecognizer != null && recognizerIsForCommand != isCommandCapture) {
            destroyRecognizer()
        }

        sessionPeakRmsDb = -2f
        val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
            speechRecognizer = it
            recognizerIsForCommand = isCommandCapture
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                if (rmsdB > sessionPeakRmsDb) {
                    sessionPeakRmsDb = rmsdB
                }
                if (isCommandCapture) {
                    OmCommandCoordinator.updateAudioLevel(rmsdB)
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                OmCommandCoordinator.updateAudioLevel(-2f)
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        listenMode = ListenMode.PAUSED
                        destroyRecognizer()
                        updateNotification("Microphone permission needed")
                    }

                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_AUDIO -> {
                        destroyRecognizer()
                        scheduleListenRestart(if (currentNoiseGateEnabled) 2200L else 1100L)
                    }

                    else -> {
                        if (isCommandCapture) {
                            listenMode = ListenMode.WAKE_PHRASE
                            consecutiveIdleCycles = 0
                            OmCommandCoordinator.setPhase(
                                AssistantPhase.WAKE_LISTENING,
                                "Say \"Hey Om\" anytime."
                            )
                            updateNotification(getString(R.string.wake_notification_listening))
                            scheduleListenRestart(1000L)
                        } else {
                            scheduleListenRestart(nextWakeCooldownMs())
                        }
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val top = matches?.firstOrNull().orEmpty()
                if (top.isBlank()) return

                if (WakePhraseMatcher.isEmergencyStop(top)) {
                    OmCommandCoordinator.emergencyStop()
                    listenMode = ListenMode.WAKE_PHRASE
                    consecutiveIdleCycles = 0
                    scheduleListenRestart(900L)
                    return
                }

                if (isCommandCapture) {
                    OmCommandCoordinator.updateLiveTranscript(top)
                }
            }

            override fun onResults(results: Bundle?) {
                OmCommandCoordinator.updateAudioLevel(-2f)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val top = matches.firstOrNull().orEmpty()

                if (WakePhraseMatcher.isEmergencyStop(top)) {
                    OmCommandCoordinator.emergencyStop()
                    listenMode = ListenMode.WAKE_PHRASE
                    consecutiveIdleCycles = 0
                    scheduleListenRestart(900L)
                    return
                }

                if (isCommandCapture) {
                    if (top.isNotBlank()) {
                        handleCommandCaptured(top)
                    } else {
                        listenMode = ListenMode.WAKE_PHRASE
                        consecutiveIdleCycles = 0
                        OmCommandCoordinator.setPhase(AssistantPhase.WAKE_LISTENING)
                        updateNotification(getString(R.string.wake_notification_listening))
                        scheduleListenRestart(1000L)
                    }
                } else {
                    val passesGate = WakePhraseMatcher.passesNoiseGate(
                        peakRmsDb = sessionPeakRmsDb,
                        sensitivity = currentSensitivity,
                        noiseGateEnabled = currentNoiseGateEnabled
                    )
                    val matchedCandidate = if (passesGate) {
                        matches.firstOrNull { WakePhraseMatcher.matchesWakePhrase(it, currentSensitivity) }
                    } else {
                        null
                    }
                    if (matchedCandidate != null) {
                        consecutiveIdleCycles = 0
                        val trailing = WakePhraseMatcher.extractCommandAfterWake(matchedCandidate, currentSensitivity)
                        if (trailing.length >= 4) {
                            handleWakeWithInlineCommand(trailing)
                        } else {
                            handleWakeTriggered(matchedCandidate)
                        }
                    } else {
                        scheduleListenRestart(nextWakeCooldownMs())
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            val speechLocale = if (isCommandCapture) currentLanguageMode.bcp47Tag else "en-IN"
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocale)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (currentLanguageMode == OmLanguageMode.AUTO) "hi-IN" else speechLocale)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, isCommandCapture)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            if (isCommandCapture) {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1600L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
            } else {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
            }
        }

        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "startListening failed", e)
            destroyRecognizer()
            scheduleListenRestart(2400L)
        }
    }

    private fun handleWakeTriggered(matchedText: String) {
        if (listenMode != ListenMode.WAKE_PHRASE) return
        Log.i(TAG, "Wake phrase detected: $matchedText")
        listenMode = ListenMode.PAUSED
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()

        serviceScope.launch {
            currentSensitivity = OmPreferencesRepository(applicationContext).settingsFlow.first().wakeSensitivity
            updateNotification("Om: Batayo...")
            OmCommandCoordinator.announceBatayoAndWait(applicationContext)
            listenMode = ListenMode.COMMAND_CAPTURE
            startListeningOnce(isCommandCapture = true)
        }
    }

    private fun handleWakeWithInlineCommand(inlineCommand: String) {
        if (listenMode != ListenMode.WAKE_PHRASE) return
        listenMode = ListenMode.PAUSED
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()

        serviceScope.launch {
            updateNotification("Om: Batayo — Executing \"$inlineCommand\"")
            OmCommandCoordinator.announceBatayoAndWait(applicationContext)
            OmCommandCoordinator.submitCommandAsync(applicationContext, inlineCommand) { continueConv ->
                if (continueConv) {
                    listenMode = ListenMode.COMMAND_CAPTURE
                    updateNotification("Conversation mode • Listening for follow-up")
                    scheduleListenRestart(350L)
                } else {
                    listenMode = ListenMode.WAKE_PHRASE
                    updateNotification(getString(R.string.wake_notification_listening))
                    scheduleListenRestart(350L)
                }
            }
        }
    }

    private fun handleCommandCaptured(commandText: String) {
        listenMode = ListenMode.PAUSED
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        updateNotification("Om executing: $commandText")

        OmCommandCoordinator.submitCommandAsync(applicationContext, commandText) { continueConv ->
            if (continueConv) {
                listenMode = ListenMode.COMMAND_CAPTURE
                updateNotification("Conversation mode • Listening for follow-up")
                scheduleListenRestart(350L)
            } else {
                listenMode = ListenMode.WAKE_PHRASE
                updateNotification(getString(R.string.wake_notification_listening))
                scheduleListenRestart(350L)
            }
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        recognizerIsForCommand = null
    }

    private fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_service_channel_description)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundCompat(contentText: String) {
        val notification = buildNotification(contentText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(contentText: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    private fun buildNotification(contentText: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val activateIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OmWakeForegroundService::class.java).setAction(ACTION_ACTIVATE_NOW),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val emergencyStopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, OmWakeForegroundService::class.java).setAction(ACTION_EMERGENCY_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopServiceIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, OmWakeForegroundService::class.java).setAction(ACTION_STOP_SERVICE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.wake_notification_title))
            .setContentText(contentText)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, getString(R.string.wake_notification_action_activate), activateIntent)
            .addAction(0, getString(R.string.wake_notification_action_stop), emergencyStopIntent)
            .addAction(0, "Pause Bg", stopServiceIntent)
            .build()
    }

    companion object {
        const val ACTION_START_WAKE = "com.example.voice.ACTION_START_WAKE"
        const val ACTION_ACTIVATE_NOW = "com.example.voice.ACTION_ACTIVATE_NOW"
        const val ACTION_EMERGENCY_STOP = "com.example.voice.ACTION_EMERGENCY_STOP"
        const val ACTION_STOP_SERVICE = "com.example.voice.ACTION_STOP_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, OmWakeForegroundService::class.java).setAction(ACTION_START_WAKE)
            ContextCompat.startForegroundService(context, intent)
        }

        fun activateNow(context: Context) {
            val intent = Intent(context, OmWakeForegroundService::class.java).setAction(ACTION_ACTIVATE_NOW)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, OmWakeForegroundService::class.java).setAction(ACTION_STOP_SERVICE)
            context.startService(intent)
        }
    }
}
