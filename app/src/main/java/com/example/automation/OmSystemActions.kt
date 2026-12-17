package com.example.automation

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log

private const val TAG = "OmSystemActions"

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

object OmSystemActions {

    private var torchEnabled = false

    private val knownAppAliases = mapOf(
        "whatsapp" to "com.whatsapp",
        "whatsapp business" to "com.whatsapp.w4b",
        "instagram" to "com.instagram.android",
        "insta" to "com.instagram.android",
        "youtube" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "browser" to "com.android.chrome",
        "maps" to "com.google.android.apps.maps",
        "google maps" to "com.google.android.apps.maps",
        "spotify" to "com.spotify.music",
        "settings" to "com.android.settings"
    )

    fun getInstalledLauncherApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm).toString().trim()
            if (label.isBlank()) null else InstalledAppInfo(label = label, packageName = pkg)
        }.distinctBy { it.packageName }
    }

    fun launchApp(context: Context, packageNameHint: String, appNameHints: List<String>): Boolean {
        val pm = context.packageManager
        val candidates = mutableListOf<String>()
        if (packageNameHint.isNotBlank()) {
            candidates.add(packageNameHint.trim())
        }
        for (hint in appNameHints) {
            val lower = hint.trim().lowercase()
            knownAppAliases[lower]?.let { candidates.add(it) }
        }

        val installed = getInstalledLauncherApps(context)
        for (hint in appNameHints) {
            val lower = hint.trim().lowercase()
            installed.firstOrNull {
                it.label.lowercase() == lower ||
                    it.label.lowercase().contains(lower) ||
                    it.packageName.lowercase().contains(lower)
            }?.let { candidates.add(it.packageName) }
        }

        for (pkg in candidates.distinct()) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                try {
                    context.startActivity(launchIntent)
                    Log.d(TAG, "Launched app: $pkg")
                    return true
                } catch (e: Exception) {
                    Log.e(TAG, "Failed launching $pkg", e)
                }
            }
        }
        return false
    }

    fun dialNumber(context: Context, target: String): Boolean {
        return try {
            val cleaned = target.filter { it.isDigit() || it == '+' }
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:$cleaned")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Dial failed", e)
            false
        }
    }

    fun openWebSearch(context: Context, query: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                val fallback = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            } catch (e: Exception) {
                Log.e(TAG, "Web search failed", e)
                false
            }
        }
    }

    fun setTimer(context: Context, seconds: Int, label: String): Boolean {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Om Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Set timer failed", e)
            false
        }
    }

    fun openSettingsScreen(context: Context, hint: String): Boolean {
        val action = when {
            hint.contains("wifi", true) -> Settings.ACTION_WIFI_SETTINGS
            hint.contains("bluetooth", true) -> Settings.ACTION_BLUETOOTH_SETTINGS
            hint.contains("display", true) || hint.contains("brightness", true) -> Settings.ACTION_DISPLAY_SETTINGS
            hint.contains("sound", true) || hint.contains("volume", true) -> Settings.ACTION_SOUND_SETTINGS
            hint.contains("accessibility", true) -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            hint.contains("battery", true) -> Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            hint.contains("notification", true) -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            hint.contains("security", true) || hint.contains("lock", true) -> Settings.ACTION_SECURITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            Log.e(TAG, "Open settings failed", e)
            false
        }
    }

    fun toggleFlashlight(context: Context, desiredStateHint: String): Boolean {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false

            val nextState = when {
                desiredStateHint.contains("on", true) || desiredStateHint.contains("chalu", true) -> true
                desiredStateHint.contains("off", true) || desiredStateHint.contains("band", true) -> false
                else -> !torchEnabled
            }
            cameraManager.setTorchMode(cameraId, nextState)
            torchEnabled = nextState
            true
        } catch (e: Exception) {
            Log.e(TAG, "Flashlight toggle failed", e)
            false
        }
    }

    fun adjustVolume(context: Context, hint: String): Pair<Boolean, String> {
        return try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val pct = hint.filter { it.isDigit() }.toIntOrNull()
            when {
                pct != null -> {
                    val target = ((pct.coerceIn(0, 100) / 100f) * maxVol).toInt()
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
                    true to "Media volume set to ${pct.coerceIn(0, 100)}%"
                }
                hint.contains("mute", true) || hint.contains("silent", true) -> {
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                    true to "Media muted"
                }
                hint.contains("down", true) || hint.contains("kam", true) || hint.contains("low", true) -> {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    true to "Volume lowered"
                }
                else -> {
                    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    true to "Volume increased"
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Volume adjustment failed", e)
            false to "Volume adjustment unavailable"
        }
    }

    fun getMediaVolumePercent(context: Context): Int {
        return try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            ((current * 100f) / max).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            50
        }
    }

    fun readNotificationsSummary(context: Context): String {
        val list = OmNotificationListenerService.recentNotifications.value
        if (!OmNotificationListenerService.isEnabledInSettings(context)) {
            return "Notification Reader permission enable nahi hai. Permissions screen se Notification Access allow karein."
        }
        if (list.isEmpty()) {
            return "Abhi koi naya unread notification nahi hai."
        }
        return list.take(5).joinToString(" | ") { item ->
            val appShort = item.appPackage.substringAfterLast('.')
            "$appShort: ${item.title} - ${item.body}"
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }
    }
}
