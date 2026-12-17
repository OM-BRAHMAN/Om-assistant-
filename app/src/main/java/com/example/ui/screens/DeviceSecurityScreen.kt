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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.OmUserSettings
import com.example.security.DeviceSecurityStatus
import com.example.security.OmAuthMethod
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.theme.BatayoGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse

@Composable
fun DeviceSecurityScreen(
    settings: OmUserSettings,
    securityStatus: DeviceSecurityStatus,
    authTestFeedback: String?,
    onAuthMethodSelected: (OmAuthMethod) -> Unit,
    onRequireAuthSensitiveChange: (Boolean) -> Unit,
    onTestSystemAuth: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HudSubScreenHeader(
            title = "Device Security",
            subtitle = "Official Android BiometricPrompt & System Lock Verification",
            onBack = onBack,
            modifier = Modifier.widthIn(max = 680.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
                .testTag("device_security_list"),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HudGlassCard(
                    borderColor = if (securityStatus.isDeviceSecure) {
                        EmeraldPulse.copy(alpha = 0.65f)
                    } else {
                        BatayoGold.copy(alpha = 0.7f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (securityStatus.isKeyguardLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            tint = if (securityStatus.isDeviceSecure) EmeraldPulse else BatayoGold,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ANDROID LOCK STATUS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (securityStatus.isDeviceSecure) {
                                    "System Lock Active (${if (securityStatus.isKeyguardLocked) "Currently Locked" else "Unlocked"})"
                                } else {
                                    "No Device Lock Configured"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("device_lock_status_text")
                            )
                            Text(
                                text = securityStatus.biometricCapabilitySummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTestSystemAuth,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("test_system_auth_button")
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null)
                            Text("  Verify System Auth")
                        }
                        OutlinedButton(
                            onClick = onOpenSecuritySettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_android_security_settings_button")
                        ) {
                            Text("Lock Settings")
                        }
                    }

                    if (!authTestFeedback.isNullOrBlank()) {
                        Text(
                            text = authTestFeedback,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (authTestFeedback.contains("verified", ignoreCase = true)) {
                                EmeraldPulse
                            } else {
                                BatayoGold
                            },
                            modifier = Modifier.testTag("auth_test_feedback_text")
                        )
                    }
                }
            }

            item {
                HudGlassCard(
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "ZERO-STORAGE PRIVACY GUARANTEE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "OM never collects, asks for, reads, or stores your actual device pattern, numeric PIN, or alphanumeric password, and never bypasses Android Keyguard. Authentication always uses Android's official BiometricPrompt and System Credential prompt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            item {
                HudGlassCard {
                    Text(
                        text = "SYSTEM AUTHENTICATION METHOD",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Choose how OM invokes Android's native system verification before sensitive operations:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OmAuthMethod.entries.forEach { method ->
                            val selected = settings.preferredAuthMethod == method
                            AuthMethodCard(
                                method = method,
                                icon = authMethodIcon(method),
                                selected = selected,
                                onClick = { onAuthMethodSelected(method) }
                            )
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
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Require System Auth for Sensitive Actions",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Prompts Android Biometric / Device Credential check before placing AI voice calls or sending external messages",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.requireAuthForSensitiveActions,
                            onCheckedChange = onRequireAuthSensitiveChange,
                            modifier = Modifier.testTag("require_auth_sensitive_switch")
                        )
                    }
                }
            }

            item {
                HudGlassCard(
                    borderColor = CrimsonAlert.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = "LOCK-SCREEN COMMAND POLICY",
                        style = MaterialTheme.typography.labelSmall,
                        color = BatayoGold
                    )
                    Text(
                        text = "Allowed while locked: Safe local questions, flashlight, media volume, timer, and notification readout.\nProtected until unlocked: Calling contacts (AI Calling Agent), sending WhatsApp/Instagram messages, and opening personal apps always require unlocking via Android's lock screen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthMethodCard(
    method: OmAuthMethod,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("auth_method_${method.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) EmeraldPulse else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = method.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = method.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                contentDescription = if (selected) "Selected" else null,
                tint = if (selected) EmeraldPulse else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun authMethodIcon(method: OmAuthMethod): ImageVector = when (method) {
    OmAuthMethod.BIOMETRIC -> Icons.Filled.Fingerprint
    OmAuthMethod.PATTERN -> Icons.Filled.Pattern
    OmAuthMethod.NUMERIC_PIN -> Icons.Filled.Pin
    OmAuthMethod.ALPHANUMERIC -> Icons.Filled.Password
}
