package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AssistantPhase
import com.example.ai.AssistantSessionState
import com.example.automation.CapturedNotification
import com.example.automation.OmAccessibilityService
import com.example.automation.OmNotificationListenerService
import com.example.automation.OmSystemActions
import com.example.call.CallAgentSessionState
import com.example.call.OmCallAgentManager
import com.example.data.AiProviderMode
import com.example.data.ApiKeyVault
import com.example.data.CallTranscriptEntity
import com.example.data.CommandLogEntity
import com.example.data.ContactAliasEntity
import com.example.data.MemoryFactEntity
import com.example.data.OmDatabase
import com.example.data.OmLanguageMode
import com.example.data.OmPreferencesRepository
import com.example.data.OmUserSettings
import com.example.data.VoiceShortcutEntity
import com.example.data.WakeSensitivity
import com.example.security.DeviceSecurityStatus
import com.example.security.OmAuthMethod
import com.example.security.OmDeviceSecurityManager
import com.example.voice.OmCommandCoordinator
import com.example.voice.OmElevenLabsSttClient
import com.example.voice.OmElevenLabsTtsClient
import com.example.voice.OmVoiceCatalog
import com.example.voice.OmVoiceOption
import com.example.voice.OmWakeForegroundService
import com.example.voice.ShakeSensitivity
import com.example.voice.WakePhraseMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OmRoute(val title: String) {
    HOME("Jarvis HUD"),
    VOICE_CONTROL("Voice Control"),
    AI_BRAIN("AI Brain"),
    API_MANAGER("API Manager"),
    AUTOMATION_CENTER("Automation Center"),
    COMMAND_HISTORY("Command History"),
    CONTACT_ALIASES("Contact Aliases"),
    MEMORY("Memory & Shortcuts"),
    PERMISSIONS("Permissions"),
    SETTINGS("Settings"),
    DEVICE_SECURITY("Device Security"),
    CALL_AGENT("AI Calling Agent")
}

class OmMainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = OmDatabase.getInstance(appContext)
    private val prefsRepo = OmPreferencesRepository(appContext)
    private val apiKeyVault = ApiKeyVault(appContext)

    val sessionState: StateFlow<AssistantSessionState> = OmCommandCoordinator.sessionState

    val settings: StateFlow<OmUserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OmUserSettings())

    val aliases: StateFlow<List<ContactAliasEntity>> = database.contactAliasDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val commandLogs: StateFlow<List<CommandLogEntity>> = database.commandLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val frequentCommands: StateFlow<List<String>> = database.commandLogDao().observeFrequentCommands()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memoryFacts: StateFlow<List<MemoryFactEntity>> = database.memoryFactDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val voiceShortcuts: StateFlow<List<VoiceShortcutEntity>> = database.voiceShortcutDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentNotifications: StateFlow<List<CapturedNotification>> =
        OmNotificationListenerService.recentNotifications

    val callState: StateFlow<CallAgentSessionState> = OmCallAgentManager.callState

    val callTranscripts: StateFlow<List<CallTranscriptEntity>> = database.callTranscriptDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasCustomApiKey: StateFlow<Boolean> = apiKeyVault.hasCustomKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val maskedApiKey: StateFlow<String> = apiKeyVault.maskedKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val hasElevenLabsKey: StateFlow<Boolean> = apiKeyVault.hasElevenLabsKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val maskedElevenLabsKey: StateFlow<String> = apiKeyVault.maskedElevenLabsKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _routeStack = MutableStateFlow(listOf(OmRoute.HOME))
    val currentRoute: StateFlow<OmRoute> = MutableStateFlow(OmRoute.HOME).also { flow ->
        viewModelScope.launch {
            _routeStack.collect { stack -> flow.value = stack.lastOrNull() ?: OmRoute.HOME }
        }
    }

    val canNavigateBack: Boolean
        get() = _routeStack.value.size > 1

    private val _commandInput = MutableStateFlow("")
    val commandInput: StateFlow<String> = _commandInput.asStateFlow()

    private val _showAccessibilityDisclosure = MutableStateFlow(false)
    val showAccessibilityDisclosure: StateFlow<Boolean> = _showAccessibilityDisclosure.asStateFlow()

    private val _showNotificationDisclosure = MutableStateFlow(false)
    val showNotificationDisclosure: StateFlow<Boolean> = _showNotificationDisclosure.asStateFlow()

    private val _apiKeyVerifyStatus = MutableStateFlow<String?>(null)
    val apiKeyVerifyStatus: StateFlow<String?> = _apiKeyVerifyStatus.asStateFlow()

    private val _isVerifyingApiKey = MutableStateFlow(false)
    val isVerifyingApiKey: StateFlow<Boolean> = _isVerifyingApiKey.asStateFlow()

    private val _elevenLabsVerifyStatus = MutableStateFlow<String?>(null)
    val elevenLabsVerifyStatus: StateFlow<String?> = _elevenLabsVerifyStatus.asStateFlow()

    private val _isVerifyingElevenLabs = MutableStateFlow(false)
    val isVerifyingElevenLabs: StateFlow<Boolean> = _isVerifyingElevenLabs.asStateFlow()

    private val _accessibilitySnapshot = MutableStateFlow("Tap Refresh to inspect active window nodes")
    val accessibilitySnapshot: StateFlow<String> = _accessibilitySnapshot.asStateFlow()

    private val _mediaVolumePercent = MutableStateFlow(OmSystemActions.getMediaVolumePercent(appContext))
    val mediaVolumePercent: StateFlow<Int> = _mediaVolumePercent.asStateFlow()

    private val _isBatteryOptimizedIgnored = MutableStateFlow(
        OmSystemActions.isIgnoringBatteryOptimizations(appContext)
    )
    val isBatteryOptimizedIgnored: StateFlow<Boolean> = _isBatteryOptimizedIgnored.asStateFlow()

    private val _hasOverlayPermission = MutableStateFlow(Settings.canDrawOverlays(appContext))
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    private val _deviceSecurityStatus = MutableStateFlow(OmDeviceSecurityManager.readStatus(appContext))
    val deviceSecurityStatus: StateFlow<DeviceSecurityStatus> = _deviceSecurityStatus.asStateFlow()

    private val _authTestFeedback = MutableStateFlow<String?>(null)
    val authTestFeedback: StateFlow<String?> = _authTestFeedback.asStateFlow()

    private val _availableVoices = MutableStateFlow(OmVoiceCatalog.curatedPresets)
    val availableVoices: StateFlow<List<OmVoiceOption>> = _availableVoices.asStateFlow()

    private var inlineRecognizer: SpeechRecognizer? = null
    private val elevenLabsSttClient = OmElevenLabsSttClient()
    private val elevenLabsTtsVerifyClient = OmElevenLabsTtsClient()

    init {
        refreshSystemStatuses()
        refreshAvailableVoices()
        viewModelScope.launch {
            OmAccessibilityService.isConnected.collect { connected ->
                OmCommandCoordinator.updateServiceFlags(accessibilityConnected = connected)
            }
        }
        viewModelScope.launch {
            OmNotificationListenerService.isConnected.collect { connected ->
                OmCommandCoordinator.updateServiceFlags(notificationListenerConnected = connected)
            }
        }
    }

    fun refreshAvailableVoices() {
        viewModelScope.launch {
            _availableVoices.value = OmCommandCoordinator.getAvailableVoices(appContext)
        }
    }

    fun refreshSystemStatuses() {
        val accConnected = OmAccessibilityService.isAccessibilityEnabledInSettings(appContext)
        val notifConnected = OmNotificationListenerService.isEnabledInSettings(appContext)
        OmCommandCoordinator.updateServiceFlags(
            accessibilityConnected = accConnected,
            notificationListenerConnected = notifConnected
        )
        _mediaVolumePercent.value = OmSystemActions.getMediaVolumePercent(appContext)
        _isBatteryOptimizedIgnored.value = OmSystemActions.isIgnoringBatteryOptimizations(appContext)
        _hasOverlayPermission.value = Settings.canDrawOverlays(appContext)
        _deviceSecurityStatus.value = OmDeviceSecurityManager.readStatus(appContext)
    }

    fun selectRootTab(route: OmRoute) {
        _routeStack.value = listOf(route)
    }

    fun navigateTo(route: OmRoute) {
        val current = _routeStack.value
        if (current.lastOrNull() == route) return
        _routeStack.value = current + route
    }

    fun navigateBack() {
        val current = _routeStack.value
        if (current.size > 1) {
            _routeStack.value = current.dropLast(1)
        }
    }

    fun onCommandInputChange(value: String) {
        _commandInput.value = value
    }

    fun submitTypedCommand() {
        val text = _commandInput.value.trim()
        if (text.isEmpty()) return
        _commandInput.value = ""
        OmCommandCoordinator.submitCommandAsync(appContext, text)
    }

    fun runPresetCommand(command: String) {
        OmCommandCoordinator.submitCommandAsync(appContext, command)
    }

    fun confirmSensitiveAction(approved: Boolean) {
        OmCommandCoordinator.resolvePendingConfirmation(approved)
    }

    fun emergencyStop() {
        destroyInlineRecognizer()
        OmCommandCoordinator.emergencyStop()
    }

    fun onOrbClicked(hasMicPermission: Boolean, onRequestMic: () -> Unit) {
        val phase = sessionState.value.phase

        // Barge-In: interrupt speaking immediately and listen
        if (phase == AssistantPhase.SPEAKING_RESULT && settings.value.bargeInEnabled) {
            OmCommandCoordinator.interruptSpeaking()
            if (hasMicPermission) {
                if (sessionState.value.isWakeServiceRunning) {
                    OmWakeForegroundService.activateNow(appContext)
                } else {
                    startInlineVoiceCapture()
                }
            }
            return
        }

        if (phase == AssistantPhase.THINKING ||
            phase == AssistantPhase.EXECUTING_ACTIONS ||
            phase == AssistantPhase.LISTENING_COMMAND ||
            phase == AssistantPhase.GREETING_BATAYO
        ) {
            emergencyStop()
            return
        }

        if (!hasMicPermission) {
            onRequestMic()
            return
        }

        if (sessionState.value.isWakeServiceRunning) {
            OmWakeForegroundService.activateNow(appContext)
        } else {
            startInlineVoiceCapture()
        }
    }

    private fun startInlineVoiceCapture() {
        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        viewModelScope.launch {
            OmCommandCoordinator.announceBatayoAndWait(appContext)
            val cur = settings.value
            val elevenKey = apiKeyVault.getElevenLabsApiKey()
            if (cur.elevenLabsSttEnabled && !elevenKey.isNullOrBlank()) {
                destroyInlineRecognizer()
                elevenLabsSttClient.startStreaming(
                    context = appContext,
                    apiKey = elevenKey,
                    modelId = cur.elevenLabsSttModel,
                    languageCode = cur.elevenLabsLanguageCode,
                    noiseGateEnabled = cur.noiseGateEnabled,
                    sensitivity = cur.wakeSensitivity,
                    onAudioLevelDb = { rmsDb -> OmCommandCoordinator.updateAudioLevel(rmsDb) },
                    onPartialTranscript = { text ->
                        if (WakePhraseMatcher.isEmergencyStop(text)) {
                            emergencyStop()
                        } else {
                            OmCommandCoordinator.updateLiveTranscript(text)
                        }
                    },
                    onFinalTranscript = { text ->
                        OmCommandCoordinator.updateAudioLevel(-2f)
                        if (WakePhraseMatcher.isEmergencyStop(text)) {
                            emergencyStop()
                        } else {
                            OmCommandCoordinator.submitCommandAsync(appContext, text)
                        }
                    },
                    onFallbackToAndroid = { _ ->
                        startAndroidSpeechCapture()
                    }
                )
            } else {
                startAndroidSpeechCapture()
            }
        }
    }

    private fun startAndroidSpeechCapture() {
        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            OmCommandCoordinator.setPhase(
                AssistantPhase.ERROR,
                errorMessage = "Speech recognition service unavailable on this device. Use the command bar below."
            )
            return
        }

        destroyInlineRecognizer()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        inlineRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {
                    OmCommandCoordinator.updateAudioLevel(rmsdB)
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    OmCommandCoordinator.updateAudioLevel(-2f)
                }
                override fun onError(error: Int) {
                    destroyInlineRecognizer()
                    OmCommandCoordinator.updateAudioLevel(-2f)
                    OmCommandCoordinator.setPhase(
                        if (sessionState.value.isWakeServiceRunning) AssistantPhase.WAKE_LISTENING else AssistantPhase.IDLE,
                        spokenOutput = "Koi awaaz nahi mili. Dubara tap karein ya type karein."
                    )
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (WakePhraseMatcher.isEmergencyStop(text)) {
                        emergencyStop()
                        return
                    }
                    if (text.isNotBlank()) {
                        OmCommandCoordinator.updateLiveTranscript(text)
                    }
                }
                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    destroyInlineRecognizer()
                    OmCommandCoordinator.updateAudioLevel(-2f)
                    if (text.isNotBlank()) {
                        OmCommandCoordinator.submitCommandAsync(appContext, text)
                    } else {
                        OmCommandCoordinator.setPhase(AssistantPhase.IDLE)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                val langMode = settings.value.languageMode
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langMode.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (langMode == OmLanguageMode.AUTO) "hi-IN" else langMode.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer.startListening(intent)
    }

    // Voice & Background Controls
    fun setWakeServiceEnabled(enabled: Boolean, hasMicPermission: Boolean, onRequestMic: () -> Unit) {
        if (enabled && !hasMicPermission) {
            onRequestMic()
            return
        }
        viewModelScope.launch {
            prefsRepo.setWakeServiceEnabled(enabled)
            if (enabled) OmWakeForegroundService.start(appContext)
            else OmWakeForegroundService.stop(appContext)
        }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setFloatingOverlayEnabled(enabled) }
    fun setConversationMode(enabled: Boolean) = viewModelScope.launch { prefsRepo.setConversationModeEnabled(enabled) }
    fun setBargeInEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setBargeInEnabled(enabled) }
    fun setNoiseGateEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setNoiseGateEnabled(enabled) }
    fun setWakeSensitivity(sensitivity: WakeSensitivity) = viewModelScope.launch { prefsRepo.setWakeSensitivity(sensitivity) }
    fun setLanguageMode(mode: OmLanguageMode) = viewModelScope.launch { prefsRepo.setLanguageMode(mode) }
    fun setSelectedVoiceId(voiceId: String) {
        viewModelScope.launch {
            if (voiceId.startsWith("elevenlabs:")) {
                val id = voiceId.removePrefix("elevenlabs:").ifBlank { settings.value.elevenLabsVoiceId }
                prefsRepo.setElevenLabsAsMainVoice(id)
            } else {
                prefsRepo.setSelectedVoiceId(voiceId)
            }
        }
    }

    fun setElevenLabsAsMainVoice(previewAfterSelect: Boolean = true) {
        viewModelScope.launch {
            val voiceId = settings.value.elevenLabsVoiceId
            prefsRepo.setElevenLabsAsMainVoice(voiceId)
            if (previewAfterSelect) {
                val option = OmVoiceCatalog.elevenLabsVoiceOption(voiceId)
                OmCommandCoordinator.previewVoice(
                    context = appContext,
                    option = option,
                    voicePitch = settings.value.voicePitch,
                    speechRate = settings.value.speechRate
                )
            }
        }
    }
    fun setVoicePitch(pitch: Float) = viewModelScope.launch { prefsRepo.setVoicePitch(pitch) }
    fun setSpeechRate(rate: Float) = viewModelScope.launch { prefsRepo.setSpeechRate(rate) }
    fun previewVoice(option: OmVoiceOption) {
        viewModelScope.launch {
            prefsRepo.setSelectedVoiceId(option.id)
            OmCommandCoordinator.previewVoice(
                context = appContext,
                option = option,
                voicePitch = settings.value.voicePitch,
                speechRate = settings.value.speechRate
            )
        }
    }
    fun setUserDisplayName(name: String) = viewModelScope.launch { prefsRepo.setUserDisplayName(name) }
    fun setShakeEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setShakeEnabled(enabled) }
    fun setShakeSensitivity(sensitivity: ShakeSensitivity) = viewModelScope.launch { prefsRepo.setShakeSensitivity(sensitivity) }
    fun setPreferredAuthMethod(method: OmAuthMethod) = viewModelScope.launch { prefsRepo.setPreferredAuthMethod(method) }
    fun setRequireAuthForSensitiveActions(enabled: Boolean) = viewModelScope.launch { prefsRepo.setRequireAuthForSensitiveActions(enabled) }

    fun testSystemAuthentication(legacyLauncher: (Intent) -> Unit) {
        viewModelScope.launch {
            val (_, msg) = OmDeviceSecurityManager.authenticateWithSystemCredential(
                context = appContext,
                title = "Verify Device Lock",
                subtitle = "Confirm identity for OM Assistant",
                preferredMethod = settings.value.preferredAuthMethod,
                legacyLauncher = legacyLauncher
            )
            _authTestFeedback.value = msg
            refreshSystemStatuses()
        }
    }

    fun openAndroidSecuritySettings() {
        OmSystemActions.openSettingsScreen(appContext, "security")
    }

    // AI Calling Agent Controls
    fun startQuickAiCall(contactQuery: String, message: String, legacyLauncher: (Intent) -> Unit) {
        viewModelScope.launch {
            val cur = settings.value
            if (cur.requireAuthForSensitiveActions) {
                val (ok, msg) = OmDeviceSecurityManager.authenticateWithSystemCredential(
                    context = appContext,
                    title = "Authorize AI Call",
                    subtitle = "Confirm before calling $contactQuery",
                    preferredMethod = cur.preferredAuthMethod,
                    legacyLauncher = legacyLauncher
                )
                if (!ok) {
                    OmCommandCoordinator.setPhase(
                        phase = AssistantPhase.ERROR,
                        spokenOutput = msg,
                        errorMessage = msg
                    )
                    return@launch
                }
            }
            val resolved = OmCallAgentManager.resolveContact(appContext, contactQuery)
            OmCallAgentManager.startCallSession(
                context = appContext,
                contact = resolved,
                messageToDeliver = message.trim(),
                userDisplayName = cur.userDisplayName
            )
        }
    }

    fun speakCallIntro() = OmCallAgentManager.speakAiIntroAndIdentityQuestion(appContext)
    fun confirmCallRecipientAndDeliver() = OmCallAgentManager.confirmRecipientAndDeliverMessage(appContext)
    fun toggleCallSpeakerphone(enabled: Boolean) = OmCallAgentManager.toggleSpeakerphone(appContext, enabled)
    fun startCallTranscriptListening() = OmCallAgentManager.startRecipientTranscription(appContext)
    fun stopCallTranscriptListening() = OmCallAgentManager.stopRecipientTranscription()
    fun finishCallSession() = OmCallAgentManager.finishAndSummarizeSession(appContext)
    fun deleteCallTranscript(entry: CallTranscriptEntity) = viewModelScope.launch {
        database.callTranscriptDao().delete(entry)
    }
    fun clearAllCallTranscripts() = viewModelScope.launch {
        database.callTranscriptDao().clearAll()
    }

    fun openFloatingOverlay() = OmCommandCoordinator.showOverlay()
    fun dismissFloatingOverlay() = OmCommandCoordinator.dismissOverlay()
    fun cancelOverlayAutoMinimize() = OmCommandCoordinator.cancelAutoMinimize()

    // AI Brain & Safety Preferences
    fun setConfirmSensitiveActions(enabled: Boolean) = viewModelScope.launch { prefsRepo.setConfirmSensitiveActions(enabled) }
    fun setAutoRetryFailedSteps(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoRetryFailedSteps(enabled) }
    fun setSpeakStepProgress(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSpeakStepProgress(enabled) }
    fun setLowRamPerformanceMode(enabled: Boolean) = viewModelScope.launch { prefsRepo.setLowRamPerformanceMode(enabled) }
    fun setCustomSystemPersona(persona: String) = viewModelScope.launch { prefsRepo.setCustomSystemPersona(persona) }
    fun clearConversationContext() = OmCommandCoordinator.clearConversationContext()

    // API Manager
    fun setAiProviderMode(mode: AiProviderMode) = viewModelScope.launch { prefsRepo.setAiProviderMode(mode) }
    fun setCustomGeminiModel(model: String) = viewModelScope.launch { prefsRepo.setCustomGeminiModel(model) }

    fun saveAndVerifyApiKey(rawKey: String, modelName: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            _apiKeyVerifyStatus.value = "Please paste a valid Gemini API key."
            return
        }
        viewModelScope.launch {
            _isVerifyingApiKey.value = true
            _apiKeyVerifyStatus.value = "Verifying with Gemini API..."
            apiKeyVault.saveApiKey(trimmed)
            prefsRepo.setCustomGeminiModel(modelName)
            val result = OmCommandCoordinator.getPlanner().verifyCustomApiKey(trimmed, modelName)
            _apiKeyVerifyStatus.value = result.fold(
                onSuccess = { msg -> "Saved & Encrypted • $msg" },
                onFailure = { err -> "Saved encrypted, but verification failed: ${err.localizedMessage}" }
            )
            _isVerifyingApiKey.value = false
        }
    }

    fun clearSavedApiKey() {
        viewModelScope.launch {
            apiKeyVault.clearApiKey()
            _apiKeyVerifyStatus.value = "Personal Gemini API key removed from Keystore vault."
        }
    }

    // ElevenLabs Voice & Scribe STT Controls
    fun setElevenLabsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setElevenLabsEnabled(enabled) }
    fun setElevenLabsVoiceId(voiceId: String) = viewModelScope.launch { prefsRepo.setElevenLabsVoiceId(voiceId) }
    fun setElevenLabsStreamingEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setElevenLabsStreamingEnabled(enabled) }
    fun setElevenLabsSpeed(speed: Float) = viewModelScope.launch { prefsRepo.setElevenLabsSpeed(speed) }
    fun setElevenLabsStability(stability: Float) = viewModelScope.launch { prefsRepo.setElevenLabsStability(stability) }
    fun setElevenLabsSimilarity(similarity: Float) = viewModelScope.launch { prefsRepo.setElevenLabsSimilarity(similarity) }
    fun setElevenLabsSttEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setElevenLabsSttEnabled(enabled) }
    fun setElevenLabsSttModel(model: String) = viewModelScope.launch { prefsRepo.setElevenLabsSttModel(model) }

    fun saveAndVerifyElevenLabsKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            _elevenLabsVerifyStatus.value = "Please paste a valid ElevenLabs API key (sk_...)."
            return
        }
        viewModelScope.launch {
            _isVerifyingElevenLabs.value = true
            _elevenLabsVerifyStatus.value = "Verifying ElevenLabs API key..."
            apiKeyVault.saveElevenLabsApiKey(trimmed)
            prefsRepo.setElevenLabsAsMainVoice(settings.value.elevenLabsVoiceId)
            val result = elevenLabsTtsVerifyClient.verifyApiKey(trimmed)
            _elevenLabsVerifyStatus.value = result.fold(
                onSuccess = { msg -> "Saved, Encrypted & Set as Main Voice • $msg" },
                onFailure = { err -> "Saved encrypted & set as Main Voice, verification error: ${err.localizedMessage}" }
            )
            _isVerifyingElevenLabs.value = false
        }
    }

    fun clearSavedElevenLabsKey() {
        viewModelScope.launch {
            apiKeyVault.clearElevenLabsApiKey()
            _elevenLabsVerifyStatus.value = "ElevenLabs API key removed from Keystore vault."
        }
    }

    // Automation Center Actions
    fun refreshAccessibilitySnapshot() {
        val svc = OmAccessibilityService.instance
        _accessibilitySnapshot.value = svc?.captureScreenSummary()
            ?: "Accessibility Service not active. Enable in Permissions screen."
    }

    fun toggleFlashlight(on: Boolean) {
        OmSystemActions.toggleFlashlight(appContext, if (on) "on" else "off")
    }

    fun setMediaVolumePercent(percent: Int) {
        OmSystemActions.adjustVolume(appContext, percent.toString())
        _mediaVolumePercent.value = OmSystemActions.getMediaVolumePercent(appContext)
    }

    // Aliases, Memory, Shortcuts, Logs
    fun saveAlias(spokenName: String, targetName: String, appHint: String, phoneNumber: String) {
        if (spokenName.isBlank() || targetName.isBlank()) return
        viewModelScope.launch {
            database.contactAliasDao().upsert(
                ContactAliasEntity(
                    spokenName = spokenName.trim(),
                    targetName = targetName.trim(),
                    appHint = appHint.trim().ifBlank { "Any" },
                    phoneNumber = phoneNumber.trim()
                )
            )
        }
    }

    fun deleteAlias(alias: ContactAliasEntity) = viewModelScope.launch {
        database.contactAliasDao().delete(alias)
    }

    fun saveMemoryFact(title: String, detail: String, category: String) {
        if (title.isBlank() || detail.isBlank()) return
        viewModelScope.launch {
            database.memoryFactDao().upsert(
                MemoryFactEntity(
                    title = title.trim(),
                    detail = detail.trim(),
                    category = category.trim().ifBlank { "Preference" }
                )
            )
        }
    }

    fun deleteMemoryFact(fact: MemoryFactEntity) = viewModelScope.launch {
        database.memoryFactDao().delete(fact)
    }

    fun saveVoiceShortcut(triggerPhrase: String, expandedCommand: String) {
        if (triggerPhrase.isBlank() || expandedCommand.isBlank()) return
        viewModelScope.launch {
            database.voiceShortcutDao().upsert(
                VoiceShortcutEntity(
                    triggerPhrase = triggerPhrase.trim(),
                    expandedCommand = expandedCommand.trim()
                )
            )
        }
    }

    fun deleteVoiceShortcut(shortcut: VoiceShortcutEntity) = viewModelScope.launch {
        database.voiceShortcutDao().delete(shortcut)
    }

    fun clearAllMemoryAndShortcuts() = viewModelScope.launch {
        database.memoryFactDao().clearAll()
        database.voiceShortcutDao().clearAll()
    }

    fun clearCommandHistory() = viewModelScope.launch {
        database.commandLogDao().clearAll()
    }

    // Disclosures
    fun requestAccessibilitySetup() { _showAccessibilityDisclosure.value = true }
    fun dismissAccessibilityDisclosure() { _showAccessibilityDisclosure.value = false }
    fun confirmAccessibilityDisclosure() {
        _showAccessibilityDisclosure.value = false
        viewModelScope.launch { prefsRepo.setAccessibilityDisclosureAccepted(true) }
    }

    fun requestNotificationListenerSetup() { _showNotificationDisclosure.value = true }
    fun dismissNotificationListenerSetup() { _showNotificationDisclosure.value = false }

    private fun destroyInlineRecognizer() {
        elevenLabsSttClient.stop()
        try {
            inlineRecognizer?.cancel()
            inlineRecognizer?.destroy()
        } catch (_: Exception) {
        }
        inlineRecognizer = null
    }

    override fun onCleared() {
        destroyInlineRecognizer()
        elevenLabsTtsVerifyClient.stopPlayback()
        super.onCleared()
    }
}
