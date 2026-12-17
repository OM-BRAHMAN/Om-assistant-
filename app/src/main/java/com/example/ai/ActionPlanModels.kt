package com.example.ai

enum class AssistantPhase {
    IDLE,
    WAKE_LISTENING,
    WAKE_DETECTED,
    GREETING_BATAYO,
    LISTENING_COMMAND,
    THINKING,
    EXECUTING_ACTIONS,
    AWAITING_CONFIRMATION,
    SPEAKING_RESULT,
    ERROR
}

enum class AutomationStepType {
    OPEN_APP,
    WAIT_MS,
    CLICK_TARGET,
    TYPE_TEXT,
    PRESS_SEND_OR_SEARCH,
    SCROLL_DOWN,
    SCROLL_UP,
    NAVIGATE_BACK,
    NAVIGATE_HOME,
    DIAL_CALL,
    AI_VOICE_CALL,
    WEB_SEARCH,
    SET_TIMER,
    TOGGLE_FLASHLIGHT,
    OPEN_SETTINGS,
    CONTROL_VOLUME,
    READ_NOTIFICATIONS
}

enum class StepExecutionStatus {
    PENDING,
    RUNNING,
    AWAITING_CONFIRMATION,
    SUCCEEDED,
    FAILED
}

data class AutomationStep(
    val stepType: AutomationStepType,
    val description: String,
    val packageName: String = "",
    val targetHints: List<String> = emptyList(),
    val inputText: String = "",
    val waitMillis: Long = 1000L,
    val optional: Boolean = false,
    val requiresConfirmation: Boolean = false,
    val confirmationPrompt: String = ""
)

data class LiveExecutionStep(
    val index: Int,
    val step: AutomationStep,
    val status: StepExecutionStatus = StepExecutionStatus.PENDING,
    val detail: String = ""
)

data class PendingConfirmation(
    val stepIndex: Int,
    val actionDescription: String,
    val spokenPrompt: String
)

data class ActionPlan(
    val intentSummary: String,
    val spokenReply: String,
    val replyLanguage: String,
    val steps: List<AutomationStep>,
    val learnedMemoryTitle: String = "",
    val learnedMemoryDetail: String = ""
)

data class ChatContextTurn(
    val userText: String,
    val assistantReply: String
)

data class AssistantSessionState(
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val isWakeServiceRunning: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val isNotificationListenerConnected: Boolean = false,
    val isOverlayVisible: Boolean = false,
    val hasActiveCallSession: Boolean = false,
    val isDeviceLocked: Boolean = false,
    val audioLevel: Float = 0f,
    val liveTranscript: String = "",
    val lastCommand: String = "",
    val spokenOutput: String = "Say \"Hey Om\" anytime. Ready when you are.",
    val intentSummary: String = "",
    val activeStepLabel: String = "",
    val liveSteps: List<LiveExecutionStep> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val activeAiEngineLabel: String = "Firebase AI Logic",
    val conversationTurnCount: Int = 0,
    val errorMessage: String? = null
)
