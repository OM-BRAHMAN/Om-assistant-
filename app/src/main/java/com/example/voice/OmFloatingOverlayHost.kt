package com.example.voice

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.OmLanguageMode
import com.example.data.OmPreferencesRepository
import com.example.data.OmUserSettings
import com.example.ui.components.OmFloatingPopupCard
import com.example.ui.theme.OmJarvisTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "OmFloatingOverlayHost"

class OmFloatingOverlayHost(
    context: Context,
    private val onActivateMic: () -> Unit,
    private val onEmergencyStop: () -> Unit,
    private val onSubmitTypedCommand: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefsRepo = OmPreferencesRepository(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isImeFocused = false

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    fun show() {
        mainHandler.post {
            if (!canDrawOverlays()) {
                Log.d(TAG, "SYSTEM_ALERT_WINDOW not granted; relying on in-app floating sheet.")
                return@post
            }
            if (composeView != null) {
                return@post
            }

            try {
                val owner = OverlayLifecycleOwner().apply {
                    performCreate()
                    performStart()
                    performResume()
                }
                lifecycleOwner = owner

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    } else {
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_PHONE
                    },
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    @Suppress("DEPRECATION")
                    softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                }
                layoutParams = params

                val view = ComposeView(appContext).apply {
                    setViewTreeLifecycleOwner(owner)
                    setViewTreeViewModelStoreOwner(owner)
                    setViewTreeSavedStateRegistryOwner(owner)
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                    setContent {
                        val sessionState by OmCommandCoordinator.sessionState.collectAsState()
                        val userSettings by prefsRepo.settingsFlow.collectAsState(initial = OmUserSettings())

                        OmJarvisTheme {
                            OmFloatingPopupCard(
                                sessionState = sessionState,
                                languageMode = userSettings.languageMode,
                                lowRamMode = userSettings.lowRamPerformanceMode,
                                onSelectLanguage = { mode: OmLanguageMode ->
                                    scope.launch { prefsRepo.setLanguageMode(mode) }
                                },
                                onMicClick = {
                                    OmCommandCoordinator.cancelAutoMinimize()
                                    onActivateMic()
                                },
                                onStopClick = {
                                    onEmergencyStop()
                                },
                                onDismissClick = {
                                    setImeFocusable(false)
                                    OmCommandCoordinator.dismissOverlay()
                                },
                                onSubmitTypedCommand = { cmd ->
                                    setImeFocusable(false)
                                    OmCommandCoordinator.cancelAutoMinimize()
                                    onSubmitTypedCommand(cmd)
                                },
                                onConfirmSensitive = { approved ->
                                    OmCommandCoordinator.resolvePendingConfirmation(approved)
                                },
                                onInputFocusChanged = { focused ->
                                    setImeFocusable(focused)
                                    if (focused) {
                                        OmCommandCoordinator.cancelAutoMinimize()
                                    }
                                },
                                onInteractionStarted = {
                                    OmCommandCoordinator.cancelAutoMinimize()
                                }
                            )
                        }
                    }
                }

                windowManager.addView(view, params)
                composeView = view
                Log.i(TAG, "Floating OM overlay displayed over active app.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to display floating overlay", e)
                dismissImmediate()
            }
        }
    }

    fun dismiss() {
        mainHandler.post { dismissImmediate() }
    }

    private fun setImeFocusable(focusable: Boolean) {
        val view = composeView ?: return
        val params = layoutParams ?: return
        if (isImeFocused == focusable) return
        isImeFocused = focusable

        params.flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }

        try {
            windowManager.updateViewLayout(view, params)
        } catch (e: Exception) {
            Log.w(TAG, "Failed updating overlay IME focusability", e)
        }
    }

    private fun dismissImmediate() {
        isImeFocused = false
        val view = composeView
        if (view != null) {
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
            }
        }
        composeView = null
        layoutParams = null
        lifecycleOwner?.performDestroy()
        lifecycleOwner = null
    }

    fun release() {
        dismissImmediate()
        scope.cancel()
    }
}

private class OverlayLifecycleOwner :
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    fun performCreate() {
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun performStart() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    fun performResume() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun performDestroy() {
        runCatching {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
    }
}
