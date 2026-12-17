package com.example.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import com.example.ai.AutomationStep
import com.example.ai.AutomationStepType
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.ref.WeakReference
import java.util.concurrent.Executors
import kotlin.coroutines.resume

enum class OmAuthMethod(val label: String, val description: String) {
    BIOMETRIC(
        label = "Biometric Authentication",
        description = "Fingerprint / Face via official Android BiometricPrompt (with system credential fallback)"
    ),
    PATTERN(
        label = "Pattern Authentication",
        description = "Defers to Android's native system Pattern lockscreen without ever storing your pattern"
    ),
    NUMERIC_PIN(
        label = "Numeric PIN Authentication",
        description = "Defers to Android's native system PIN lockscreen without ever storing your PIN"
    ),
    ALPHANUMERIC(
        label = "Alphanumeric Password",
        description = "Defers to Android's native system Password prompt without ever storing your password"
    )
}

data class DeviceSecurityStatus(
    val isDeviceSecure: Boolean,
    val isKeyguardLocked: Boolean,
    val biometricCapabilitySummary: String,
    val canAuthenticateWithSystemPrompt: Boolean
)

object OmDeviceSecurityManager {

    private var activeActivityRef: WeakReference<ComponentActivity>? = null
    private var legacyCredentialCallback: ((Boolean) -> Unit)? = null

    fun attachActivity(activity: ComponentActivity) {
        activeActivityRef = WeakReference(activity)
    }

    fun detachActivity(activity: ComponentActivity) {
        if (activeActivityRef?.get() === activity) {
            activeActivityRef = null
        }
    }

    fun onLegacyCredentialResult(granted: Boolean) {
        legacyCredentialCallback?.invoke(granted)
        legacyCredentialCallback = null
    }

    fun readStatus(context: Context): DeviceSecurityStatus {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isSecure = kg?.isDeviceSecure == true
        val isLocked = kg?.isKeyguardLocked == true

        val bioSummary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java)
            when (bm?.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )) {
                BiometricManager.BIOMETRIC_SUCCESS -> "Biometric + System Credential ready"
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No biometric enrolled; system lock active"
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> if (isSecure) "System lock credential ready" else "No device lock set"
                else -> if (isSecure) "System credential available" else "Device lock not configured"
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val bm = context.getSystemService(BiometricManager::class.java)
            @Suppress("DEPRECATION")
            when (bm?.canAuthenticate()) {
                BiometricManager.BIOMETRIC_SUCCESS -> "Biometric hardware ready"
                else -> if (isSecure) "System device lock ready" else "Device lock not configured"
            }
        } else {
            if (isSecure) "System Keyguard credential ready" else "No device lock configured"
        }

        return DeviceSecurityStatus(
            isDeviceSecure = isSecure,
            isKeyguardLocked = isLocked,
            biometricCapabilitySummary = bioSummary,
            canAuthenticateWithSystemPrompt = isSecure
        )
    }

    fun isScreenLocked(context: Context): Boolean {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        return kg?.isKeyguardLocked == true
    }

    /**
     * Lock-screen command policy: only safe, non-sensitive local queries/controls run while locked.
     * Any app launching, cross-app UI tapping/typing, or outbound calling requires system unlock first.
     */
    fun isPlanPermittedWhileLocked(steps: List<AutomationStep>): Boolean {
        if (steps.isEmpty()) return true // Safe conversational Q&A
        val safeWhenLocked = setOf(
            AutomationStepType.READ_NOTIFICATIONS,
            AutomationStepType.TOGGLE_FLASHLIGHT,
            AutomationStepType.CONTROL_VOLUME,
            AutomationStepType.SET_TIMER,
            AutomationStepType.WAIT_MS
        )
        return steps.all { it.stepType in safeWhenLocked }
    }

    fun requestKeyguardDismiss(activity: Activity, onDismissed: (Boolean) -> Unit = {}) {
        val kg = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (kg == null || !kg.isKeyguardLocked) {
            onDismissed(true)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            kg.requestDismissKeyguard(
                activity,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        onDismissed(true)
                    }

                    override fun onDismissCancelled() {
                        onDismissed(false)
                    }

                    override fun onDismissError() {
                        onDismissed(false)
                    }
                }
            )
        } else {
            onDismissed(false)
        }
    }

    /**
     * Runs official Android BiometricPrompt / System Device Credential confirmation.
     * Never collects, caches, or reads the user's actual Pattern, PIN, or Password.
     */
    suspend fun authenticateWithSystemCredential(
        context: Context,
        title: String,
        subtitle: String,
        preferredMethod: OmAuthMethod,
        legacyLauncher: ((Intent) -> Unit)? = null
    ): Pair<Boolean, String> {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (kg?.isDeviceSecure != true) {
            return false to "System screen lock is not set on this device. Set a PIN, Pattern, or Biometric lock in Android Settings."
        }

        val activity = activeActivityRef?.get()
            ?: return false to "Open Om app window to complete system ${preferredMethod.label}."

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return suspendCancellableCoroutine { cont ->
                val executor = Executors.newSingleThreadExecutor()
                val cancelSignal = CancellationSignal()
                cont.invokeOnCancellation { cancelSignal.cancel() }

                val builder = BiometricPrompt.Builder(activity)
                    .setTitle(title)
                    .setSubtitle("$subtitle (${preferredMethod.label})")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val authenticators = if (preferredMethod == OmAuthMethod.BIOMETRIC) {
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    } else {
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK
                    }
                    builder.setAllowedAuthenticators(authenticators)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                } else {
                    builder.setNegativeButton("Cancel", executor) { _, _ ->
                        if (cont.isActive) cont.resume(false to "Authentication cancelled.")
                    }
                }

                val prompt = builder.build()
                try {
                    prompt.authenticate(
                        cancelSignal,
                        executor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                                if (cont.isActive) cont.resume(true to "System authentication verified.")
                            }

                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                                if (cont.isActive) {
                                    cont.resume(false to (errString?.toString() ?: "Authentication cancelled."))
                                }
                            }

                            override fun onAuthenticationFailed() {
                                // Android keeps the prompt open for retry
                            }
                        }
                    )
                } catch (e: Exception) {
                    if (cont.isActive) {
                        cont.resume(false to (e.localizedMessage ?: "Biometric prompt unavailable."))
                    }
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val confirmIntent = kg.createConfirmDeviceCredentialIntent(title, subtitle)
                ?: return false to "System credential prompt unavailable."
            if (legacyLauncher == null) {
                return false to "Open Om window to verify device credential."
            }
            return suspendCancellableCoroutine { cont ->
                legacyCredentialCallback = { ok ->
                    if (cont.isActive) {
                        cont.resume(ok to if (ok) "System credential verified." else "Verification cancelled.")
                    }
                }
                cont.invokeOnCancellation { legacyCredentialCallback = null }
                legacyLauncher(confirmIntent)
            }
        }
    }
}
