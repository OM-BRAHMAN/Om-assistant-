package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.ai.AutomationStep
import com.example.ai.AutomationStepType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "OmAccessibilityService"

class OmAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        Log.i(TAG, "OmAccessibilityService connected and ready.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Live inspection is performed on demand during automation step execution.
    }

    override fun onInterrupt() {
        Log.w(TAG, "OmAccessibilityService interrupted.")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
    }

    fun captureScreenSummary(): String {
        val activePkg = rootInActiveWindow?.packageName?.toString() ?: "unknown"
        val nodes = collectAllWindowNodes()
        val labels = nodes.asSequence()
            .filter { it.isVisibleToUser }
            .mapNotNull { node ->
                val text = node.text?.toString()?.trim().orEmpty()
                val desc = node.contentDescription?.toString()?.trim().orEmpty()
                when {
                    text.isNotEmpty() -> text.take(40)
                    desc.isNotEmpty() -> desc.take(40)
                    node.isEditable -> "[Editable Input]"
                    else -> null
                }
            }
            .distinct()
            .take(25)
            .toList()
        return "Foreground Package: $activePkg | Visible UI: ${labels.joinToString(", ")}"
    }

    suspend fun executeStep(step: AutomationStep): Pair<Boolean, String> {
        return when (step.stepType) {
            AutomationStepType.OPEN_APP -> {
                val ok = OmSystemActions.launchApp(this, step.packageName, step.targetHints)
                if (ok) true to "Opened ${step.targetHints.firstOrNull() ?: step.packageName}"
                else false to "Could not find app ${step.targetHints.firstOrNull() ?: step.packageName}"
            }

            AutomationStepType.WAIT_MS -> {
                delay(step.waitMillis.coerceIn(200L, 6000L))
                true to "Waited ${step.waitMillis}ms"
            }

            AutomationStepType.CLICK_TARGET -> {
                clickWithRetry(step.targetHints, timeoutMs = step.waitMillis.coerceIn(1500L, 6000L))
            }

            AutomationStepType.TYPE_TEXT -> {
                typeTextWithRetry(
                    text = step.inputText,
                    hints = step.targetHints,
                    timeoutMs = step.waitMillis.coerceIn(1500L, 6000L)
                )
            }

            AutomationStepType.PRESS_SEND_OR_SEARCH -> {
                pressSendOrSearch(step.targetHints)
            }

            AutomationStepType.SCROLL_DOWN -> {
                val ok = performVerticalSwipe(scrollDown = true)
                delay(450L)
                ok to if (ok) "Scrolled down" else "Scroll gesture failed"
            }

            AutomationStepType.SCROLL_UP -> {
                val ok = performVerticalSwipe(scrollDown = false)
                delay(450L)
                ok to if (ok) "Scrolled up" else "Scroll gesture failed"
            }

            AutomationStepType.NAVIGATE_BACK -> {
                val ok = performGlobalAction(GLOBAL_ACTION_BACK)
                ok to if (ok) "Navigated back" else "Back action failed"
            }

            AutomationStepType.NAVIGATE_HOME -> {
                val ok = performGlobalAction(GLOBAL_ACTION_HOME)
                ok to if (ok) "Returned home" else "Home action failed"
            }

            AutomationStepType.DIAL_CALL, AutomationStepType.AI_VOICE_CALL -> {
                val target = step.inputText.ifBlank { step.targetHints.firstOrNull().orEmpty() }
                val ok = OmSystemActions.dialNumber(this, target)
                ok to if (ok) "Opened dialer for $target" else "Could not open dialer"
            }

            AutomationStepType.WEB_SEARCH -> {
                val q = step.inputText.ifBlank { step.targetHints.firstOrNull().orEmpty() }
                val ok = OmSystemActions.openWebSearch(this, q)
                ok to if (ok) "Searching web for $q" else "Could not start web search"
            }

            AutomationStepType.SET_TIMER -> {
                val seconds = step.waitMillis.toInt().div(1000).coerceAtLeast(10)
                val ok = OmSystemActions.setTimer(this, seconds, step.inputText)
                ok to if (ok) "Opening timer (${seconds}s)" else "Could not set timer"
            }

            AutomationStepType.TOGGLE_FLASHLIGHT -> {
                val ok = OmSystemActions.toggleFlashlight(this, step.inputText)
                ok to if (ok) "Toggled flashlight" else "Flashlight unavailable on device"
            }

            AutomationStepType.OPEN_SETTINGS -> {
                val ok = OmSystemActions.openSettingsScreen(this, step.inputText)
                ok to if (ok) "Opened settings" else "Could not open settings"
            }

            AutomationStepType.CONTROL_VOLUME -> {
                OmSystemActions.adjustVolume(this, step.inputText)
            }

            AutomationStepType.READ_NOTIFICATIONS -> {
                val summary = OmSystemActions.readNotificationsSummary(this)
                true to summary
            }
        }
    }

    private suspend fun clickWithRetry(hints: List<String>, timeoutMs: Long): Pair<Boolean, String> {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() <= deadline) {
            val node = findBestTargetNode(hints, preferEditable = false)
            if (node != null) {
                val clicked = performClickOrTap(node)
                if (clicked) {
                    return true to "Tapped ${describeNode(node)}"
                }
            }
            delay(300L)
        }
        return false to "Target not found on screen (${hints.firstOrNull().orEmpty()})"
    }

    private suspend fun typeTextWithRetry(
        text: String,
        hints: List<String>,
        timeoutMs: Long
    ): Pair<Boolean, String> {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() <= deadline) {
            val allNodes = collectAllWindowNodes()
            val candidate = findBestTargetNodeFromList(allNodes, hints, preferEditable = true)
                ?: findFocusedOrFirstEditable(allNodes)

            if (candidate != null) {
                val editable = findEditableDescendantOrSelf(candidate) ?: candidate
                if (!editable.isFocused) {
                    editable.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                    performClickOrTap(editable)
                    delay(250L)
                }

                val refreshed = findFocusedOrFirstEditable(collectAllWindowNodes()) ?: editable
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
                }
                if (refreshed.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                    return true to "Typed \"$text\""
                }
            }
            delay(300L)
        }
        return false to "Input field not found for \"$text\""
    }

    private suspend fun pressSendOrSearch(hints: List<String>): Pair<Boolean, String> {
        val allNodes = collectAllWindowNodes()
        val focused = allNodes.firstOrNull { it.isFocused && it.isEditable }
            ?: findFocusedOrFirstEditable(allNodes)

        if (focused != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) {
                return true to "Submitted via keyboard action"
            }
        }

        val submitHints = hints + listOf("Send", "Post", "Search", "Submit", "Done", "Go")
        val button = findBestTargetNodeFromList(allNodes, submitHints, preferEditable = false)
        if (button != null && performClickOrTap(button)) {
            return true to "Tapped ${describeNode(button)}"
        }
        delay(200L)
        return false to "Could not trigger send or search"
    }

    private fun collectAllWindowNodes(): List<AccessibilityNodeInfo> {
        val activeRoot = rootInActiveWindow
        val activePkg = activeRoot?.packageName?.toString()
        val roots = mutableListOf<AccessibilityNodeInfo>()
        try {
            windows?.forEach { window ->
                val root = window.root ?: return@forEach
                val rootPkg = root.packageName?.toString()
                val isOwnOverlay = rootPkg == packageName && activePkg != null && activePkg != packageName
                if (!isOwnOverlay) {
                    roots.add(root)
                }
            }
        } catch (_: Exception) {
        }
        activeRoot?.let { active ->
            val activeIsOwnOverlay = active.packageName?.toString() == packageName &&
                roots.any { it.packageName?.toString() != packageName }
            if (!activeIsOwnOverlay && roots.none { it == active }) {
                roots.add(active)
            }
        }

        val collected = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        roots.forEach { queue.add(it) }

        while (queue.isNotEmpty() && collected.size < 450) {
            val current = queue.removeFirst()
            collected.add(current)
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        return collected
    }

    private fun findBestTargetNode(hints: List<String>, preferEditable: Boolean): AccessibilityNodeInfo? {
        val allNodes = collectAllWindowNodes()
        return findBestTargetNodeFromList(allNodes, hints, preferEditable)
    }

    private fun findBestTargetNodeFromList(
        nodes: List<AccessibilityNodeInfo>,
        hints: List<String>,
        preferEditable: Boolean
    ): AccessibilityNodeInfo? {
        if (nodes.isEmpty()) return null

        for (rawHint in hints) {
            val upper = rawHint.trim().uppercase()
            when (upper) {
                "EDITABLE_FIELD" -> findFocusedOrFirstEditable(nodes)?.let { return it }
                "FIRST_VIDEO_OR_REEL" -> findFirstMediaTile(nodes)?.let { return it }
                "FIRST_SEARCH_RESULT" -> findFirstSearchResult(nodes)?.let { return it }
                "SEND_BUTTON" -> findBestTargetNodeFromList(nodes, listOf("send", "post", "submit"), preferEditable)?.let { return it }
            }
        }

        val cleanedHints = hints.map { it.trim() }.filter {
            it.isNotEmpty() &&
                !it.equals("FIRST_VIDEO_OR_REEL", true) &&
                !it.equals("FIRST_SEARCH_RESULT", true) &&
                !it.equals("EDITABLE_FIELD", true) &&
                !it.equals("SEND_BUTTON", true)
        }
        if (cleanedHints.isEmpty()) return null

        var bestNode: AccessibilityNodeInfo? = null
        var bestScore = 0

        for (node in nodes) {
            if (!node.isVisibleToUser) continue
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val viewId = node.viewIdResourceName?.trim().orEmpty()
            val isClickableOrEditable = if (preferEditable) {
                node.isEditable || node.className?.toString()?.contains("EditText", true) == true
            } else {
                node.isClickable || hasClickableAncestor(node)
            }

            for (hint in cleanedHints) {
                var score = 0
                if (text.equals(hint, ignoreCase = true)) score += 100
                if (desc.equals(hint, ignoreCase = true)) score += 95
                if (viewId.endsWith(hint, ignoreCase = true)) score += 90
                if (score == 0 && text.contains(hint, ignoreCase = true)) score += 65
                if (score == 0 && desc.contains(hint, ignoreCase = true)) score += 60
                if (score == 0 && viewId.contains(hint, ignoreCase = true)) score += 50

                if (score > 0 && isClickableOrEditable) score += 25
                if (score > bestScore) {
                    bestScore = score
                    bestNode = node
                }
            }
        }
        return bestNode
    }

    private fun findFocusedOrFirstEditable(nodes: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? {
        return nodes.firstOrNull { it.isVisibleToUser && it.isFocused && it.isEditable }
            ?: nodes.firstOrNull {
                it.isVisibleToUser &&
                    (it.isEditable || it.className?.toString()?.contains("EditText", true) == true)
            }
    }

    private fun findEditableDescendantOrSelf(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable || node.className?.toString()?.contains("EditText", true) == true) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findEditableDescendantOrSelf(child)?.let { return it }
        }
        return null
    }

    private fun findFirstMediaTile(nodes: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? {
        val rect = Rect()
        val dm = resources.displayMetrics
        val minTop = (dm.heightPixels * 0.22f).toInt()
        val maxTop = (dm.heightPixels * 0.85f).toInt()

        val mediaCandidates = nodes.filter { node ->
            if (!node.isVisibleToUser) return@filter false
            node.getBoundsInScreen(rect)
            val desc = node.contentDescription?.toString().orEmpty()
            val viewId = node.viewIdResourceName.orEmpty()
            val looksLikeMedia = desc.contains("reel", true) ||
                desc.contains("video", true) ||
                desc.contains("post", true) ||
                viewId.contains("media", true) ||
                viewId.contains("clips", true) ||
                viewId.contains("reel", true) ||
                viewId.contains("thumbnail", true)
            val reasonableTile = rect.width() >= 140 && rect.height() >= 140 && rect.top in minTop..maxTop
            (node.isClickable || hasClickableAncestor(node)) && (looksLikeMedia || reasonableTile)
        }

        return mediaCandidates.firstOrNull { node ->
            val desc = node.contentDescription?.toString().orEmpty()
            desc.contains("reel", true) || desc.contains("video", true)
        } ?: mediaCandidates.firstOrNull()
    }

    private fun findFirstSearchResult(nodes: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? {
        val dm = resources.displayMetrics
        val minTop = (dm.heightPixels * 0.14f).toInt()
        val maxBottom = (dm.heightPixels * 0.78f).toInt()
        val rect = Rect()

        return nodes.firstOrNull { node ->
            if (!node.isVisibleToUser || node.isEditable) return@firstOrNull false
            node.getBoundsInScreen(rect)
            val hasLabel = !node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank()
            val clickable = node.isClickable || hasClickableAncestor(node)
            clickable && hasLabel && rect.top >= minTop && rect.bottom <= maxBottom && rect.height() in 60..420
        }
    }

    private fun hasClickableAncestor(node: AccessibilityNodeInfo): Boolean {
        var parent = node.parent
        var depth = 0
        while (parent != null && depth < 4) {
            if (parent.isClickable) return true
            parent = parent.parent
            depth++
        }
        return false
    }

    private fun performClickOrTap(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 4) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            current = current.parent
            depth++
        }

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            return dispatchTapGesture(rect.centerX().toFloat(), rect.centerY().toFloat())
        }
        return false
    }

    private fun dispatchTapGesture(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun performVerticalSwipe(scrollDown: Boolean): Boolean {
        val dm = resources.displayMetrics
        val x = dm.widthPixels * 0.5f
        val startY = if (scrollDown) dm.heightPixels * 0.72f else dm.heightPixels * 0.28f
        val endY = if (scrollDown) dm.heightPixels * 0.26f else dm.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun describeNode(node: AccessibilityNodeInfo): String {
        val t = node.text?.toString()?.take(24)
        val d = node.contentDescription?.toString()?.take(24)
        return when {
            !t.isNullOrBlank() -> "\"$t\""
            !d.isNullOrBlank() -> "\"$d\""
            else -> "element"
        }
    }

    companion object {
        @Volatile
        var instance: OmAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isAccessibilityEnabledInSettings(context: Context): Boolean {
            if (instance != null) {
                _isConnected.value = true
                return true
            }
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val colonSplitter = TextUtils.SimpleStringSplitter(':')
            colonSplitter.setString(enabledServices)
            val expected = "${context.packageName}/${OmAccessibilityService::class.java.name}"
            val shortExpected = "${context.packageName}/.automation.OmAccessibilityService"
            while (colonSplitter.hasNext()) {
                val component = colonSplitter.next()
                if (component.equals(expected, ignoreCase = true) ||
                    component.equals(shortExpected, ignoreCase = true)
                ) {
                    return true
                }
            }
            return false
        }
    }
}
