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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.OmLanguageMode
import com.example.data.OmUserSettings
import com.example.security.DeviceSecurityStatus
import com.example.ui.OmRoute
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudNavActionRow

@Composable
fun SettingsScreen(
    settings: OmUserSettings,
    hasCustomApiKey: Boolean,
    deviceSecurityStatus: DeviceSecurityStatus,
    onUserDisplayNameSave: (String) -> Unit,
    onLanguageModeChange: (OmLanguageMode) -> Unit,
    onConfirmSensitiveChange: (Boolean) -> Unit,
    onLowRamModeChange: (Boolean) -> Unit,
    onNavigate: (OmRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    var nameDraft by remember(settings.userDisplayName) {
        mutableStateOf(settings.userDisplayName)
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
                .testTag("settings_list"),
            contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "SYSTEM SETTINGS",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Device security, AI calling identity, confirmation gates, and low-RAM optimization.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Lock,
                    title = "Device Security & Biometric Lock",
                    subtitle = if (deviceSecurityStatus.isDeviceSecure) {
                        "${settings.preferredAuthMethod.label} • System lock active"
                    } else {
                        "Configure Pattern, PIN, Password, or Biometric verification"
                    },
                    badgeText = if (deviceSecurityStatus.isDeviceSecure) "SECURE" else "SETUP",
                    testTag = "settings_device_security_nav",
                    onClick = { onNavigate(OmRoute.DEVICE_SECURITY) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Call,
                    title = "AI Calling Agent & Transcripts",
                    subtitle = "Smart contact call relay, live STT transcripts, post-call summaries",
                    badgeText = "CALL AI",
                    testTag = "settings_call_agent_nav",
                    onClick = { onNavigate(OmRoute.CALL_AGENT) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.AdminPanelSettings,
                    title = "Permissions & Battery Controls",
                    subtitle = "Mic, Phone Call, Contacts, Accessibility, Notification Reader, Battery",
                    testTag = "settings_permissions_nav",
                    onClick = { onNavigate(OmRoute.PERMISSIONS) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Key,
                    title = "API Manager",
                    subtitle = if (hasCustomApiKey) "Personal Gemini API Key configured" else "Configure your own Gemini API key",
                    badgeText = if (hasCustomApiKey) "ACTIVE" else "SETUP",
                    testTag = "settings_api_manager_nav",
                    onClick = { onNavigate(OmRoute.API_MANAGER) }
                )
            }

            item {
                HudGlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("YOUR CALLER IDENTITY NAME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        text = "Used when OM introduces itself on AI calls (e.g., \"Kya meri baat ${nameDraft.ifBlank { "OM" }} ke Papa se ho rahi hai?\")",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            label = { Text("Your Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("user_display_name_input")
                        )
                        Button(
                            onClick = { onUserDisplayNameSave(nameDraft) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("save_user_display_name_button")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }

            item {
                HudGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Confirm Before Sensitive Actions", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Always ask before sending WhatsApp messages, posting public comments, or calling",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.confirmSensitiveActions,
                            onCheckedChange = onConfirmSensitiveChange,
                            modifier = Modifier.testTag("confirm_sensitive_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-RAM Performance Mode", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Reduces HUD radar particle rendering for limited-RAM phones",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.lowRamPerformanceMode,
                            onCheckedChange = onLowRamModeChange,
                            modifier = Modifier.testTag("low_ram_mode_switch")
                        )
                    }
                }
            }

            item {
                HudGlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("PREFERRED VOICE LANGUAGE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OmLanguageMode.entries) { mode ->
                            FilterChip(
                                selected = settings.languageMode == mode,
                                onClick = { onLanguageModeChange(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("lang_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            item {
                HudGlassCard {
                    Text(
                        text = "OM JARVIS 2.0 • SYSTEM IDENTITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Creator: OM BRAHMAN", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Wake Word: HEY OM  •  Activation: BATAYO  •  Emergency Stop: OM STOP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
