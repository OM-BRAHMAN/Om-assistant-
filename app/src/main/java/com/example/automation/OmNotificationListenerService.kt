package com.example.automation

import android.app.Notification
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.text.TextUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedNotification(
    val key: String,
    val appPackage: String,
    val title: String,
    val body: String,
    val timestampMillis: Long
)

class OmNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshActiveNotifications()
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName || sbn.isOngoing) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val entry = CapturedNotification(
            key = sbn.key,
            appPackage = sbn.packageName,
            title = title,
            body = text,
            timestampMillis = sbn.postTime
        )
        val current = _recentNotifications.value.filterNot { it.key == entry.key }
        _recentNotifications.value = (listOf(entry) + current).take(15)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        _recentNotifications.value = _recentNotifications.value.filterNot { it.key == sbn.key }
    }

    private fun refreshActiveNotifications() {
        try {
            val active = activeNotifications.orEmpty()
                .filter { !it.isOngoing && it.packageName != packageName }
                .mapNotNull { sbn ->
                    val extras = sbn.notification?.extras ?: return@mapNotNull null
                    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                    if (title.isBlank() && text.isBlank()) return@mapNotNull null
                    CapturedNotification(
                        key = sbn.key,
                        appPackage = sbn.packageName,
                        title = title,
                        body = text,
                        timestampMillis = sbn.postTime
                    )
                }
                .take(15)
            _recentNotifications.value = active
        } catch (_: Exception) {
        }
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _recentNotifications = MutableStateFlow<List<CapturedNotification>>(emptyList())
        val recentNotifications: StateFlow<List<CapturedNotification>> = _recentNotifications.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            val full = "${context.packageName}/${OmNotificationListenerService::class.java.name}"
            val short = "${context.packageName}/.automation.OmNotificationListenerService"
            while (splitter.hasNext()) {
                val item = splitter.next()
                if (item.equals(full, true) || item.equals(short, true)) {
                    _isConnected.value = true
                    return true
                }
            }
            return false
        }
    }
}
