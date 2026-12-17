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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AssistantSessionState
import com.example.data.OmUserSettings
import com.example.data.WakeSensitivity
import com.example.ui.components.HudGlassCard
import com.example.ui.components.LiveVoiceWaveform
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.voice.OmVoiceCatalog
import com.example.voice.OmVoiceCategory
import com.example.voice.OmVoiceOption
import com.example.voice.ShakeSensitivity
import kotlin.math.roundToInt

@Composable
fun VoiceControlScreen(
    sessionState: AssistantSessionState,
    settings: OmUserSettings,
    availableVoices: List<OmVoiceOption>,
    hasMicPermission: Boolean,
    onToggleWakeService: (Boolean) -> Unit,
    onFloatingOverlayChange: (Boolean) -> Unit,
    onConversationModeChange: (Boolean) -> Unit,
    onBargeInChange: (Boolean) -> Unit,
    onNoiseGateChange: (Boolean) -> Unit,
    onWakeSensitivityChange: (WakeSensitivity) -> Unit,
    onVoiceSelected: (String) -> Unit,
    onPreviewVoice: (OmVoiceOption) -> Unit,
    onRefreshVoices: () -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onTestBatayoActivation: () -> Unit,
    onPreviewFloatingPopup: () -> Unit,
    onEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier,
    shakeHardwareAvailable: Boolean = true,
    onShakeEnabledChange: (Boolean) -> Unit = {},
    onShakeSensitivityChange: (ShakeSensitivity) -> Unit = {},
    hasElevenLabsKey: Boolean = false,
    onElevenLabsEnabledChange: (Boolean) -> Unit = {},
    onElevenLabsStreamingChange: (Boolean) -> Unit = {},
    onElevenLabsSttChange: (Boolean) -> Unit = {},
    onElevenLabsSpeedChange: (Float) -> Unit = {},
    onElevenLabsStabilityChange: (Float) -> Unit = {},
    onElevenLabsSimilarityChange: (Float) -> Unit = {},
    onSetElevenLabsAsMainVoice: (previewAfterSelect: Boolean) -> Unit = {},
    onOpenApiManager: () -> Unit = {}
) {
    var selectedCategory by remember { mutableStateOf(OmVoiceCategory.ALL) }
    var showAllVoices by remember { mutableStateOf(false) }

    val filteredVoices = remember(availableVoices, selectedCategory) {
        if (selectedCategory == OmVoiceCategory.ALL) {
            availableVoices
        } else {
            availableVoices.filter { it.category == selectedCategory }
        }
    }
    val visibleVoices = remember(filteredVoices, showAllVoices) {
        if (showAllVoices) filteredVoices else filteredVoices.take(8)
    }
    val activeVoice = remember(availableVoices, settings.selectedVoiceId) {
        OmVoiceCatalog.findOption(settings.selectedVoiceId, availableVoices)
    }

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
                .padding(horizontal = 16.dp)
                .testTag("voice_control_list"),
            contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "VOICE INTELLIGENCE",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Noise-gated Hey OM wake radar, natural Hindi/English Voice Studio, and conversation flow.",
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
                        title = "Noise-Gated Wake + Slow Cooldown",
                        subtitle = "Ignores quiet room sounds, skips partial wakes, and slows restarts so top green mic dot stops flashing",
                        checked = settings.noiseGateEnabled,
                        testTag = "noise_gate_switch",
                        onCheckedChange = onNoiseGateChange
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
                        text = "SHAKE ACTIVATION • BATTERY OPTIMIZED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    VoiceSwitchRow(
                        title = "Shake Phone to Open OM HUD",
                        subtitle = if (shakeHardwareAvailable) {
                            "Opens floating OM card on intentional double-shake (auto-pauses when screen turns off)"
                        } else {
                            "Accelerometer sensor unavailable on this device"
                        },
                        checked = settings.shakeEnabled,
                        testTag = "shake_activation_switch",
                        onCheckedChange = onShakeEnabledChange
                    )
                    ShakeSensitivity.entries.forEach { shakeSens ->
                        FilterChip(
                            selected = settings.shakeSensitivity == shakeSens,
                            onClick = { onShakeSensitivityChange(shakeSens) },
                            label = {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(shakeSens.label, style = MaterialTheme.typography.titleMedium)
                                    Text(shakeSens.description, style = MaterialTheme.typography.bodyMedium)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("shake_sensitivity_${shakeSens.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                HudGlassCard {
                    val isElevenMain = settings.selectedVoiceId.startsWith("elevenlabs:") && settings.elevenLabsEnabled
                    Text(
                        text = "ELEVENLABS HINDI STREAMING & SCRIBE STT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = when {
                            isElevenMain && hasElevenLabsKey ->
                                "MAIN VOICE ACTIVE • Voice ${settings.elevenLabsVoiceId} (${settings.elevenLabsLanguageCode}) • Scribe ${settings.elevenLabsSttModel}"
                            hasElevenLabsKey ->
                                "ElevenLabs Key Ready • Tap Set as Main Voice to activate ${settings.elevenLabsVoiceId}"
                            else ->
                                "Main Voice Preset: ${settings.elevenLabsVoiceId} • Offline Hindi TTS fallback active until ElevenLabs key is added"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isElevenMain && hasElevenLabsKey) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("elevenlabs_studio_status_text")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSetElevenLabsAsMainVoice(false) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("set_elevenlabs_main_voice_button")
                        ) {
                            Text(if (isElevenMain) "Main Voice Active ✓" else "Set as Main Voice")
                        }
                        OutlinedButton(
                            onClick = { onSetElevenLabsAsMainVoice(true) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("test_elevenlabs_voice_button")
                        ) {
                            Text("Test Voice")
                        }
                    }

                    if (!hasElevenLabsKey) {
                        OutlinedButton(
                            onClick = onOpenApiManager,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("open_api_manager_for_elevenlabs_button")
                        ) {
                            Text("Paste ElevenLabs Key in API Manager")
                        }
                    }

                    VoiceSwitchRow(
                        title = "ElevenLabs Natural Hindi Voice",
                        subtitle = "Streams ultra-natural Hindi & Hinglish audio with automatic Android TTS fallback",
                        checked = settings.elevenLabsEnabled,
                        testTag = "elevenlabs_tts_switch",
                        onCheckedChange = onElevenLabsEnabledChange
                    )
                    VoiceSwitchRow(
                        title = "Low-Latency Streaming Playback",
                        subtitle = "Streams PCM chunks via Android AudioTrack with instant barge-in interrupt",
                        checked = settings.elevenLabsStreamingEnabled,
                        testTag = "elevenlabs_streaming_switch",
                        onCheckedChange = onElevenLabsStreamingChange
                    )
                    VoiceSwitchRow(
                        title = "ElevenLabs Scribe Live STT (${settings.elevenLabsSttModel})",
                        subtitle = "Real-time Hindi + Hinglish recognition with background noise filtering",
                        checked = settings.elevenLabsSttEnabled,
                        testTag = "elevenlabs_stt_switch",
                        onCheckedChange = onElevenLabsSttChange
                    )

                    val elSpeed = String.format(java.util.Locale.US, "%.2f", settings.elevenLabsSpeed)
                    Text("SPEED • $elSpeed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = settings.elevenLabsSpeed,
                        onValueChange = onElevenLabsSpeedChange,
                        valueRange = 0.70f..1.20f,
                        modifier = Modifier.testTag("elevenlabs_speed_slider")
                    )

                    val elStab = String.format(java.util.Locale.US, "%.2f", settings.elevenLabsStability)
                    Text("STABILITY • $elStab", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = settings.elevenLabsStability,
                        onValueChange = onElevenLabsStabilityChange,
                        valueRange = 0.0f..1.0f,
                        modifier = Modifier.testTag("elevenlabs_stability_slider")
                    )

                    val elSim = String.format(java.util.Locale.US, "%.2f", settings.elevenLabsSimilarity)
                    Text("SIMILARITY • $elSim", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = settings.elevenLabsSimilarity,
                        onValueChange = onElevenLabsSimilarityChange,
                        valueRange = 0.0f..1.0f,
                        modifier = Modifier.testTag("elevenlabs_similarity_slider")
                    )
                }
            }

            item {
                HudGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VOICE STUDIO • HINDI + ENGLISH",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Active: ${activeVoice.displayName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldPulse,
                                modifier = Modifier.testTag("active_voice_banner")
                            )
                            Text(
                                text = "Uses this single selected voice for both Hindi & English (${availableVoices.size} voices ready)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onRefreshVoices,
                            modifier = Modifier.testTag("refresh_voices_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh device voices",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("voice_category_filter_row")
                    ) {
                        items(OmVoiceCategory.entries) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.label) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_cat_${category.name.lowercase()}")
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleVoices.forEach { option ->
                            val isSelected = settings.selectedVoiceId == option.id
                            VoiceOptionCard(
                                option = option,
                                isSelected = isSelected,
                                onSelect = { onVoiceSelected(option.id) },
                                onPreview = { onPreviewVoice(option) }
                            )
                        }
                    }

                    if (filteredVoices.size > 8) {
                        TextButton(
                            onClick = { showAllVoices = !showAllVoices },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("toggle_all_voices_button")
                        ) {
                            Text(
                                text = if (showAllVoices) {
                                    "Show fewer voices"
                                } else {
                                    "Show all ${filteredVoices.size} voices (${filteredVoices.size - visibleVoices.size} more)"
                                }
                            )
                        }
                    }
                }
            }

            item {
                HudGlassCard {
                    val pitchPct = (settings.voicePitch * 100).roundToInt()
                    Text(
                        text = "VOICE PITCH • $pitchPct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = settings.voicePitch,
                        onValueChange = onVoicePitchChange,
                        valueRange = 0.80f..1.25f,
                        modifier = Modifier.testTag("voice_pitch_slider")
                    )

                    val ratePct = (settings.speechRate * 100).roundToInt()
                    Text(
                        text = "NATURAL VOICE SPEED • $ratePct%",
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
        }
    }
}

@Composable
private fun VoiceOptionCard(
    option: OmVoiceOption,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    Surface(
        onClick = onSelect,
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("voice_option_${option.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.GraphicEq,
                contentDescription = if (isSelected) "Selected voice" else null,
                tint = if (isSelected) EmeraldPulse else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${option.category.label} • ${option.subtitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onPreview,
                modifier = Modifier.testTag("preview_voice_${option.id}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Test ${option.displayName}",
                    tint = MaterialTheme.colorScheme.primary
                )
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
