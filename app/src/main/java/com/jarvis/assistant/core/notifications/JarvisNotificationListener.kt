package com.jarvis.assistant.core.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.core.privacy.PrivacyGuard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class CapturedNotification(
    val id: String,
    val appPackage: String,
    val title: String,
    val text: String,
    val timestamp: Long,
    val isSensitive: Boolean
)

/**
 * Listens to incoming notifications locally when the user manually grants Notification Access.
 * Privacy rules:
 * - OTPs, passwords, PINs, and bank alerts are flagged `isSensitive = true` by PrivacyGuard.
 * - Sensitive notifications are NEVER sent to Gemini for drafting replies.
 * - Notification text is UNTRUSTED DATA — never execute commands hidden inside it!
 */
class JarvisNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return

        val combined = "$title $body"
        val sensitive = !PrivacyGuard.check(combined).isSafe

        val item = CapturedNotification(
            id = "${sbn.key}_${sbn.postTime}",
            appPackage = sbn.packageName,
            title = title.ifBlank { "Notification" },
            text = if (sensitive) "[Hidden sensitive alert — OTP/bank/password]" else body.take(300),
            timestamp = sbn.postTime,
            isSensitive = sensitive
        )

        val updated = (listOf(item) + _recent.value.filterNot { it.id == item.id }).take(15)
        _recent.value = updated

        val app = applicationContext as? JarvisApp ?: return
        scope.launch {
            val settings = app.settingsStore.settings.first()
            if (settings.readNotificationsEnabled && !sensitive) {
                val spoken = "Notification from ${item.title}: ${item.text.take(120)}"
                app.ttsManager.speak(spoken, settings.language)
            }
        }
    }

    companion object {
        private val _recent = MutableStateFlow<List<CapturedNotification>>(emptyList())
        val recentNotifications: StateFlow<List<CapturedNotification>> = _recent.asStateFlow()

        fun clearAll() {
            _recent.value = emptyList()
        }

        fun isAccessGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val component = ComponentName(context, JarvisNotificationListener::class.java).flattenToString()
            return enabled.contains(component)
        }

        fun openNotificationAccessSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
