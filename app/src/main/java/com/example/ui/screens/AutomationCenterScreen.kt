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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AssistantSessionState
import com.example.automation.CapturedNotification
import com.example.ui.OmRoute
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudNavActionRow
import com.example.ui.theme.BatayoGold
import com.example.ui.theme.EmeraldPulse

@Composable
fun AutomationCenterScreen(
    sessionState: AssistantSessionState,
    accessibilitySnapshot: String,
    mediaVolumePercent: Int,
    recentNotifications: List<CapturedNotification>,
    onRefreshSnapshot: () -> Unit,
    onToggleFlashlight: (Boolean) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onReadNotificationsCommand: () -> Unit,
    onOpenPermissions: () -> Unit,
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
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "AUTOMATION CENTER",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Autonomous cross-app engine, live device controls, and permitted notifications.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                HudGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (sessionState.isAccessibilityConnected) {
                                "ACCESSIBILITY ENGINE: CONNECTED"
                            } else {
                                "ACCESSIBILITY ENGINE: DISABLED"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sessionState.isAccessibilityConnected) EmeraldPulse else BatayoGold
                        )
                        OutlinedButton(
                            onClick = onRefreshSnapshot,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_snapshot_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Text(" Inspect")
                        }
                    }

                    Text(
                        text = accessibilitySnapshot,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!sessionState.isAccessibilityConnected) {
                        Button(
                            onClick = onOpenPermissions,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("automation_open_permissions_button")
                        ) {
                            Text("Enable Accessibility Automation")
                        }
                    }
                }
            }

            item {
                HudGlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.FlashlightOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("HARDWARE & VOLUME CONTROL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onToggleFlashlight(true) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("flashlight_on_button")
                        ) {
                            Text("Torch On")
                        }
                        OutlinedButton(
                            onClick = { onToggleFlashlight(false) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("flashlight_off_button")
                        ) {
                            Text("Torch Off")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Media Volume: $mediaVolumePercent%", style = MaterialTheme.typography.bodyLarge)
                    }

                    Slider(
                        value = mediaVolumePercent.toFloat(),
                        onValueChange = { onVolumeChange(it.toInt()) },
                        valueRange = 0f..100f,
                        modifier = Modifier.testTag("media_volume_slider")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "NOTIFICATIONS (${recentNotifications.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = onReadNotificationsCommand,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("read_notifications_button")
                        ) {
                            Text("Read Aloud")
                        }
                    }

                    if (!sessionState.isNotificationListenerConnected) {
                        Text(
                            text = "Notification Access is off. Enable it in Permissions so OM can read permitted messages aloud.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BatayoGold
                        )
                    } else if (recentNotifications.isEmpty()) {
                        Text(
                            text = "No recent unread notifications captured.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        recentNotifications.take(3).forEach { notif ->
                            Text(
                                text = "• ${notif.title}: ${notif.body}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.Contacts,
                    title = "Contact Aliases",
                    subtitle = "Configure spoken names for WhatsApp & Calls",
                    testTag = "automation_aliases_nav",
                    onClick = { onNavigate(OmRoute.CONTACT_ALIASES) }
                )
            }

            item {
                HudNavActionRow(
                    icon = Icons.Filled.History,
                    title = "Command History",
                    subtitle = "Review past executions and replay actions",
                    testTag = "automation_history_nav",
                    onClick = { onNavigate(OmRoute.COMMAND_HISTORY) }
                )
            }
        }
    }
}
