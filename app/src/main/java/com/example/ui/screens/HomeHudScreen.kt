package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AssistantPhase
import com.example.ai.AssistantSessionState
import com.example.ai.LiveExecutionStep
import com.example.ai.PendingConfirmation
import com.example.ai.StepExecutionStatus
import com.example.call.CallAgentSessionState
import com.example.data.OmLanguageMode
import com.example.ui.components.HudGlassCard
import com.example.ui.components.JarvisOrbCanvas
import com.example.ui.components.LiveVoiceWaveform
import com.example.ui.theme.BatayoGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse

private val JarvisQuickCommands = listOf(
    "Papa ji ko phone karo aur batao ki main abhi bahar hoon aur ghar nahi aa paunga",
    "Open YouTube and search Mr. Beast",
    "Open WhatsApp, find Brother and prepare a message saying HI",
    "Open Instagram and search Mr Beast and play latest video and comment Nice video",
    "Mere notifications padho",
    "Flashlight on karo",
    "Jarvis, ek smart coding tip Hinglish me batao"
)

@Composable
fun HomeHudScreen(
    sessionState: AssistantSessionState,
    languageMode: OmLanguageMode,
    hasMicPermission: Boolean,
    lowRamMode: Boolean,
    commandInput: String,
    onCommandInputChange: (String) -> Unit,
    onSubmitTypedCommand: () -> Unit,
    onPresetSelected: (String) -> Unit,
    onOrbClick: () -> Unit,
    onToggleWakeService: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onEmergencyStop: () -> Unit,
    onConfirmSensitive: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    callState: CallAgentSessionState = CallAgentSessionState(),
    onOpenCallAgent: () -> Unit = {}
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = 10.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    HudTopTelemetryStrip(
                        sessionState = sessionState,
                        languageMode = languageMode,
                        hasMicPermission = hasMicPermission,
                        onToggleWakeService = onToggleWakeService,
                        onOpenPermissions = onOpenPermissions
                    )
                }

                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        JarvisOrbCanvas(
                            phase = sessionState.phase,
                            audioLevel = sessionState.audioLevel,
                            onClick = onOrbClick,
                            orbSize = 212.dp,
                            lowRamMode = lowRamMode
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        LiveVoiceWaveform(
                            audioLevel = sessionState.audioLevel,
                            phase = sessionState.phase,
                            modifier = Modifier.widthIn(max = 280.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        HudPhaseStrip(
                            sessionState = sessionState,
                            onEmergencyStop = onEmergencyStop
                        )
                    }
                }

                // Active AI Call Agent Quick Banner
                if (callState.isActive) {
                    item {
                        Surface(
                            onClick = onOpenCallAgent,
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, EmeraldPulse),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("home_active_call_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, tint = EmeraldPulse)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI CALLING AGENT • ${callState.contactName.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPulse
                                    )
                                    Text(
                                        text = "${callState.callStatus.label} — Tap to open Call HUD",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Sensitive Action Confirmation Gate
                sessionState.pendingConfirmation?.let { pending ->
                    item {
                        SensitiveConfirmationBanner(
                            pending = pending,
                            onConfirm = { onConfirmSensitive(true) },
                            onCancel = { onConfirmSensitive(false) }
                        )
                    }
                }

                item {
                    HudGlassCard(
                        borderColor = if (sessionState.errorMessage != null) {
                            CrimsonAlert.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "OM • ${sessionState.activeAiEngineLabel.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (sessionState.conversationTurnCount > 0) {
                                Text(
                                    text = "CTX ${sessionState.conversationTurnCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPulse
                                )
                            }
                        }

                        if (sessionState.liveTranscript.isNotBlank()) {
                            Text(
                                text = "YOU: \"${sessionState.liveTranscript}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = sessionState.spokenOutput,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        sessionState.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonAlert
                            )
                        }
                    }
                }

                if (sessionState.liveSteps.isNotEmpty()) {
                    item {
                        RealTimeTimelineCard(
                            intentSummary = sessionState.intentSummary,
                            steps = sessionState.liveSteps
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "QUICK JARVIS COMMANDS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(JarvisQuickCommands) { preset ->
                                AssistChip(
                                    onClick = { onPresetSelected(preset) },
                                    label = {
                                        Text(
                                            text = preset,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        leadingIconContentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .widthIn(max = 270.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("preset_command_chip")
                                )
                            }
                        }
                    }
                }
            }

            CommandInputBar(
                value = commandInput,
                onValueChange = onCommandInputChange,
                onSend = onSubmitTypedCommand,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun HudTopTelemetryStrip(
    sessionState: AssistantSessionState,
    languageMode: OmLanguageMode,
    hasMicPermission: Boolean,
    onToggleWakeService: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = { onToggleWakeService(!sessionState.isWakeServiceRunning) },
            shape = MaterialTheme.shapes.small,
            color = if (sessionState.isWakeServiceRunning) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            border = BorderStroke(
                1.dp,
                if (sessionState.isWakeServiceRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("wake_status_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (sessionState.isWakeServiceRunning && hasMicPermission) {
                        Icons.Filled.Mic
                    } else {
                        Icons.Filled.MicOff
                    },
                    contentDescription = "Hey Om wake service toggle",
                    tint = if (sessionState.isWakeServiceRunning) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (sessionState.isWakeServiceRunning) "HEY OM: ON" else "HEY OM: OFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (sessionState.isWakeServiceRunning) "Radar active" else "Tap to arm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Surface(
            onClick = onOpenPermissions,
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                1.dp,
                if (sessionState.isAccessibilityConnected) {
                    EmeraldPulse.copy(alpha = 0.65f)
                } else {
                    BatayoGold.copy(alpha = 0.7f)
                }
            ),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("accessibility_status_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.TouchApp,
                    contentDescription = "Permissions and automation readiness",
                    tint = if (sessionState.isAccessibilityConnected) EmeraldPulse else BatayoGold,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (sessionState.isAccessibilityConnected) "AUTO: READY" else "AUTO: SETUP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Reply: ${languageMode.shortBadge}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HudPhaseStrip(
    sessionState: AssistantSessionState,
    onEmergencyStop: () -> Unit
) {
    val isBusy = sessionState.phase == AssistantPhase.THINKING ||
        sessionState.phase == AssistantPhase.EXECUTING_ACTIONS ||
        sessionState.phase == AssistantPhase.LISTENING_COMMAND ||
        sessionState.phase == AssistantPhase.GREETING_BATAYO ||
        sessionState.phase == AssistantPhase.AWAITING_CONFIRMATION ||
        sessionState.phase == AssistantPhase.SPEAKING_RESULT

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.GraphicEq,
            contentDescription = null,
            tint = when (sessionState.phase) {
                AssistantPhase.GREETING_BATAYO, AssistantPhase.AWAITING_CONFIRMATION -> BatayoGold
                AssistantPhase.EXECUTING_ACTIONS -> EmeraldPulse
                AssistantPhase.ERROR -> CrimsonAlert
                else -> MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = when (sessionState.phase) {
                AssistantPhase.IDLE -> "STANDBY • TAP CORE OR ARM HEY OM"
                AssistantPhase.WAKE_LISTENING -> "RADAR ARMED • SAY \"HEY OM\""
                AssistantPhase.WAKE_DETECTED -> "WAKE DETECTED"
                AssistantPhase.GREETING_BATAYO -> "OM: \"BATAYO\""
                AssistantPhase.LISTENING_COMMAND -> "LISTENING TO COMMAND..."
                AssistantPhase.THINKING -> "OM AI BRAIN PLANNING..."
                AssistantPhase.EXECUTING_ACTIONS -> "AUTONOMOUS ENGINE RUNNING"
                AssistantPhase.AWAITING_CONFIRMATION -> "CONFIRMATION REQUIRED"
                AssistantPhase.SPEAKING_RESULT -> "SPEAKING RESPONSE"
                AssistantPhase.ERROR -> "ATTENTION REQUIRED"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )

        AnimatedVisibility(visible = isBusy) {
            Surface(
                onClick = onEmergencyStop,
                shape = CircleShape,
                color = CrimsonAlert.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, CrimsonAlert),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("emergency_stop_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.StopCircle,
                        contentDescription = "Emergency OM STOP",
                        tint = CrimsonAlert,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "OM STOP",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonAlert
                    )
                }
            }
        }
    }
}

@Composable
private fun SensitiveConfirmationBanner(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    HudGlassCard(
        borderColor = BatayoGold,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.testTag("sensitive_confirmation_card")
    ) {
        Text(
            text = "CONFIRMATION REQUIRED BEFORE EXECUTION",
            style = MaterialTheme.typography.labelSmall,
            color = BatayoGold
        )
        Text(
            text = pending.spokenPrompt,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Action: ${pending.actionDescription}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPulse, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_sensitive_action_button")
            ) {
                Text("Confirm & Send")
            }
            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, CrimsonAlert),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("cancel_sensitive_action_button")
            ) {
                Text("Cancel", color = CrimsonAlert)
            }
        }
    }
}

@Composable
private fun RealTimeTimelineCard(
    intentSummary: String,
    steps: List<LiveExecutionStep>
) {
    HudGlassCard(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("execution_pipeline_card")
    ) {
        Text(
            text = "TASK TIMELINE • ${intentSummary.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        steps.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (item.status) {
                    StepExecutionStatus.PENDING -> {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .background(MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                    StepExecutionStatus.RUNNING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    StepExecutionStatus.AWAITING_CONFIRMATION -> {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = "Awaiting confirmation",
                            tint = BatayoGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    StepExecutionStatus.SUCCEEDED -> {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Step succeeded",
                            tint = EmeraldPulse,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    StepExecutionStatus.FAILED -> {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Step failed",
                            tint = CrimsonAlert,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.index}. ${item.step.description}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.detail.isNotBlank()) {
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.command_input_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .weight(1f)
                .testTag("command_text_input")
        )

        IconButton(
            onClick = onSend,
            enabled = value.isNotBlank(),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .size(52.dp)
                .minimumInteractiveComponentSize()
                .testTag("send_command_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.send_command_cd)
            )
        }
    }
}
