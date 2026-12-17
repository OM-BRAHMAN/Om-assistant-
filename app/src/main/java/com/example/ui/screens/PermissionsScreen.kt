package com.example.ui.screens

import android.os.Build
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsPaused
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.AssistantSessionState
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.theme.BatayoGold
import com.example.ui.theme.EmeraldPulse

@Composable
fun PermissionsScreen(
    sessionState: AssistantSessionState,
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    hasOverlayPermission: Boolean,
    isBatteryOptimizationIgnored: Boolean,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestAccessibilitySetup: () -> Unit,
    onRequestNotificationListenerSetup: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hasCallPermission: Boolean = false,
    hasContactsPermission: Boolean = false,
    hasPhoneStatePermission: Boolean = false,
    onRequestCallPermissions: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HudSubScreenHeader(
            title = "Permissions",
            subtitle = "Transparent runtime permissions and Android service controls",
            onBack = onBack,
            modifier = Modifier.widthIn(max = 680.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PermissionRowCard(
                    icon = Icons.Filled.Mic,
                    title = "Microphone Access",
                    subtitle = if (hasMicPermission) {
                        "Granted — Hey OM wake radar and speech capture active."
                    } else {
                        "Required to listen for Hey OM and voice commands."
                    },
                    isReady = hasMicPermission,
                    buttonLabel = if (hasMicPermission) "Ready" else "Grant Mic",
                    testTag = "grant_mic_button",
                    onClick = onRequestMicPermission
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    PermissionRowCard(
                        icon = Icons.Filled.NotificationsActive,
                        title = "Foreground Notification",
                        subtitle = if (hasNotificationPermission) {
                            "Granted — persistent microphone indicator active."
                        } else {
                            "Required on Android 13+ for transparent background wake status."
                        },
                        isReady = hasNotificationPermission,
                        buttonLabel = if (hasNotificationPermission) "Ready" else "Allow",
                        testTag = "grant_notifications_button",
                        onClick = onRequestNotificationPermission
                    )
                }
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.Layers,
                    title = "Display Over Other Apps",
                    subtitle = if (hasOverlayPermission) {
                        "Granted — Floating OM popup opens over YouTube, WhatsApp, and any app."
                    } else {
                        "Allow OM to pop up its dark floating voice card over other apps."
                    },
                    isReady = hasOverlayPermission,
                    buttonLabel = if (hasOverlayPermission) "Ready" else "Allow",
                    testTag = "grant_overlay_button",
                    onClick = onRequestOverlayPermission
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.AccessibilityNew,
                    title = "Accessibility Cross-App Engine",
                    subtitle = if (sessionState.isAccessibilityConnected) {
                        "Enabled — OM can navigate, scroll, type, and tap safely."
                    } else {
                        "Required for hands-free control in WhatsApp, Instagram, and apps."
                    },
                    isReady = sessionState.isAccessibilityConnected,
                    buttonLabel = if (sessionState.isAccessibilityConnected) "Enabled" else "Enable",
                    testTag = "enable_accessibility_button",
                    onClick = onRequestAccessibilitySetup
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.NotificationsPaused,
                    title = "Notification Reader Access",
                    subtitle = if (sessionState.isNotificationListenerConnected) {
                        "Connected — OM can read permitted incoming notifications aloud."
                    } else {
                        "Optional — allow OM to read incoming message alerts on request."
                    },
                    isReady = sessionState.isNotificationListenerConnected,
                    buttonLabel = if (sessionState.isNotificationListenerConnected) "Enabled" else "Allow",
                    testTag = "enable_notification_listener_button",
                    onClick = onRequestNotificationListenerSetup
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.BatteryChargingFull,
                    title = "Background Battery Optimization",
                    subtitle = if (isBatteryOptimizationIgnored) {
                        "Unrestricted — Android will keep Hey OM responsive in background."
                    } else {
                        "Set Om to Unrestricted in Battery Settings for reliable background wake."
                    },
                    isReady = isBatteryOptimizationIgnored,
                    buttonLabel = if (isBatteryOptimizationIgnored) "Optimal" else "Configure",
                    testTag = "battery_optimization_button",
                    onClick = onOpenBatterySettings
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.Call,
                    title = "AI Calling Agent (Phone Call)",
                    subtitle = if (hasCallPermission) {
                        "Granted — OM can initiate confirmed AI-assisted calls directly."
                    } else {
                        "Requested only when using AI Calling Agent; otherwise opens dialer safely."
                    },
                    isReady = hasCallPermission,
                    buttonLabel = if (hasCallPermission) "Ready" else "Grant",
                    testTag = "grant_call_phone_button",
                    onClick = onRequestCallPermissions
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.Contacts,
                    title = "Contacts Lookup",
                    subtitle = if (hasContactsPermission) {
                        "Granted — OM resolves saved names like Papa ji, Mom, Boss."
                    } else {
                        "Allows OM Calling Agent to identify saved phone numbers."
                    },
                    isReady = hasContactsPermission,
                    buttonLabel = if (hasContactsPermission) "Ready" else "Grant",
                    testTag = "grant_contacts_button",
                    onClick = onRequestCallPermissions
                )
            }

            item {
                PermissionRowCard(
                    icon = Icons.Filled.PhoneInTalk,
                    title = "Call State Detection",
                    subtitle = if (hasPhoneStatePermission) {
                        "Granted — updates live call status and post-call completion summary."
                    } else {
                        "Detects when call connects or ends to generate post-call summaries."
                    },
                    isReady = hasPhoneStatePermission,
                    buttonLabel = if (hasPhoneStatePermission) "Ready" else "Grant",
                    testTag = "grant_phone_state_button",
                    onClick = onRequestCallPermissions
                )
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isReady: Boolean,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    HudGlassCard(
        borderColor = if (isReady) EmeraldPulse.copy(alpha = 0.55f) else BatayoGold.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isReady) EmeraldPulse else BatayoGold,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Icon(
                        imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (isReady) EmeraldPulse else BatayoGold,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onClick,
                enabled = !isReady || testTag == "battery_optimization_button",
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text(buttonLabel)
            }
        }
    }
}
