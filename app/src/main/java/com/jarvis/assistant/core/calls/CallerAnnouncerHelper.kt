package com.jarvis.assistant.core.calls

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.jarvis.assistant.JarvisApp
import com.jarvis.assistant.core.contacts.ContactHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Announces incoming caller name locally using ContactHelper + TTS when enabled by the user.
 * HONESTY NOTE: Reading incoming phone numbers requires READ_PHONE_STATE and READ_CALL_LOG,
 * which Google Play restricts to default dialer/assistant apps. Fine for personal sideloaded use!
 * Caller names/numbers are NEVER sent to Gemini.
 */
class CallerAnnouncerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (state != TelephonyManager.EXTRA_STATE_RINGING) return

        val app = context.applicationContext as? JarvisApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = app.settingsStore.settings.first()
                if (!settings.announceCallerEnabled) return@launch

                @Suppress("DEPRECATION")
                val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                    ?.trim()
                    .orEmpty()

                val label = if (incomingNumber.isNotBlank() && hasContactsPermission(context)) {
                    resolveNameLocally(context, incomingNumber) ?: incomingNumber
                } else {
                    "an incoming caller"
                }

                app.ttsManager.speak("Incoming call from $label", settings.language)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun resolveNameLocally(context: Context, phoneNumber: String): String? {
        return ContactHelper.findDisplayNameByPhone(context, phoneNumber)
    }

    companion object {
        fun hasPhonePermissions(context: Context): Boolean {
            val phone = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
            val log = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CALL_LOG
            ) == PackageManager.PERMISSION_GRANTED
            return phone && log
        }

        private fun hasContactsPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        }
    }
}
