package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.automation.OmSystemActions
import com.example.security.OmDeviceSecurityManager
import com.example.ui.OmMainViewModel
import com.example.ui.OmRoute
import com.example.ui.components.OmFloatingPopupCard
import com.example.ui.screens.AiBrainScreen
import com.example.ui.screens.ApiManagerScreen
import com.example.ui.screens.AutomationCenterScreen
import com.example.ui.screens.CallConversationScreen
import com.example.ui.screens.CommandHistoryScreen
import com.example.ui.screens.ContactAliasesScreen
import com.example.ui.screens.DeviceSecurityScreen
import com.example.ui.screens.HomeHudScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceControlScreen
import com.example.ui.theme.OmJarvisTheme
import com.example.voice.OmCommandCoordinator
import com.example.voice.OmShakeDetector

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            OmJarvisTheme {
                OmAssistantRoot()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        OmDeviceSecurityManager.attachActivity(this)
    }

    override fun onStop() {
        OmDeviceSecurityManager.detachActivity(this)
        super.onStop()
    }
}

private val RootNavRoutes = listOf(
    OmRoute.HOME,
    OmRoute.VOICE_CONTROL,
    OmRoute.AUTOMATION_CENTER,
    OmRoute.AI_BRAIN,
    OmRoute.SETTINGS
)

@Composable
fun OmAssistantRoot(
    viewModel: OmMainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val aliases by viewModel.aliases.collectAsStateWithLifecycle()
    val commandLogs by viewModel.commandLogs.collectAsStateWithLifecycle()
    val frequentCommands by viewModel.frequentCommands.collectAsStateWithLifecycle()
    val memoryFacts by viewModel.memoryFacts.collectAsStateWithLifecycle()
    val voiceShortcuts by viewModel.voiceShortcuts.collectAsStateWithLifecycle()
    val recentNotifications by viewModel.recentNotifications.collectAsStateWithLifecycle()
    val hasCustomApiKey by viewModel.hasCustomApiKey.collectAsStateWithLifecycle()
    val maskedApiKey by viewModel.maskedApiKey.collectAsStateWithLifecycle()
    val apiKeyVerifyStatus by viewModel.apiKeyVerifyStatus.collectAsStateWithLifecycle()
    val isVerifyingApiKey by viewModel.isVerifyingApiKey.collectAsStateWithLifecycle()
    val hasElevenLabsKey by viewModel.hasElevenLabsKey.collectAsStateWithLifecycle()
    val maskedElevenLabsKey by viewModel.maskedElevenLabsKey.collectAsStateWithLifecycle()
    val elevenLabsVerifyStatus by viewModel.elevenLabsVerifyStatus.collectAsStateWithLifecycle()
    val isVerifyingElevenLabs by viewModel.isVerifyingElevenLabs.collectAsStateWithLifecycle()
    val accessibilitySnapshot by viewModel.accessibilitySnapshot.collectAsStateWithLifecycle()
    val mediaVolumePercent by viewModel.mediaVolumePercent.collectAsStateWithLifecycle()
    val isBatteryOptIgnored by viewModel.isBatteryOptimizedIgnored.collectAsStateWithLifecycle()
    val hasOverlayPermission by viewModel.hasOverlayPermission.collectAsStateWithLifecycle()
    val deviceSecurityStatus by viewModel.deviceSecurityStatus.collectAsStateWithLifecycle()
    val authTestFeedback by viewModel.authTestFeedback.collectAsStateWithLifecycle()
    val callState by viewModel.callState.collectAsStateWithLifecycle()
    val callTranscripts by viewModel.callTranscripts.collectAsStateWithLifecycle()
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val commandInput by viewModel.commandInput.collectAsStateWithLifecycle()
    val showAccessibilityDisclosure by viewModel.showAccessibilityDisclosure.collectAsStateWithLifecycle()
    val showNotificationDisclosure by viewModel.showNotificationDisclosure.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    var hasCallPhonePermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CALL_PHONE
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasPhoneStatePermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            viewModel.setWakeServiceEnabled(true, hasMicPermission = true) {}
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCallPhonePermission = result[Manifest.permission.CALL_PHONE] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        hasContactsPermission = result[Manifest.permission.READ_CONTACTS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        hasPhoneStatePermission = result[Manifest.permission.READ_PHONE_STATE] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        hasMicPermission = result[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    val legacyCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        OmDeviceSecurityManager.onLegacyCredentialResult(activityResult.resultCode == Activity.RESULT_OK)
    }

    val foregroundShakeDetector = remember(context) {
        OmShakeDetector(context.applicationContext) {
            OmCommandCoordinator.showOverlay()
            viewModel.onOrbClicked(
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED,
                onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
        }
    }

    DisposableEffect(lifecycleOwner, settings.shakeEnabled, settings.shakeSensitivity, sessionState.isWakeServiceRunning) {
        val shouldRunForegroundShake = settings.shakeEnabled && !sessionState.isWakeServiceRunning
        foregroundShakeDetector.configure(
            enabled = shouldRunForegroundShake,
            sensitivity = settings.shakeSensitivity,
            pauseOnScreenOff = true
        )
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    hasCallPhonePermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CALL_PHONE
                    ) == PackageManager.PERMISSION_GRANTED
                    hasContactsPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    hasPhoneStatePermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_PHONE_STATE
                    ) == PackageManager.PERMISSION_GRANTED
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        hasNotificationPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                    }
                    viewModel.refreshSystemStatuses()
                    foregroundShakeDetector.configure(
                        enabled = settings.shakeEnabled && !sessionState.isWakeServiceRunning,
                        sensitivity = settings.shakeSensitivity,
                        pauseOnScreenOff = true
                    )
                }

                Lifecycle.Event.ON_PAUSE -> {
                    foregroundShakeDetector.stop()
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            foregroundShakeDetector.stop()
        }
    }

    var wasCallActive by remember { mutableStateOf(false) }
    LaunchedEffect(callState.isActive) {
        if (callState.isActive && !wasCallActive) {
            viewModel.navigateTo(OmRoute.CALL_AGENT)
        }
        wasCallActive = callState.isActive
    }

    BackHandler(enabled = currentRoute != OmRoute.HOME) {
        if (viewModel.canNavigateBack) {
            viewModel.navigateBack()
        } else {
            viewModel.selectRootTab(OmRoute.HOME)
        }
    }

    val requestMic = {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val requestCallPermissions = {
        callPermissionsLauncher.launch(
            arrayOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.RECORD_AUDIO
            )
        )
    }

    val requestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val toggleWakeWithPermissions: (Boolean) -> Unit = { enabled ->
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            requestNotifications()
        }
        viewModel.setWakeServiceEnabled(
            enabled = enabled,
            hasMicPermission = hasMicPermission,
            onRequestMic = requestMic
        )
    }

    val isRootRoute = currentRoute in RootNavRoutes

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && isRootRoute) {
                    OmBottomNavBar(
                        currentRoute = currentRoute,
                        onSelectRoute = viewModel::selectRootTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isRootRoute) {
                    OmSideNavRail(
                        currentRoute = currentRoute,
                        onSelectRoute = viewModel::selectRootTab
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentRoute) {
                        OmRoute.HOME -> HomeHudScreen(
                            sessionState = sessionState,
                            languageMode = settings.languageMode,
                            hasMicPermission = hasMicPermission,
                            lowRamMode = settings.lowRamPerformanceMode,
                            commandInput = commandInput,
                            onCommandInputChange = viewModel::onCommandInputChange,
                            onSubmitTypedCommand = viewModel::submitTypedCommand,
                            onPresetSelected = viewModel::runPresetCommand,
                            onOrbClick = {
                                viewModel.onOrbClicked(
                                    hasMicPermission = hasMicPermission,
                                    onRequestMic = requestMic
                                )
                            },
                            onToggleWakeService = toggleWakeWithPermissions,
                            onOpenPermissions = { viewModel.navigateTo(OmRoute.PERMISSIONS) },
                            onEmergencyStop = viewModel::emergencyStop,
                            onConfirmSensitive = viewModel::confirmSensitiveAction,
                            callState = callState,
                            onOpenCallAgent = { viewModel.navigateTo(OmRoute.CALL_AGENT) }
                        )

                        OmRoute.VOICE_CONTROL -> VoiceControlScreen(
                            sessionState = sessionState,
                            settings = settings,
                            availableVoices = availableVoices,
                            hasMicPermission = hasMicPermission,
                            onToggleWakeService = toggleWakeWithPermissions,
                            onFloatingOverlayChange = viewModel::setFloatingOverlayEnabled,
                            onConversationModeChange = viewModel::setConversationMode,
                            onBargeInChange = viewModel::setBargeInEnabled,
                            onNoiseGateChange = viewModel::setNoiseGateEnabled,
                            onWakeSensitivityChange = viewModel::setWakeSensitivity,
                            onVoiceSelected = viewModel::setSelectedVoiceId,
                            onPreviewVoice = viewModel::previewVoice,
                            onRefreshVoices = viewModel::refreshAvailableVoices,
                            onVoicePitchChange = viewModel::setVoicePitch,
                            onSpeechRateChange = viewModel::setSpeechRate,
                            onTestBatayoActivation = {
                                viewModel.onOrbClicked(
                                    hasMicPermission = hasMicPermission,
                                    onRequestMic = requestMic
                                )
                            },
                            onPreviewFloatingPopup = viewModel::openFloatingOverlay,
                            onEmergencyStop = viewModel::emergencyStop,
                            shakeHardwareAvailable = foregroundShakeDetector.isHardwareAvailable(),
                            onShakeEnabledChange = viewModel::setShakeEnabled,
                            onShakeSensitivityChange = viewModel::setShakeSensitivity,
                            hasElevenLabsKey = hasElevenLabsKey,
                            onElevenLabsEnabledChange = viewModel::setElevenLabsEnabled,
                            onElevenLabsStreamingChange = viewModel::setElevenLabsStreamingEnabled,
                            onElevenLabsSttChange = viewModel::setElevenLabsSttEnabled,
                            onElevenLabsSpeedChange = viewModel::setElevenLabsSpeed,
                            onElevenLabsStabilityChange = viewModel::setElevenLabsStability,
                            onElevenLabsSimilarityChange = viewModel::setElevenLabsSimilarity,
                            onSetElevenLabsAsMainVoice = viewModel::setElevenLabsAsMainVoice,
                            onOpenApiManager = { viewModel.navigateTo(OmRoute.API_MANAGER) }
                        )

                        OmRoute.AUTOMATION_CENTER -> AutomationCenterScreen(
                            sessionState = sessionState,
                            accessibilitySnapshot = accessibilitySnapshot,
                            mediaVolumePercent = mediaVolumePercent,
                            recentNotifications = recentNotifications,
                            onRefreshSnapshot = viewModel::refreshAccessibilitySnapshot,
                            onToggleFlashlight = viewModel::toggleFlashlight,
                            onVolumeChange = viewModel::setMediaVolumePercent,
                            onReadNotificationsCommand = {
                                viewModel.selectRootTab(OmRoute.HOME)
                                viewModel.runPresetCommand("Mere notifications padho")
                            },
                            onOpenPermissions = { viewModel.navigateTo(OmRoute.PERMISSIONS) },
                            onNavigate = viewModel::navigateTo
                        )

                        OmRoute.AI_BRAIN -> AiBrainScreen(
                            sessionState = sessionState,
                            settings = settings,
                            hasCustomApiKey = hasCustomApiKey,
                            memoryCount = memoryFacts.size,
                            aliasCount = aliases.size,
                            historyCount = commandLogs.size,
                            onAutoRetryChange = viewModel::setAutoRetryFailedSteps,
                            onSpeakProgressChange = viewModel::setSpeakStepProgress,
                            onSaveCustomPersona = viewModel::setCustomSystemPersona,
                            onClearContext = viewModel::clearConversationContext,
                            onNavigate = viewModel::navigateTo,
                            callHistoryCount = callTranscripts.size
                        )

                        OmRoute.SETTINGS -> SettingsScreen(
                            settings = settings,
                            hasCustomApiKey = hasCustomApiKey,
                            deviceSecurityStatus = deviceSecurityStatus,
                            onUserDisplayNameSave = viewModel::setUserDisplayName,
                            onLanguageModeChange = viewModel::setLanguageMode,
                            onConfirmSensitiveChange = viewModel::setConfirmSensitiveActions,
                            onLowRamModeChange = viewModel::setLowRamPerformanceMode,
                            onNavigate = viewModel::navigateTo
                        )

                        OmRoute.API_MANAGER -> ApiManagerScreen(
                            settings = settings,
                            hasCustomKey = hasCustomApiKey,
                            maskedKey = maskedApiKey,
                            verifyStatus = apiKeyVerifyStatus,
                            isVerifying = isVerifyingApiKey,
                            onProviderModeChange = viewModel::setAiProviderMode,
                            onModelSelected = viewModel::setCustomGeminiModel,
                            onSaveAndVerifyKey = viewModel::saveAndVerifyApiKey,
                            onClearKey = viewModel::clearSavedApiKey,
                            onBack = viewModel::navigateBack,
                            hasElevenLabsKey = hasElevenLabsKey,
                            maskedElevenLabsKey = maskedElevenLabsKey,
                            elevenLabsVoiceId = settings.elevenLabsVoiceId,
                            elevenLabsSttModel = settings.elevenLabsSttModel,
                            elevenLabsVerifyStatus = elevenLabsVerifyStatus,
                            isVerifyingElevenLabs = isVerifyingElevenLabs,
                            onSaveElevenLabsKey = viewModel::saveAndVerifyElevenLabsKey,
                            onClearElevenLabsKey = viewModel::clearSavedElevenLabsKey,
                            onSaveElevenLabsVoiceId = viewModel::setElevenLabsVoiceId,
                            onSelectElevenLabsSttModel = viewModel::setElevenLabsSttModel
                        )

                        OmRoute.COMMAND_HISTORY -> CommandHistoryScreen(
                            logs = commandLogs,
                            frequentCommands = frequentCommands,
                            onReplayCommand = { cmd ->
                                viewModel.selectRootTab(OmRoute.HOME)
                                viewModel.runPresetCommand(cmd)
                            },
                            onClearHistory = viewModel::clearCommandHistory,
                            onBack = viewModel::navigateBack
                        )

                        OmRoute.CONTACT_ALIASES -> ContactAliasesScreen(
                            aliases = aliases,
                            onAddAlias = viewModel::saveAlias,
                            onDeleteAlias = viewModel::deleteAlias,
                            onBack = viewModel::navigateBack
                        )

                        OmRoute.MEMORY -> MemoryScreen(
                            memoryFacts = memoryFacts,
                            voiceShortcuts = voiceShortcuts,
                            onAddMemory = viewModel::saveMemoryFact,
                            onDeleteMemory = viewModel::deleteMemoryFact,
                            onAddShortcut = viewModel::saveVoiceShortcut,
                            onDeleteShortcut = viewModel::deleteVoiceShortcut,
                            onRunShortcut = { cmd ->
                                viewModel.selectRootTab(OmRoute.HOME)
                                viewModel.runPresetCommand(cmd)
                            },
                            onClearAllMemory = viewModel::clearAllMemoryAndShortcuts,
                            onBack = viewModel::navigateBack
                        )

                        OmRoute.PERMISSIONS -> PermissionsScreen(
                            sessionState = sessionState,
                            hasMicPermission = hasMicPermission,
                            hasNotificationPermission = hasNotificationPermission,
                            hasOverlayPermission = hasOverlayPermission,
                            isBatteryOptimizationIgnored = isBatteryOptIgnored,
                            onRequestMicPermission = requestMic,
                            onRequestNotificationPermission = requestNotifications,
                            onRequestOverlayPermission = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            },
                            onRequestAccessibilitySetup = viewModel::requestAccessibilitySetup,
                            onRequestNotificationListenerSetup = viewModel::requestNotificationListenerSetup,
                            onOpenBatterySettings = {
                                OmSystemActions.openSettingsScreen(context, "battery")
                            },
                            onBack = viewModel::navigateBack,
                            hasCallPermission = hasCallPhonePermission,
                            hasContactsPermission = hasContactsPermission,
                            hasPhoneStatePermission = hasPhoneStatePermission,
                            onRequestCallPermissions = requestCallPermissions
                        )

                        OmRoute.DEVICE_SECURITY -> DeviceSecurityScreen(
                            settings = settings,
                            securityStatus = deviceSecurityStatus,
                            authTestFeedback = authTestFeedback,
                            onAuthMethodSelected = viewModel::setPreferredAuthMethod,
                            onRequireAuthSensitiveChange = viewModel::setRequireAuthForSensitiveActions,
                            onTestSystemAuth = {
                                viewModel.testSystemAuthentication { intent ->
                                    legacyCredentialLauncher.launch(intent)
                                }
                            },
                            onOpenSecuritySettings = viewModel::openAndroidSecuritySettings,
                            onBack = viewModel::navigateBack
                        )

                        OmRoute.CALL_AGENT -> CallConversationScreen(
                            callState = callState,
                            userDisplayName = settings.userDisplayName,
                            aliases = aliases,
                            callTranscripts = callTranscripts,
                            hasCallPermission = hasCallPhonePermission,
                            hasContactsPermission = hasContactsPermission,
                            hasPhoneStatePermission = hasPhoneStatePermission,
                            hasMicPermission = hasMicPermission,
                            onRequestCallPermissions = requestCallPermissions,
                            onStartQuickCall = { contactQuery, message ->
                                viewModel.startQuickAiCall(contactQuery, message) { intent ->
                                    legacyCredentialLauncher.launch(intent)
                                }
                            },
                            onSpeakIntro = viewModel::speakCallIntro,
                            onConfirmRecipientAndDeliver = viewModel::confirmCallRecipientAndDeliver,
                            onToggleSpeakerphone = viewModel::toggleCallSpeakerphone,
                            onStartListeningReply = viewModel::startCallTranscriptListening,
                            onStopListeningReply = viewModel::stopCallTranscriptListening,
                            onFinishAndSummarize = viewModel::finishCallSession,
                            onDeleteTranscript = viewModel::deleteCallTranscript,
                            onClearAllTranscripts = viewModel::clearAllCallTranscripts,
                            onBack = viewModel::navigateBack
                        )
                    }
                }
            }
        }

        // In-app fallback floating popup card when system overlay service is not active
        val showInAppPopup = sessionState.isOverlayVisible &&
            settings.floatingOverlayEnabled &&
            !(sessionState.isWakeServiceRunning && hasOverlayPermission)

        AnimatedVisibility(
            visible = showInAppPopup,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            OmFloatingPopupCard(
                sessionState = sessionState,
                languageMode = settings.languageMode,
                lowRamMode = settings.lowRamPerformanceMode,
                onSelectLanguage = viewModel::setLanguageMode,
                onMicClick = {
                    viewModel.onOrbClicked(
                        hasMicPermission = hasMicPermission,
                        onRequestMic = requestMic
                    )
                },
                onStopClick = viewModel::emergencyStop,
                onDismissClick = viewModel::dismissFloatingOverlay,
                onSubmitTypedCommand = { cmd ->
                    OmCommandCoordinator.submitCommandAsync(context.applicationContext, cmd)
                },
                onConfirmSensitive = viewModel::confirmSensitiveAction,
                onInteractionStarted = viewModel::cancelOverlayAutoMinimize
            )
        }
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAccessibilityDisclosure,
            title = { Text(stringResource(R.string.accessibility_disclosure_title)) },
            text = { Text(stringResource(R.string.accessibility_disclosure_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmAccessibilityDisclosure()
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    modifier = Modifier.testTag("confirm_accessibility_disclosure_button")
                ) {
                    Text(stringResource(R.string.accessibility_disclosure_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissAccessibilityDisclosure,
                    modifier = Modifier.testTag("cancel_accessibility_disclosure_button")
                ) {
                    Text(stringResource(R.string.accessibility_disclosure_cancel))
                }
            }
        )
    }

    if (showNotificationDisclosure) {
        AlertDialog(
            onDismissRequest = viewModel::dismissNotificationListenerSetup,
            title = { Text(stringResource(R.string.notification_disclosure_title)) },
            text = { Text(stringResource(R.string.notification_disclosure_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissNotificationListenerSetup()
                        OmSystemActions.openSettingsScreen(context, "notification")
                    },
                    modifier = Modifier.testTag("confirm_notification_disclosure_button")
                ) {
                    Text(stringResource(R.string.notification_disclosure_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissNotificationListenerSetup) {
                    Text(stringResource(R.string.accessibility_disclosure_cancel))
                }
            }
        )
    }
}

@Composable
private fun OmBottomNavBar(
    currentRoute: OmRoute,
    onSelectRoute: (OmRoute) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.navigationBarsPadding()
    ) {
        RootNavRoutes.forEach { route ->
            val selected = currentRoute == route
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectRoute(route) },
                icon = {
                    Icon(
                        imageVector = routeIcon(route, selected),
                        contentDescription = routeLabel(route)
                    )
                },
                label = { Text(routeLabel(route), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.testTag("nav_tab_${route.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun OmSideNavRail(
    currentRoute: OmRoute,
    onSelectRoute: (OmRoute) -> Unit
) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
        RootNavRoutes.forEach { route ->
            val selected = currentRoute == route
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectRoute(route) },
                icon = {
                    Icon(
                        imageVector = routeIcon(route, selected),
                        contentDescription = routeLabel(route)
                    )
                },
                label = { Text(routeLabel(route)) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.testTag("rail_tab_${route.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun routeLabel(route: OmRoute): String = when (route) {
    OmRoute.HOME -> stringResource(R.string.nav_home)
    OmRoute.VOICE_CONTROL -> stringResource(R.string.nav_voice)
    OmRoute.AUTOMATION_CENTER -> stringResource(R.string.nav_automation)
    OmRoute.AI_BRAIN -> stringResource(R.string.nav_brain)
    OmRoute.SETTINGS -> stringResource(R.string.nav_system)
    else -> route.title
}

private fun routeIcon(route: OmRoute, selected: Boolean) = when (route) {
    OmRoute.HOME -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    OmRoute.VOICE_CONTROL -> if (selected) Icons.Filled.GraphicEq else Icons.Outlined.GraphicEq
    OmRoute.AUTOMATION_CENTER -> if (selected) Icons.Filled.Bolt else Icons.Outlined.Bolt
    OmRoute.AI_BRAIN -> if (selected) Icons.Filled.Psychology else Icons.Outlined.Psychology
    else -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
}
