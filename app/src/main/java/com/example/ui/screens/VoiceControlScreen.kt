package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AssistantSessionState
import com.example.data.OmUserSettings
import com.example.data.WakeSensitivity
import com.example.ui.components.HudGlassCard
import com.example.ui.components.LiveVoiceWaveform
import com.example.ui.theme.CrimsonAlert
import kotlin.math.roundToInt

@Composable
fun VoiceControlScreen(
    sessionState: AssistantSessionState,
    settings: OmUserSettings,
    hasMicPermission: Boolean,
    onToggleWakeService: (Boolean) -> Unit,
    onFloatingOverlayChange: (Boolean) -> Unit,
    onConversationModeChange: (Boolean) -> Unit,
    onBargeInChange: (Boolean) -> Unit,
    onWakeSensitivityChange: (WakeSensitivity) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onTestBatayoActivation: () -> Unit,
    onPreviewFloatingPopup: () -> Unit,
    onEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "VOICE INTELLIGENCE",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Hey OM wake radar, Batayo activation, noise resistance, and conversation flow.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                HudGlassCard {
                    Text(
                        text = "LIVE VOICE ACTIVITY & WAVEFORM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LiveVoiceWaveform(
                        audioLevel = sessionState.audioLevel,
                        phase = sessionState.phase
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTestBatayoActivation,
                            enabled = hasMicPermission,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("test_batayo_voice_button")
                        ) {
                            Icon(Icons.Filled.RecordVoiceOver, contentDescription = null)
                            Text("  Activate (Batayo)")
                        }
                        OutlinedButton(
                            onClick = onEmergencyStop,
                            border = BorderStroke(1.dp, CrimsonAlert),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_emergency_stop_button")
                        ) {
                            Icon(Icons.Filled.StopCircle, contentDescription = null, tint = CrimsonAlert)
                            Text(" OM STOP", color = CrimsonAlert)
                        }
                    }
                    OutlinedButton(
                        onClick = onPreviewFloatingPopup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("preview_floating_card_button")
                    ) {
                        Text("Open Floating OM Card")
                    }
                }
            }

            item {
                HudGlassCard {
                    VoiceSwitchRow(
                        title = "Always-On \"Hey OM\" Background Wake",
                        subtitle = "Persistent microphone foreground service with notification controls",
                        checked = sessionState.isWakeServiceRunning,
                        testTag = "voice_wake_switch",
                        onCheckedChange = onToggleWakeService
                    )
                    VoiceSwitchRow(
                        title = "Floating Popup Over Any App",
                        subtitle = "Shows sleek dark OM card with Reply language switcher over YouTube & other apps",
                        checked = settings.floatingOverlayEnabled,
                        testTag = "floating_overlay_switch",
                        onCheckedChange = onFloatingOverlayChange
                    )
                    VoiceSwitchRow(
                        title = "Conversation Mode",
                        subtitle = "Automatically listen for follow-up questions after OM answers",
                        checked = settings.conversationModeEnabled,
                        testTag = "conversation_mode_switch",
                        onCheckedChange = onConversationModeChange
                    )
                    VoiceSwitchRow(
                        title = "Barge-In Interrupt",
                        subtitle = "Tap the OM core while speaking to interrupt mid-sentence",
                        checked = settings.bargeInEnabled,
                        testTag = "barge_in_switch",
                        onCheckedChange = onBargeInChange
                    )
                }
            }

            item {
                HudGlassCard {
                    Text(
                        text = "NOISE-RESISTANT WAKE SENSITIVITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    WakeSensitivity.entries.forEach { sens ->
                        FilterChip(
                            selected = settings.wakeSensitivity == sens,
                            onClick = { onWakeSensitivityChange(sens) },
                            label = {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(sens.label, style = MaterialTheme.typography.titleMedium)
                                    Text(sens.description, style = MaterialTheme.typography.bodyMedium)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("wake_sensitivity_${sens.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                HudGlassCard {
                    val pct = (settings.speechRate * 100).roundToInt()
                    Text(
                        text = "NATURAL VOICE SPEED • $pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = settings.speechRate,
                        onValueChange = onSpeechRateChange,
                        valueRange = 0.75f..1.45f,
                        modifier = Modifier.testTag("voice_speech_rate_slider")
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
