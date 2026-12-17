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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiProviderMode
import com.example.data.OmUserSettings
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.theme.EmeraldPulse

private val RecommendedCustomModels = listOf(
    "gemini-2.5-flash",
    "gemini-2.5-pro",
    "gemini-3.5-flash-lite",
    "gemini-4-hydrogen"
)

@Composable
fun ApiManagerScreen(
    settings: OmUserSettings,
    hasCustomKey: Boolean,
    maskedKey: String,
    verifyStatus: String?,
    isVerifying: Boolean,
    onProviderModeChange: (AiProviderMode) -> Unit,
    onModelSelected: (String) -> Unit,
    onSaveAndVerifyKey: (String, String) -> Unit,
    onClearKey: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hasElevenLabsKey: Boolean = false,
    maskedElevenLabsKey: String = "",
    elevenLabsVoiceId: String = "jjObdSBxCdXSCA8AtQ8j",
    elevenLabsSttModel: String = "scribe_v3_live",
    elevenLabsVerifyStatus: String? = null,
    isVerifyingElevenLabs: Boolean = false,
    onSaveElevenLabsKey: (String) -> Unit = {},
    onClearElevenLabsKey: () -> Unit = {},
    onSaveElevenLabsVoiceId: (String) -> Unit = {},
    onSelectElevenLabsSttModel: (String) -> Unit = {}
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var modelInput by remember(settings.customGeminiModel) { mutableStateOf(settings.customGeminiModel) }
    var revealKey by remember { mutableStateOf(false) }

    var elevenKeyInput by remember { mutableStateOf("") }
    var elevenVoiceInput by remember(elevenLabsVoiceId) { mutableStateOf(elevenLabsVoiceId) }
    var revealElevenKey by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HudSubScreenHeader(
            title = "API Manager",
            subtitle = "Android Keystore AES-256 encrypted Gemini API key vault",
            onBack = onBack,
            modifier = Modifier.widthIn(max = 680.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
                .testTag("api_manager_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HudGlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = if (hasCustomKey) EmeraldPulse else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (hasCustomKey) "VAULT STATUS: KEY ENCRYPTED ($maskedKey)" else "VAULT STATUS: NO PERSONAL KEY SAVED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasCustomKey) EmeraldPulse else MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Keys are encrypted locally via Android Keystore before storage. No secrets are hardcoded in code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                HudGlassCard {
                    Text(
                        text = "AI ENGINE ROUTING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    AiProviderMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.aiProviderMode == mode,
                            onClick = { onProviderModeChange(mode) },
                            label = {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleMedium)
                                    Text(mode.description, style = MaterialTheme.typography.bodyMedium)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("provider_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                HudGlassCard {
                    Text(
                        text = "CONFIGURE PERSONAL GEMINI API KEY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Paste Gemini API Key (AIza...)") },
                        singleLine = true,
                        visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { revealKey = !revealKey },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (revealKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (revealKey) "Hide API key" else "Show API key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_key_input")
                    )

                    Text(
                        text = "SELECT GEMINI MODEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RecommendedCustomModels) { model ->
                            FilterChip(
                                selected = modelInput == model,
                                onClick = {
                                    modelInput = model
                                    onModelSelected(model)
                                },
                                label = { Text(model) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    }

                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Custom Model ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_model_input")
                    )

                    verifyStatus?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("api_verify_status_text")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveAndVerifyKey(apiKeyInput, modelInput) },
                            enabled = apiKeyInput.isNotBlank() && !isVerifying,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("save_verify_api_key_button")
                        ) {
                            if (isVerifying) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Save & Verify")
                            }
                        }

                        if (hasCustomKey) {
                            OutlinedButton(
                                onClick = {
                                    apiKeyInput = ""
                                    onClearKey()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_api_key_button")
                            ) {
                                Text("Clear Key")
                            }
                        }
                    }
                }
            }

            item {
                HudGlassCard {
                    Text(
                        text = "ELEVENLABS STREAMING VOICE & SCRIBE STT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (hasElevenLabsKey) {
                            "Voice Vault Ready ($maskedElevenLabsKey) • Automatic Android TTS fallback active"
                        } else {
                            "No ElevenLabs key active yet — enter below or set ELEVENLABS_API_KEY in Secrets panel"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hasElevenLabsKey) EmeraldPulse else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = elevenKeyInput,
                        onValueChange = { elevenKeyInput = it },
                        label = { Text("Paste ElevenLabs API Key (sk_...)") },
                        singleLine = true,
                        visualTransformation = if (revealElevenKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { revealElevenKey = !revealElevenKey },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (revealElevenKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (revealElevenKey) "Hide ElevenLabs key" else "Show ElevenLabs key"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("elevenlabs_api_key_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveElevenLabsKey(elevenKeyInput) },
                            enabled = elevenKeyInput.isNotBlank() && !isVerifyingElevenLabs,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("save_elevenlabs_key_button")
                        ) {
                            if (isVerifyingElevenLabs) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Save & Verify Voice Key")
                            }
                        }
                        if (hasElevenLabsKey) {
                            OutlinedButton(
                                onClick = {
                                    elevenKeyInput = ""
                                    onClearElevenLabsKey()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_elevenlabs_key_button")
                            ) {
                                Text("Clear")
                            }
                        }
                    }

                    elevenLabsVerifyStatus?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("elevenlabs_verify_status_text")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = elevenVoiceInput,
                            onValueChange = { elevenVoiceInput = it },
                            label = { Text("ElevenLabs Voice ID") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("elevenlabs_voice_id_input")
                        )
                        Button(
                            onClick = { onSaveElevenLabsVoiceId(elevenVoiceInput) },
                            enabled = elevenVoiceInput.isNotBlank(),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_elevenlabs_voice_id_button")
                        ) {
                            Text("Set ID")
                        }
                    }

                    Text(
                        text = "ELEVENLABS STT MODEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("scribe_v3_live", "scribe_v2_realtime")) { sttModel ->
                            FilterChip(
                                selected = elevenLabsSttModel == sttModel,
                                onClick = { onSelectElevenLabsSttModel(sttModel) },
                                label = { Text(sttModel) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("elevenlabs_stt_model_$sttModel")
                            )
                        }
                    }
                }
            }
        }
    }
}
