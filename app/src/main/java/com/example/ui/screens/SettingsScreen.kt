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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.OmLanguageMode
import com.example.data.OmUserSettings
import com.example.ui.OmRoute
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudNavActionRow

@Composable
fun SettingsScreen(
    settings: OmUserSettings,
    hasCustomApiKey: Boolean,
    onLanguageModeChange: (OmLanguageMode) -> Unit,
    onConfirmSensitiveChange: (Boolean) -> Unit,
    onLowRamModeChange: (Boolean) -> Unit,
    onNavigate: (OmRoute) -> Unit,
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
                    text = "Security confirmation gates, language preferences, and low-RAM optimization.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.AdminPanelSettings,
                    title = "Permissions & Battery Controls",
                    subtitle = "Microphone, Accessibility, Notification Reader, Battery",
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
