package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AssistantPhase
import com.example.ai.AssistantSessionState
import com.example.data.OmLanguageMode
import com.example.ui.theme.BatayoGold
import com.example.ui.theme.CarbonNavy
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudPanel
import com.example.ui.theme.HudPanelElevated
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
fun OmFloatingPopupCard(
    sessionState: AssistantSessionState,
    languageMode: OmLanguageMode,
    lowRamMode: Boolean,
    onSelectLanguage: (OmLanguageMode) -> Unit,
    onMicClick: () -> Unit,
    onStopClick: () -> Unit,
    onDismissClick: () -> Unit,
    onSubmitTypedCommand: (String) -> Unit,
    onConfirmSensitive: (Boolean) -> Unit,
    onInputFocusChanged: (Boolean) -> Unit = {},
    onInteractionStarted: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showLanguagePicker by remember { mutableStateOf(false) }
    var draftCommand by remember { mutableStateOf("") }

    val statusColor by animateColorAsState(
        targetValue = when (sessionState.phase) {
            AssistantPhase.LISTENING_COMMAND, AssistantPhase.WAKE_DETECTED -> EmeraldPulse
            AssistantPhase.GREETING_BATAYO, AssistantPhase.AWAITING_CONFIRMATION -> BatayoGold
            AssistantPhase.ERROR -> CrimsonAlert
            AssistantPhase.THINKING, AssistantPhase.EXECUTING_ACTIONS, AssistantPhase.SPEAKING_RESULT -> ElectricCyan
            else -> EmeraldPulse
        },
        label = "overlayStatusColor"
    )

    val statusText = when (sessionState.phase) {
        AssistantPhase.GREETING_BATAYO -> "Batayo..."
        AssistantPhase.WAKE_DETECTED, AssistantPhase.LISTENING_COMMAND -> "Listening"
        AssistantPhase.THINKING -> "Thinking..."
        AssistantPhase.EXECUTING_ACTIONS -> sessionState.activeStepLabel.ifBlank { "Executing..." }
        AssistantPhase.AWAITING_CONFIRMATION -> "Confirm action"
        AssistantPhase.SPEAKING_RESULT -> "Speaking"
        AssistantPhase.ERROR -> "Attention"
        else -> "Ready"
    }

    val pulseTransition = rememberInfiniteTransition(label = "dotPulse")
    val dotScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (lowRamMode) 1100 else 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotScale"
    )

    val spokenOrQuery = sessionState.liveTranscript.ifBlank { sessionState.lastCommand }
    val isBusy = sessionState.phase in setOf(
        AssistantPhase.THINKING,
        AssistantPhase.EXECUTING_ACTIONS,
        AssistantPhase.SPEAKING_RESULT,
        AssistantPhase.GREETING_BATAYO
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .testTag("floating_om_popup_card"),
            shape = RoundedCornerShape(26.dp),
            color = HudPanel.copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, ElectricCyan.copy(alpha = 0.36f)),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ElectricCyan.copy(alpha = 0.08f),
                                Color.Transparent,
                                CarbonNavy.copy(alpha = 0.55f)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Row: Status Dot + Status Text | Reply: Language Pill + Dismiss
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .scale(if (isBusy || sessionState.phase == AssistantPhase.LISTENING_COMMAND) dotScale else 1f)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = {
                                onInteractionStarted()
                                showLanguagePicker = !showLanguagePicker
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = HudPanelElevated,
                            border = BorderStroke(
                                1.dp,
                                if (showLanguagePicker) ElectricCyan else ElectricCyan.copy(alpha = 0.32f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("overlay_reply_language_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = "Reply language",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Reply: ${languageMode.shortBadge}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = IceWhite
                                )
                                Icon(
                                    imageVector = Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismissClick,
                            modifier = Modifier.testTag("overlay_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Minimize Om popup",
                                tint = MutedSteel,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Multi-Language Quick Switcher Strip
                AnimatedVisibility(
                    visible = showLanguagePicker,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("overlay_language_picker_row")
                    ) {
                        items(OmLanguageMode.entries) { mode ->
                            val selected = mode == languageMode
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onSelectLanguage(mode)
                                    showLanguagePicker = false
                                },
                                label = {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricCyan,
                                    selectedLeadingIconColor = ElectricCyan,
                                    containerColor = HudPanelElevated,
                                    labelColor = IceWhite
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = HudOutline,
                                    selectedBorderColor = ElectricCyan
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("overlay_lang_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                // Live Audio Waveform when listening / speaking / thinking
                if (!lowRamMode && (
                        sessionState.phase == AssistantPhase.LISTENING_COMMAND ||
                            sessionState.phase == AssistantPhase.GREETING_BATAYO ||
                            sessionState.phase == AssistantPhase.SPEAKING_RESULT ||
                            sessionState.phase == AssistantPhase.THINKING
                        )
                ) {
                    LiveVoiceWaveform(
                        audioLevel = sessionState.audioLevel,
                        phase = sessionState.phase,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                    )
                }

                // "You said" Dark Bubble (modeled directly on reference video)
                if (spokenOrQuery.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HudPanelElevated,
                        border = BorderStroke(1.dp, HudOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "You said",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = spokenOrQuery,
                                style = MaterialTheme.typography.bodyLarge,
                                color = IceWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Assistant Reply / Live Step Telemetry
                val replyLine = when {
                    sessionState.errorMessage != null -> sessionState.errorMessage
                    sessionState.phase == AssistantPhase.EXECUTING_ACTIONS && sessionState.activeStepLabel.isNotBlank() ->
                        sessionState.activeStepLabel
                    else -> sessionState.spokenOutput
                }
                if (replyLine.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = replyLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (sessionState.errorMessage != null) CrimsonAlert else IceWhite.copy(alpha = 0.9f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Confirmation Gate inside Floating Card
                sessionState.pendingConfirmation?.let { pending ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BatayoGold.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, BatayoGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = pending.spokenPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onConfirmSensitive(true) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPulse,
                                        contentColor = Color.Black
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("overlay_confirm_action_button")
                                ) {
                                    Text("Confirm")
                                }
                                OutlinedButton(
                                    onClick = { onConfirmSensitive(false) },
                                    border = BorderStroke(1.dp, CrimsonAlert),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("overlay_cancel_action_button")
                                ) {
                                    Text("Cancel", color = CrimsonAlert)
                                }
                            }
                        }
                    }
                }

                // Bottom Input + Glowing Mic Capsule Bar
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = HudPanelElevated,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (draftCommand.isEmpty()) {
                                Text(
                                    text = if (sessionState.phase == AssistantPhase.LISTENING_COMMAND) {
                                        "Listening..."
                                    } else {
                                        "Ask Om..."
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MutedSteel
                                )
                            }
                            BasicTextField(
                                value = draftCommand,
                                onValueChange = {
                                    onInteractionStarted()
                                    draftCommand = it
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 15.sp,
                                    color = IceWhite
                                ),
                                cursorBrush = SolidColor(ElectricCyan),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val clean = draftCommand.trim()
                                        if (clean.isNotEmpty()) {
                                            draftCommand = ""
                                            onInputFocusChanged(false)
                                            onSubmitTypedCommand(clean)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            onInteractionStarted()
                                        }
                                        onInputFocusChanged(focusState.isFocused)
                                    }
                                    .testTag("overlay_command_input")
                            )
                        }

                        if (draftCommand.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val clean = draftCommand.trim()
                                    if (clean.isNotEmpty()) {
                                        draftCommand = ""
                                        onInputFocusChanged(false)
                                        onSubmitTypedCommand(clean)
                                    }
                                },
                                modifier = Modifier.testTag("overlay_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send command",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        if (isBusy) {
                            IconButton(
                                onClick = onStopClick,
                                modifier = Modifier.testTag("overlay_stop_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "OM STOP",
                                    tint = CrimsonAlert,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                onInteractionStarted()
                                onMicClick()
                            },
                            shape = CircleShape,
                            color = if (sessionState.phase == AssistantPhase.LISTENING_COMMAND) {
                                EmeraldPulse
                            } else {
                                ElectricCyan
                            },
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("overlay_mic_button")
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "Speak to Om",
                                    tint = Color.Black,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
