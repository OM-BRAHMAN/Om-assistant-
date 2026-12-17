package com.example.voice

import android.content.Context
import android.util.Log
import com.example.ai.ActionPlan
import com.example.ai.AssistantPhase
import com.example.ai.AssistantSessionState
import com.example.ai.AutomationStep
import com.example.ai.AutomationStepType
import com.example.ai.ChatContextTurn
import com.example.ai.GeminiCommandPlanner
import com.example.ai.LiveExecutionStep
import com.example.ai.PendingConfirmation
import com.example.ai.StepExecutionStatus
import com.example.automation.OmAccessibilityService
import com.example.automation.OmNotificationListenerService
import com.example.automation.OmSystemActions
import com.example.call.OmCallAgentManager
import com.example.data.ApiKeyVault
import com.example.data.CommandLogEntity
import com.example.data.MemoryFactEntity
import com.example.data.OmDatabase
import com.example.data.OmPreferencesRepository
import com.example.data.OmUserSettings
import com.example.security.OmDeviceSecurityManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "OmCommandCoordinator"

object OmCommandCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _sessionState = MutableStateFlow(AssistantSessionState())
    val sessionState: StateFlow<AssistantSessionState> = _sessionState.asStateFlow()

    @Volatile
    private var ttsEngine: OmTtsEngine? = null

    @Volatile
    private var planner: GeminiCommandPlanner? = null

    private var activeJob: Job? = null
    private var autoMinimizeJob: Job? = null
    private var confirmationDeferred: CompletableDeferred<Boolean>? = null
    private val conversationHistory = mutableListOf<ChatContextTurn>()

    private fun getTts(context: Context): OmTtsEngine {
        return ttsEngine ?: synchronized(this) {
            ttsEngine ?: OmTtsEngine(context.applicationContext).also { ttsEngine = it }
        }
    }

    fun getPlanner(): GeminiCommandPlanner {
        return planner ?: synchronized(this) {
            planner ?: GeminiCommandPlanner().also { planner = it }
        }
    }

    suspend fun getAvailableVoices(context: Context): List<OmVoiceOption> {
        return getTts(context).getAvailableVoices()
    }

    fun previewVoice(
        context: Context,
        option: OmVoiceOption,
        voicePitch: Float,
        speechRate: Float
    ) {
        scope.launch {
            getTts(context).stop()
            val sample = if (option.preferIndian) {
                "नमस्ते बॉस, मैं OM हूँ। Ready for your Hindi and English commands."
            } else {
                "Hello boss, I am OM. मैं हिंदी और English दोनों में आपकी मदद के लिए तैयार हूँ।"
            }
            getTts(context).speakAndAwait(
                text = sample,
                languageHint = option.preferredLocaleTag,
                selectedVoiceId = option.id,
                voicePitch = voicePitch,
                speechRate = speechRate,
                allowElevenLabs = option.id.startsWith("elevenlabs:")
            )
        }
    }

    fun updateServiceFlags(
        wakeRunning: Boolean? = null,
        accessibilityConnected: Boolean? = null,
        notificationListenerConnected: Boolean? = null
    ) {
        _sessionState.update { current ->
            val nextWake = wakeRunning ?: current.isWakeServiceRunning
            val nextAcc = accessibilityConnected ?: current.isAccessibilityConnected
            val nextNotif = notificationListenerConnected ?: current.isNotificationListenerConnected
            val nextPhase = when {
                current.phase == AssistantPhase.IDLE && nextWake -> AssistantPhase.WAKE_LISTENING
                current.phase == AssistantPhase.WAKE_LISTENING && !nextWake -> AssistantPhase.IDLE
                else -> current.phase
            }
            current.copy(
                isWakeServiceRunning = nextWake,
                isAccessibilityConnected = nextAcc,
                isNotificationListenerConnected = nextNotif,
                phase = nextPhase
            )
        }
    }

    fun updateAudioLevel(rmsDb: Float) {
        val normalized = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
        _sessionState.update { it.copy(audioLevel = normalized) }
    }

    fun updateLiveTranscript(text: String) {
        _sessionState.update { it.copy(liveTranscript = text) }
    }

    fun setPhase(phase: AssistantPhase, spokenOutput: String? = null, errorMessage: String? = null) {
        _sessionState.update { current ->
            current.copy(
                phase = phase,
                spokenOutput = spokenOutput ?: current.spokenOutput,
                errorMessage = errorMessage
            )
        }
    }

    fun clearConversationContext() {
        conversationHistory.clear()
        _sessionState.update { it.copy(conversationTurnCount = 0) }
    }

    fun resolvePendingConfirmation(approved: Boolean) {
        confirmationDeferred?.complete(approved)
    }

    fun isAwaitingConfirmation(): Boolean {
        return _sessionState.value.phase == AssistantPhase.AWAITING_CONFIRMATION &&
            confirmationDeferred != null
    }

    fun interruptSpeaking() {
        ttsEngine?.stop()
    }

    fun showOverlay() {
        cancelAutoMinimize()
        _sessionState.update { it.copy(isOverlayVisible = true) }
    }

    fun dismissOverlay() {
        cancelAutoMinimize()
        _sessionState.update { it.copy(isOverlayVisible = false) }
    }

    fun cancelAutoMinimize() {
        autoMinimizeJob?.cancel()
        autoMinimizeJob = null
    }

    fun scheduleAutoMinimize(delayMs: Long = 2200L) {
        autoMinimizeJob?.cancel()
        autoMinimizeJob = scope.launch {
            delay(delayMs)
            val currentPhase = _sessionState.value.phase
            if (currentPhase == AssistantPhase.IDLE ||
                currentPhase == AssistantPhase.WAKE_LISTENING ||
                currentPhase == AssistantPhase.ERROR
            ) {
                _sessionState.update { it.copy(isOverlayVisible = false) }
            }
        }
    }

    fun emergencyStop() {
        Log.w(TAG, "OM STOP emergency halt triggered.")
        cancelAutoMinimize()
        confirmationDeferred?.complete(false)
        confirmationDeferred = null
        activeJob?.cancel()
        activeJob = null
        ttsEngine?.stop()
        _sessionState.update { state ->
            state.copy(
                phase = if (state.isWakeServiceRunning) AssistantPhase.WAKE_LISTENING else AssistantPhase.IDLE,
                audioLevel = 0f,
                pendingConfirmation = null,
                activeStepLabel = "",
                spokenOutput = "OM STOP: All active tasks cancelled immediately.",
                errorMessage = null
            )
        }
        scheduleAutoMinimize(1500L)
    }

    suspend fun announceBatayoAndWait(context: Context) {
        val prefs = OmPreferencesRepository(context.applicationContext).settingsFlow.first()
        cancelAutoMinimize()
        ttsEngine?.stop()
        _sessionState.update {
            it.copy(
                phase = AssistantPhase.GREETING_BATAYO,
                isOverlayVisible = prefs.floatingOverlayEnabled,
                spokenOutput = "Batayo",
                liveTranscript = "",
                activeStepLabel = "",
                pendingConfirmation = null,
                errorMessage = null
            )
        }
        OmAudioFeedback.playWakeChime()
        getTts(context).speakAndAwait(
            text = "Batayo",
            languageHint = prefs.languageMode.bcp47Tag,
            selectedVoiceId = prefs.selectedVoiceId,
            voicePitch = prefs.voicePitch,
            speechRate = prefs.speechRate
        )
        _sessionState.update {
            it.copy(
                phase = AssistantPhase.LISTENING_COMMAND,
                spokenOutput = "Sun raha hoon... boliye"
            )
        }
    }

    fun submitCommandAsync(
        context: Context,
        commandText: String,
        onFinished: ((shouldContinueConversation: Boolean) -> Unit)? = null
    ) {
        if (WakePhraseMatcher.isEmergencyStop(commandText)) {
            emergencyStop()
            onFinished?.invoke(false)
            return
        }

        if (isAwaitingConfirmation()) {
            val decision = WakePhraseMatcher.parseConfirmationResponse(commandText)
            if (decision != null) {
                resolvePendingConfirmation(decision)
                return
            }
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            var continueConv = false
            try {
                continueConv = executeCommandInternal(context.applicationContext, commandText)
            } finally {
                onFinished?.invoke(continueConv)
            }
        }
    }

    private suspend fun executeCommandInternal(context: Context, rawCommand: String): Boolean {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return false

        val db = OmDatabase.getInstance(context)
        val prefsRepo = OmPreferencesRepository(context)
        val settings = prefsRepo.settingsFlow.first()
        val vault = ApiKeyVault(context)
        val customApiKey = vault.getApiKey()

        // Expand custom voice shortcut if matched
        val shortcuts = db.voiceShortcutDao().getAll()
        val matchedShortcut = shortcuts.firstOrNull {
            it.triggerPhrase.equals(trimmed, ignoreCase = true) ||
                trimmed.lowercase().contains(it.triggerPhrase.lowercase())
        }
        val effectiveCommand = if (matchedShortcut != null) {
            db.voiceShortcutDao().incrementUsage(matchedShortcut.id)
            matchedShortcut.expandedCommand
        } else {
            trimmed
        }

        val aliases = db.contactAliasDao().getAll()
        val memoryFacts = db.memoryFactDao().getAll()
        val installedApps = OmSystemActions.getInstalledLauncherApps(context)
        val recentNotifications = OmSystemActions.readNotificationsSummary(context)

        cancelAutoMinimize()
        _sessionState.update {
            it.copy(
                phase = AssistantPhase.THINKING,
                isOverlayVisible = settings.floatingOverlayEnabled,
                lastCommand = trimmed,
                liveTranscript = trimmed,
                spokenOutput = "Soch raha hoon...",
                intentSummary = "",
                activeStepLabel = "Thinking...",
                liveSteps = emptyList(),
                pendingConfirmation = null,
                errorMessage = null
            )
        }

        try {
            val (plan, engineUsed) = getPlanner().planCommand(
                userCommand = effectiveCommand,
                languageMode = settings.languageMode,
                customSystemPersona = settings.customSystemPersona,
                providerMode = settings.aiProviderMode,
                customApiKey = customApiKey,
                customModelName = settings.customGeminiModel,
                aliases = aliases,
                memoryFacts = memoryFacts,
                shortcuts = shortcuts,
                installedApps = installedApps,
                conversationHistory = conversationHistory.toList(),
                recentNotificationsSummary = recentNotifications
            )

            // Persist any learned personal memory fact
            if (plan.learnedMemoryTitle.isNotBlank() && plan.learnedMemoryDetail.isNotBlank()) {
                db.memoryFactDao().upsert(
                    MemoryFactEntity(
                        title = plan.learnedMemoryTitle,
                        detail = plan.learnedMemoryDetail,
                        category = "Learned"
                    )
                )
            }

            val initialLiveSteps = plan.steps.mapIndexed { idx, step ->
                LiveExecutionStep(index = idx + 1, step = step, status = StepExecutionStatus.PENDING)
            }

            _sessionState.update {
                it.copy(
                    intentSummary = plan.intentSummary,
                    liveSteps = initialLiveSteps,
                    spokenOutput = plan.spokenReply,
                    activeAiEngineLabel = engineUsed
                )
            }

            var allSucceeded = true
            var failureReason: String? = null
            var userCancelledSensitive = false

            val screenLocked = OmDeviceSecurityManager.isScreenLocked(context)
            _sessionState.update { it.copy(isDeviceLocked = screenLocked) }

            if (plan.steps.isNotEmpty() && screenLocked && !OmDeviceSecurityManager.isPlanPermittedWhileLocked(plan.steps)) {
                val lockNotice = "Phone locked hai. Privacy ke liye yeh command chalane se pehle apna system screen lock unlock karein."
                allSucceeded = false
                failureReason = lockNotice
                _sessionState.update { current ->
                    current.copy(
                        liveSteps = current.liveSteps.map { it.copy(status = StepExecutionStatus.FAILED, detail = "Requires system unlock") },
                        spokenOutput = lockNotice
                    )
                }
            } else if (plan.steps.isNotEmpty()) {
                if (settings.speakStepProgress) {
                    getTts(context).speakAndAwait(
                        text = plan.spokenReply,
                        languageHint = plan.replyLanguage,
                        selectedVoiceId = settings.selectedVoiceId,
                        voicePitch = settings.voicePitch,
                        speechRate = settings.speechRate
                    )
                }

                _sessionState.update { it.copy(phase = AssistantPhase.EXECUTING_ACTIONS) }
                val accService = OmAccessibilityService.instance
                var didAttemptRecovery = false

                var i = 0
                while (i < plan.steps.size) {
                    val step = plan.steps[i]

                    // Sensitive Action Confirmation Gate
                    if (shouldConfirmStep(step, settings)) {
                        val confirmMsg = step.confirmationPrompt.ifBlank {
                            "Kya main yeh action complete kar doon: ${step.description}?"
                        }
                        updateStepStatus(i, StepExecutionStatus.AWAITING_CONFIRMATION, "Waiting for your confirmation")
                        val deferred = CompletableDeferred<Boolean>()
                        confirmationDeferred = deferred
                        _sessionState.update {
                            it.copy(
                                phase = AssistantPhase.AWAITING_CONFIRMATION,
                                spokenOutput = confirmMsg,
                                pendingConfirmation = PendingConfirmation(
                                    stepIndex = i,
                                    actionDescription = step.description,
                                    spokenPrompt = confirmMsg
                                )
                            )
                        }
                        getTts(context).speakAndAwait(
                            text = confirmMsg,
                            languageHint = plan.replyLanguage,
                            selectedVoiceId = settings.selectedVoiceId,
                            voicePitch = settings.voicePitch,
                            speechRate = settings.speechRate
                        )

                        val approved = withTimeoutOrNull(35_000L) { deferred.await() } ?: false
                        confirmationDeferred = null
                        _sessionState.update { it.copy(pendingConfirmation = null) }

                        if (!approved) {
                            updateStepStatus(i, StepExecutionStatus.FAILED, "Cancelled by user")
                            allSucceeded = false
                            userCancelledSensitive = true
                            failureReason = "Action cancelled before sending."
                            break
                        }

                        if (settings.requireAuthForSensitiveActions) {
                            val (authOk, authMsg) = OmDeviceSecurityManager.authenticateWithSystemCredential(
                                context = context,
                                title = "Verify Identity for OM Action",
                                subtitle = step.description,
                                preferredMethod = settings.preferredAuthMethod
                            )
                            if (!authOk) {
                                updateStepStatus(i, StepExecutionStatus.FAILED, authMsg)
                                allSucceeded = false
                                userCancelledSensitive = true
                                failureReason = authMsg
                                break
                            }
                        }

                        _sessionState.update { it.copy(phase = AssistantPhase.EXECUTING_ACTIONS) }
                    }

                    updateStepStatus(i, StepExecutionStatus.RUNNING, "Running...")
                    _sessionState.update { it.copy(activeStepLabel = step.description) }
                    val (ok, detail) = executeSingleStep(context, accService, step, settings)

                    if (ok) {
                        updateStepStatus(i, StepExecutionStatus.SUCCEEDED, detail)
                    } else if (step.optional) {
                        updateStepStatus(i, StepExecutionStatus.SUCCEEDED, "Skipped optional step")
                    } else if (settings.autoRetryFailedSteps && !didAttemptRecovery && accService != null) {
                        didAttemptRecovery = true
                        updateStepStatus(i, StepExecutionStatus.RUNNING, "Unexpected screen — recovering...")
                        val recovered = attemptAiRecovery(
                            context = context,
                            accService = accService,
                            originalCommand = effectiveCommand,
                            failedStep = step,
                            failureDetail = detail,
                            settings = settings,
                            customApiKey = customApiKey
                        )
                        if (recovered) {
                            updateStepStatus(i, StepExecutionStatus.SUCCEEDED, "Recovered & completed")
                        } else {
                            updateStepStatus(i, StepExecutionStatus.FAILED, detail)
                            allSucceeded = false
                            failureReason = detail
                            break
                        }
                    } else {
                        updateStepStatus(i, StepExecutionStatus.FAILED, detail)
                        allSucceeded = false
                        failureReason = detail
                        break
                    }

                    delay(180L)
                    i++
                }
            }

            val finalSpeech = when {
                userCancelledSensitive -> "Theek hai boss, maine send cancel kar diya hai."
                allSucceeded && plan.steps.isNotEmpty() -> {
                    OmAudioFeedback.playSuccessChime()
                    "Done boss. ${plan.intentSummary} complete ho gaya."
                }
                allSucceeded -> {
                    OmAudioFeedback.playSuccessChime()
                    plan.spokenReply
                }
                else -> {
                    OmAudioFeedback.playErrorChime()
                    if (OmAccessibilityService.instance == null && plan.steps.any { requiresAccessibility(it.stepType) }) {
                        "App open attempt kiya, par hands-free tap aur typing ke liye Permissions screen me Om Accessibility Service enable karein."
                    } else {
                        "Step poora nahi ho saka: ${failureReason ?: "Screen element nahi mila"}."
                    }
                }
            }

            // Record conversation context
            conversationHistory.add(ChatContextTurn(userText = trimmed, assistantReply = finalSpeech))
            if (conversationHistory.size > 6) {
                conversationHistory.removeAt(0)
            }

            _sessionState.update {
                it.copy(
                    phase = AssistantPhase.SPEAKING_RESULT,
                    spokenOutput = finalSpeech,
                    conversationTurnCount = conversationHistory.size,
                    errorMessage = if (allSucceeded || userCancelledSensitive) null else failureReason
                )
            }

            db.commandLogDao().insert(
                CommandLogEntity(
                    commandText = trimmed,
                    intentSummary = plan.intentSummary,
                    spokenReply = finalSpeech,
                    stepsSummary = if (plan.steps.isEmpty()) {
                        "Direct AI response ($engineUsed)"
                    } else {
                        "${plan.steps.size} steps • $engineUsed"
                    },
                    succeeded = allSucceeded
                )
            )

            getTts(context).speakAndAwait(
                text = finalSpeech,
                languageHint = plan.replyLanguage,
                selectedVoiceId = settings.selectedVoiceId,
                voicePitch = settings.voicePitch,
                speechRate = settings.speechRate
            )

            _sessionState.update { state ->
                state.copy(
                    phase = if (state.isWakeServiceRunning) AssistantPhase.WAKE_LISTENING else AssistantPhase.IDLE,
                    activeStepLabel = "",
                    audioLevel = 0f
                )
            }

            // Continue conversation mode automatically if enabled and no external app took over the screen
            val shouldContinue = settings.conversationModeEnabled && plan.steps.isEmpty() && allSucceeded
            if (!shouldContinue && settings.floatingOverlayEnabled) {
                scheduleAutoMinimize(2200L)
            }
            return shouldContinue
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI planning timed out", e)
            handleFailure(context, trimmed, "Request timed out. Network check karke dobara bolein.", settings, db)
            return false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Command planning or execution failed", e)
            val msg = e.localizedMessage ?: "AI request failed."
            handleFailure(context, trimmed, msg, settings, db)
            return false
        }
    }

    private suspend fun attemptAiRecovery(
        context: Context,
        accService: OmAccessibilityService,
        originalCommand: String,
        failedStep: AutomationStep,
        failureDetail: String,
        settings: OmUserSettings,
        customApiKey: String?
    ): Boolean {
        return try {
            val screenSummary = accService.captureScreenSummary()
            val (recoveryPlan, _) = getPlanner().planRecovery(
                originalCommand = originalCommand,
                failedStep = failedStep,
                failureDetail = failureDetail,
                screenSummary = screenSummary,
                languageMode = settings.languageMode,
                providerMode = settings.aiProviderMode,
                customApiKey = customApiKey,
                customModelName = settings.customGeminiModel
            )
            if (recoveryPlan.steps.isEmpty()) return false
            for (recStep in recoveryPlan.steps.take(3)) {
                val (ok, _) = executeSingleStep(context, accService, recStep, settings)
                if (!ok && !recStep.optional) return false
                delay(180L)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Recovery attempt failed: ${e.message}")
            false
        }
    }

    private fun shouldConfirmStep(step: AutomationStep, settings: OmUserSettings): Boolean {
        if (!settings.confirmSensitiveActions) return false
        if (step.requiresConfirmation) return true
        val combinedHints = step.targetHints.joinToString(" ").lowercase()
        val descLower = step.description.lowercase()
        val isSendOrPost = step.stepType == AutomationStepType.CLICK_TARGET &&
            (combinedHints.contains("send") ||
                combinedHints.contains("post") ||
                descLower.contains("send message") ||
                descLower.contains("post comment") ||
                descLower.contains("buy") ||
                descLower.contains("purchase"))
        return isSendOrPost ||
            step.stepType == AutomationStepType.DIAL_CALL ||
            step.stepType == AutomationStepType.AI_VOICE_CALL
    }

    private suspend fun handleFailure(
        context: Context,
        commandText: String,
        message: String,
        settings: OmUserSettings,
        db: OmDatabase
    ) {
        OmAudioFeedback.playErrorChime()
        _sessionState.update {
            it.copy(
                phase = AssistantPhase.ERROR,
                errorMessage = message,
                spokenOutput = message,
                pendingConfirmation = null,
                audioLevel = 0f
            )
        }
        db.commandLogDao().insert(
            CommandLogEntity(
                commandText = commandText,
                intentSummary = "Execution Error",
                spokenReply = message,
                stepsSummary = "Failed",
                succeeded = false
            )
        )
        getTts(context).speakAndAwait(
            text = message,
            languageHint = settings.languageMode.bcp47Tag,
            selectedVoiceId = settings.selectedVoiceId,
            voicePitch = settings.voicePitch,
            speechRate = settings.speechRate
        )
        scheduleAutoMinimize(2600L)
    }

    private suspend fun executeSingleStep(
        context: Context,
        accService: OmAccessibilityService?,
        step: AutomationStep,
        settings: OmUserSettings
    ): Pair<Boolean, String> {
        if (step.stepType == AutomationStepType.AI_VOICE_CALL) {
            val contactHint = step.targetHints.firstOrNull().orEmpty().ifBlank { "Contact" }
            val resolved = OmCallAgentManager.resolveContact(context, contactHint)
            val result = OmCallAgentManager.startCallSession(
                context = context,
                contact = resolved,
                messageToDeliver = step.inputText,
                userDisplayName = settings.userDisplayName
            )
            _sessionState.update { it.copy(hasActiveCallSession = true) }
            return result
        }

        if (accService != null) {
            return accService.executeStep(step)
        }

        return when (step.stepType) {
            AutomationStepType.OPEN_APP -> {
                val ok = OmSystemActions.launchApp(context, step.packageName, step.targetHints)
                ok to if (ok) "Launched app" else "App not installed"
            }
            AutomationStepType.WAIT_MS -> {
                delay(step.waitMillis.coerceIn(200L, 4000L))
                true to "Waited ${step.waitMillis}ms"
            }
            AutomationStepType.DIAL_CALL -> {
                val target = step.inputText.ifBlank { step.targetHints.firstOrNull().orEmpty() }
                val resolved = OmCallAgentManager.resolveContact(context, target)
                val dialTarget = resolved.phoneNumber.ifBlank { target }
                val ok = OmSystemActions.dialNumber(context, dialTarget)
                ok to if (ok) "Opened dialer" else "Dialer failed"
            }
            AutomationStepType.WEB_SEARCH -> {
                val q = step.inputText.ifBlank { step.targetHints.firstOrNull().orEmpty() }
                val ok = OmSystemActions.openWebSearch(context, q)
                ok to if (ok) "Searching web" else "Search failed"
            }
            AutomationStepType.SET_TIMER -> {
                val sec = step.waitMillis.toInt().div(1000).coerceAtLeast(10)
                val ok = OmSystemActions.setTimer(context, sec, step.inputText)
                ok to if (ok) "Opening timer" else "Timer failed"
            }
            AutomationStepType.TOGGLE_FLASHLIGHT -> {
                val ok = OmSystemActions.toggleFlashlight(context, step.inputText)
                ok to if (ok) "Toggled flashlight" else "Flashlight unavailable"
            }
            AutomationStepType.OPEN_SETTINGS -> {
                val ok = OmSystemActions.openSettingsScreen(context, step.inputText)
                ok to if (ok) "Opened settings" else "Settings failed"
            }
            AutomationStepType.CONTROL_VOLUME -> OmSystemActions.adjustVolume(context, step.inputText)
            AutomationStepType.READ_NOTIFICATIONS -> true to OmSystemActions.readNotificationsSummary(context)
            else -> false to "Accessibility Service disabled — enable in Permissions"
        }
    }

    private fun requiresAccessibility(type: AutomationStepType): Boolean {
        return type in setOf(
            AutomationStepType.CLICK_TARGET,
            AutomationStepType.TYPE_TEXT,
            AutomationStepType.PRESS_SEND_OR_SEARCH,
            AutomationStepType.SCROLL_DOWN,
            AutomationStepType.SCROLL_UP,
            AutomationStepType.NAVIGATE_BACK,
            AutomationStepType.NAVIGATE_HOME
        )
    }

    private fun updateStepStatus(index: Int, status: StepExecutionStatus, detail: String) {
        _sessionState.update { state ->
            val updated = state.liveSteps.mapIndexed { idx, item ->
                if (idx == index) item.copy(status = status, detail = detail) else item
            }
            state.copy(liveSteps = updated)
        }
    }
}
