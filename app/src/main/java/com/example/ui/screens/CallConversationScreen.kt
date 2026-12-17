package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.ai.AssistantPhase
import com.example.call.CallAgentSessionState
import com.example.call.OmCallStatus
import com.example.data.CallTranscriptEntity
import com.example.data.ContactAliasEntity
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.components.LiveVoiceWaveform
import com.example.ui.theme.BatayoGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallConversationScreen(
    callState: CallAgentSessionState,
    userDisplayName: String,
    aliases: List<ContactAliasEntity>,
    callTranscripts: List<CallTranscriptEntity>,
    hasCallPermission: Boolean,
    hasContactsPermission: Boolean,
    hasPhoneStatePermission: Boolean,
    hasMicPermission: Boolean,
    onRequestCallPermissions: () -> Unit,
    onStartQuickCall: (contactQuery: String, message: String) -> Unit,
    onSpeakIntro: () -> Unit,
    onConfirmRecipientAndDeliver: () -> Unit,
    onToggleSpeakerphone: (Boolean) -> Unit,
    onStartListeningReply: () -> Unit,
    onStopListeningReply: () -> Unit,
    onFinishAndSummarize: () -> Unit,
    onDeleteTranscript: (CallTranscriptEntity) -> Unit,
    onClearAllTranscripts: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var contactInput by remember { mutableStateOf("") }
    var messageInput by remember {
        mutableStateOf("Main abhi bahar hoon aur ghar nahi aa paunga.")
    }

    val allCallPermsReady = hasCallPermission && hasContactsPermission && hasPhoneStatePermission && hasMicPermission
    val dateFmt = remember { SimpleDateFormat("dd MMM • hh:mm a", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HudSubScreenHeader(
            title = "AI Calling Agent",
            subtitle = "Transparent Voice Relay, Live STT Transcripts & Post-Call Summary",
            onBack = onBack,
            modifier = Modifier.widthIn(max = 680.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
                .testTag("call_conversation_list"),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Permission & Recording Disclosure Card (Module 4 + Module 5)
            item {
                HudGlassCard(
                    borderColor = if (allCallPermsReady) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    } else {
                        BatayoGold.copy(alpha = 0.75f)
                    },
                    modifier = Modifier.testTag("call_disclosure_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "AI CALL & RECORDING DISCLOSURE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = callState.disclosureText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            append("Call: ${if (hasCallPermission) "Ready" else "Needed"} • ")
                            append("Contacts: ${if (hasContactsPermission) "Ready" else "Needed"} • ")
                            append("Phone State: ${if (hasPhoneStatePermission) "Ready" else "Needed"} • ")
                            append("Mic STT: ${if (hasMicPermission) "Ready" else "Needed"}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (allCallPermsReady) EmeraldPulse else BatayoGold,
                        modifier = Modifier.testTag("call_permissions_status_text")
                    )
                    if (!allCallPermsReady) {
                        Button(
                            onClick = onRequestCallPermissions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("grant_call_permissions_button")
                        ) {
                            Text("Grant Call, Contacts & Mic Permissions")
                        }
                    }
                }
            }

            // Active Real-Time Call Conversation Interface (Module 4)
            if (callState.isActive || callState.callStatus != OmCallStatus.IDLE) {
                item {
                    HudGlassCard(
                        borderColor = when (callState.callStatus) {
                            OmCallStatus.AI_SPEAKING, OmCallStatus.LISTENING_TRANSCRIPT -> EmeraldPulse
                            OmCallStatus.ERROR -> CrimsonAlert
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.testTag("active_call_hud_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = callState.contactName.ifBlank { "Contact" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("call_contact_name_text")
                                )
                                Text(
                                    text = buildString {
                                        if (callState.phoneNumber.isNotBlank()) append(callState.phoneNumber)
                                        if (callState.contactSource.isNotBlank()) append(" • ${callState.contactSource}")
                                    }.ifBlank { "Number pending" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Text(
                                    text = callState.callStatus.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("call_status_badge")
                                )
                            }
                        }

                        // AI Speaking Indicator + Animated Voice Waveform
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (callState.isAiSpeaking) {
                                    Icons.Filled.RecordVoiceOver
                                } else {
                                    Icons.Filled.GraphicEq
                                },
                                contentDescription = null,
                                tint = if (callState.isAiSpeaking) {
                                    EmeraldPulse
                                } else if (callState.isListeningTranscript) {
                                    BatayoGold
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            Text(
                                text = when {
                                    callState.isAiSpeaking -> "AI Speaking Indicator: ON"
                                    callState.isListeningTranscript -> "Live STT Listening..."
                                    else -> callState.statusDetail
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val waveformPhase = when {
                            callState.isAiSpeaking -> AssistantPhase.SPEAKING_RESULT
                            callState.isListeningTranscript -> AssistantPhase.LISTENING_COMMAND
                            else -> AssistantPhase.IDLE
                        }
                        LiveVoiceWaveform(
                            audioLevel = if (callState.isAiSpeaking) 0.72f else callState.audioLevel,
                            phase = waveformPhase
                        )

                        // Speakerphone Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Speakerphone Relay", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Turn on when call connects so recipient hears OM & STT captures replies",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = callState.isSpeakerphoneEnabled,
                                onCheckedChange = onToggleSpeakerphone,
                                modifier = Modifier.testTag("call_speakerphone_switch")
                            )
                        }

                        // Step Workflow Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSpeakIntro,
                                enabled = !callState.isAiSpeaking,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_speak_intro_button")
                            ) {
                                Text("1. AI Intro & Identity", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = onConfirmRecipientAndDeliver,
                                enabled = !callState.isAiSpeaking,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPulse,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_confirm_deliver_button")
                            ) {
                                Text("2. Deliver Message", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (callState.isListeningTranscript) {
                                        onStopListeningReply()
                                    } else {
                                        onStartListeningReply()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_listen_reply_button")
                            ) {
                                Icon(
                                    imageVector = if (callState.isListeningTranscript) {
                                        Icons.Filled.StopCircle
                                    } else {
                                        Icons.Filled.Mic
                                    },
                                    contentDescription = null
                                )
                                Text(
                                    if (callState.isListeningTranscript) " Stop STT" else " 3. Listen Reply",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onFinishAndSummarize,
                                border = BorderStroke(1.dp, CrimsonAlert),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_finish_summarize_button")
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = null, tint = CrimsonAlert)
                                Text(" End & Summary", color = CrimsonAlert, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        // Live Conversation Transcript Feed
                        if (callState.transcriptLines.isNotEmpty() || callState.livePartialTranscript.isNotBlank()) {
                            Text(
                                text = "LIVE CONVERSATION TRANSCRIPT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                callState.transcriptLines.forEach { line ->
                                    val isAi = line.speaker.contains("OM", ignoreCase = true)
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = if (isAi) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isAi) MaterialTheme.colorScheme.primary else EmeraldPulse.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = line.speaker.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isAi) MaterialTheme.colorScheme.primary else EmeraldPulse
                                            )
                                            Text(
                                                text = line.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                if (callState.livePartialTranscript.isNotBlank()) {
                                    Text(
                                        text = "Hearing: \"${callState.livePartialTranscript}\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BatayoGold
                                    )
                                }
                            }
                        }

                        if (callState.postCallSummary.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, EmeraldPulse),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("post_call_summary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldPulse,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "POST-CALL SUMMARY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldPulse
                                        )
                                    }
                                    Text(
                                        text = callState.postCallSummary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Start New AI Call Composer
            item {
                HudGlassCard {
                    Text(
                        text = "START AI ASSISTED CALL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Caller identity used in greeting: \"$userDisplayName\" (editable in Settings). Tap Start or speak e.g. \"Papa ji ko phone karo aur batao main abhi bahar hoon\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (aliases.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(aliases) { alias ->
                                AssistChip(
                                    onClick = { contactInput = alias.spokenName },
                                    label = { Text(alias.spokenName) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = contactInput,
                        onValueChange = { contactInput = it },
                        label = { Text("Contact Name, Alias, or Number (e.g. Papa ji)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("call_contact_input")
                    )
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        label = { Text("Exact Message for OM to Deliver") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("call_message_input")
                    )
                    Button(
                        onClick = { onStartQuickCall(contactInput, messageInput) },
                        enabled = contactInput.isNotBlank() && messageInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("start_ai_call_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null)
                        Text("  Start AI Call Agent")
                    }
                }
            }

            // Conversation History & Delete Controls (Module 4 + Module 5)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SAVED CALL TRANSCRIPTS (${callTranscripts.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (callTranscripts.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAllTranscripts,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_all_call_transcripts_button")
                        ) {
                            Text("Clear All", color = CrimsonAlert)
                        }
                    }
                }
            }

            if (callTranscripts.isEmpty()) {
                item {
                    HudGlassCard {
                        Text(
                            text = "No call transcripts saved yet. Completed AI call conversations and summaries appear here and can be deleted anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("empty_call_transcripts_text")
                        )
                    }
                }
            } else {
                items(callTranscripts, key = { it.id }) { entry ->
                    HudGlassCard(
                        modifier = Modifier.testTag("call_transcript_card_${entry.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.contactName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${entry.phoneNumber.ifBlank { "No number" }} • ${dateFmt.format(Date(entry.timestampMillis))}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteTranscript(entry) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_call_transcript_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete conversation with ${entry.contactName}",
                                    tint = CrimsonAlert
                                )
                            }
                        }

                        Text(
                            text = "Summary: ${entry.summaryText}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldPulse
                        )
                        Text(
                            text = "Transcript:\n${entry.transcriptText}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
