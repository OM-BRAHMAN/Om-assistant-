package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AssistantSessionState
import com.example.data.OmUserSettings
import com.example.ui.OmRoute
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudNavActionRow

@Composable
fun AiBrainScreen(
    sessionState: AssistantSessionState,
    settings: OmUserSettings,
    hasCustomApiKey: Boolean,
    memoryCount: Int,
    aliasCount: Int,
    historyCount: Int,
    onAutoRetryChange: (Boolean) -> Unit,
    onSpeakProgressChange: (Boolean) -> Unit,
    onSaveCustomPersona: (String) -> Unit,
    onClearContext: () -> Unit,
    onNavigate: (OmRoute) -> Unit,
    modifier: Modifier = Modifier,
    callHistoryCount: Int = 0
) {
    var personaDraft by remember(settings.customSystemPersona) {
        mutableStateOf(settings.customSystemPersona)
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
                .testTag("ai_brain_list"),
            contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "OM AI BRAIN",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Multi-step reasoning, self-healing screen recovery, context memory, and API engine routing.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                HudGlassCard {
                    Text(
                        text = "ACTIVE ENGINE • ${sessionState.activeAiEngineLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Context Window: ${sessionState.conversationTurnCount} recent turns",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = onClearContext,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_conversation_context_button")
                    ) {
                        Text("Reset Conversation Context")
                    }
                }
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Key,
                    title = "API Manager",
                    subtitle = if (hasCustomApiKey) "Personal Gemini API key stored in Keystore" else "Configure your own Gemini API key or model",
                    badgeText = if (hasCustomApiKey) "CUSTOM" else "FIREBASE",
                    testTag = "open_api_manager_card",
                    onClick = { onNavigate(OmRoute.API_MANAGER) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Psychology,
                    title = "Personal Memory & Shortcuts",
                    subtitle = "Facts, preferences, and custom voice triggers",
                    badgeText = "$memoryCount FACTS",
                    testTag = "open_memory_card",
                    onClick = { onNavigate(OmRoute.MEMORY) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Contacts,
                    title = "Contact Aliases",
                    subtitle = "Map Brother, Mom, Boss to exact contacts",
                    badgeText = "$aliasCount ALIASES",
                    testTag = "open_aliases_card",
                    onClick = { onNavigate(OmRoute.CONTACT_ALIASES) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.History,
                    title = "Command History",
                    subtitle = "Inspect past tasks, spoken outputs, and replay",
                    badgeText = "$historyCount LOGS",
                    testTag = "open_history_card",
                    onClick = { onNavigate(OmRoute.COMMAND_HISTORY) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Call,
                    title = "AI Calling Agent & Transcripts",
                    subtitle = "Place AI-assisted calls, live STT replies & post-call summaries",
                    badgeText = "$callHistoryCount CALLS",
                    testTag = "open_call_agent_card",
                    onClick = { onNavigate(OmRoute.CALL_AGENT) }
                )
            }

            item {
                HudGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Detect & Recover Failed Steps", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Inspects visible screen elements and replans safely on unexpected screens",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoRetryFailedSteps,
                            onCheckedChange = onAutoRetryChange,
                            modifier = Modifier.testTag("auto_retry_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Speak Task Progress", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Explains what OM is doing by voice during multi-step tasks",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.speakStepProgress,
                            onCheckedChange = onSpeakProgressChange,
                            modifier = Modifier.testTag("speak_progress_switch")
                        )
                    }
                }
            }

            item {
                HudGlassCard {
                    Text(
                        text = "CUSTOM JARVIS PERSONA INSTRUCTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = personaDraft,
                        onValueChange = { personaDraft = it },
                        placeholder = { Text("e.g., Address me as Boss OM and keep answers ultra-concise.") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_persona_input")
                    )
                    Button(
                        onClick = { onSaveCustomPersona(personaDraft) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("save_persona_button")
                    ) {
                        Text("Save Persona")
                    }
                }
            }
        }
    }
}
