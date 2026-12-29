package com.jarvis.assistant.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.personality.PersonalityMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_settings"
)

data class UserSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val speechRate: Float = 1.0f,
    val autoSpeakReplies: Boolean = true,
    val privacyNoticeAccepted: Boolean = false,
    val lastConversationId: Long? = null,
    val voiceByLanguage: Map<AppLanguage, String> = emptyMap(),
    // Phase 6 preferences
    val personalityMode: PersonalityMode = PersonalityMode.FRIENDLY,
    val customWakeReply: String = "Yes, boss!",
    val announceCallerEnabled: Boolean = false,
    val readNotificationsEnabled: Boolean = false,
    val chargingGreetingEnabled: Boolean = true,
    val lowBatteryAlertEnabled: Boolean = true,
    val stepBaselineDay: String = "",
    val stepBaselineCount: Long = -1L,
    val locationRemindersJson: String = "[]",
    // Phase 7 preferences
    val appLockEnabled: Boolean = false,
    val conversationModeEnabled: Boolean = false,
    val voiceIdConvenienceOnly: Boolean = false,
    val emergencyContactsJson: String = "[]",
    val privateNotesJson: String = "[]",
    val smartHomeUrl: String = "",
    val laptopSyncUrl: String = ""
) {
    fun preferredVoiceFor(language: AppLanguage): String? = voiceByLanguage[language]
}

/**
 * Preferences DataStore for lightweight user settings.
 * Each language remembers its own preferred TTS voice.
 */
class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val PRIVACY_ACCEPTED = booleanPreferencesKey("privacy_notice_accepted")
        val LAST_CONVERSATION_ID = longPreferencesKey("last_conversation_id")

        // Phase 6 keys
        val PERSONALITY = stringPreferencesKey("personality_mode")
        val WAKE_REPLY = stringPreferencesKey("custom_wake_reply")
        val ANNOUNCE_CALLER = booleanPreferencesKey("announce_caller_enabled")
        val READ_NOTIFS = booleanPreferencesKey("read_notifications_enabled")
        val CHARGING_GREETING = booleanPreferencesKey("charging_greeting_enabled")
        val LOW_BATTERY_ALERT = booleanPreferencesKey("low_battery_alert_enabled")
        val STEP_BASELINE_DAY = stringPreferencesKey("step_baseline_day")
        val STEP_BASELINE_COUNT = longPreferencesKey("step_baseline_count")
        val LOCATION_REMINDERS_JSON = stringPreferencesKey("location_reminders_json")

        // Phase 7 keys
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val CONVERSATION_MODE = booleanPreferencesKey("conversation_mode_enabled")
        val VOICE_ID_CONVENIENCE = booleanPreferencesKey("voice_id_convenience_only")
        val EMERGENCY_CONTACTS_JSON = stringPreferencesKey("emergency_contacts_json")
        val PRIVATE_NOTES_JSON = stringPreferencesKey("private_notes_json")
        val SMART_HOME_URL = stringPreferencesKey("smart_home_url")
        val LAPTOP_SYNC_URL = stringPreferencesKey("laptop_sync_url")

        fun voiceFor(language: AppLanguage) =
            stringPreferencesKey("voice_${language.bcp47Tag}")
    }

    val settings: Flow<UserSettings> = context.jarvisDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val voices = AppLanguage.entries.mapNotNull { lang ->
                prefs[Keys.voiceFor(lang)]?.let { lang to it }
            }.toMap()

            UserSettings(
                language = AppLanguage.fromTag(prefs[Keys.LANGUAGE_TAG]),
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
                autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
                privacyNoticeAccepted = prefs[Keys.PRIVACY_ACCEPTED] ?: false,
                lastConversationId = prefs[Keys.LAST_CONVERSATION_ID]?.takeIf { it > 0L },
                voiceByLanguage = voices,
                personalityMode = PersonalityMode.fromId(prefs[Keys.PERSONALITY]),
                customWakeReply = prefs[Keys.WAKE_REPLY]?.takeIf { it.isNotBlank() } ?: "Yes, boss!",
                announceCallerEnabled = prefs[Keys.ANNOUNCE_CALLER] ?: false,
                readNotificationsEnabled = prefs[Keys.READ_NOTIFS] ?: false,
                chargingGreetingEnabled = prefs[Keys.CHARGING_GREETING] ?: true,
                lowBatteryAlertEnabled = prefs[Keys.LOW_BATTERY_ALERT] ?: true,
                stepBaselineDay = prefs[Keys.STEP_BASELINE_DAY] ?: "",
                stepBaselineCount = prefs[Keys.STEP_BASELINE_COUNT] ?: -1L,
                locationRemindersJson = prefs[Keys.LOCATION_REMINDERS_JSON] ?: "[]",
                appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
                conversationModeEnabled = prefs[Keys.CONVERSATION_MODE] ?: false,
                voiceIdConvenienceOnly = prefs[Keys.VOICE_ID_CONVENIENCE] ?: false,
                emergencyContactsJson = prefs[Keys.EMERGENCY_CONTACTS_JSON] ?: "[]",
                privateNotesJson = prefs[Keys.PRIVATE_NOTES_JSON] ?: "[]",
                smartHomeUrl = prefs[Keys.SMART_HOME_URL] ?: "",
                laptopSyncUrl = prefs[Keys.LAPTOP_SYNC_URL] ?: ""
            )
        }

    suspend fun setLanguage(language: AppLanguage) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_TAG] = language.bcp47Tag
        }
    }

    suspend fun setVoiceForLanguage(language: AppLanguage, voiceName: String) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.voiceFor(language)] = voiceName
        }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.SPEECH_RATE] = rate
        }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK] = enabled
        }
    }

    suspend fun setPrivacyNoticeAccepted(accepted: Boolean) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.PRIVACY_ACCEPTED] = accepted
        }
    }

    suspend fun setLastConversationId(conversationId: Long?) {
        context.jarvisDataStore.edit { prefs ->
            if (conversationId == null || conversationId <= 0L) {
                prefs.remove(Keys.LAST_CONVERSATION_ID)
            } else {
                prefs[Keys.LAST_CONVERSATION_ID] = conversationId
            }
        }
    }

    suspend fun setPersonalityMode(mode: PersonalityMode) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.PERSONALITY] = mode.id }
    }

    suspend fun setCustomWakeReply(reply: String) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.WAKE_REPLY] = reply.trim().ifBlank { "Yes, boss!" }
        }
    }

    suspend fun setAnnounceCallerEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.ANNOUNCE_CALLER] = enabled }
    }

    suspend fun setReadNotificationsEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.READ_NOTIFS] = enabled }
    }

    suspend fun setChargingGreetingEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.CHARGING_GREETING] = enabled }
    }

    suspend fun setLowBatteryAlertEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.LOW_BATTERY_ALERT] = enabled }
    }

    suspend fun setStepBaseline(day: String, sensorCount: Long) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.STEP_BASELINE_DAY] = day
            prefs[Keys.STEP_BASELINE_COUNT] = sensorCount
        }
    }

    suspend fun setLocationRemindersJson(json: String) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.LOCATION_REMINDERS_JSON] = json }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.APP_LOCK] = enabled }
    }

    suspend fun setConversationModeEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.CONVERSATION_MODE] = enabled }
    }

    suspend fun setVoiceIdConvenienceOnly(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.VOICE_ID_CONVENIENCE] = enabled }
    }

    suspend fun setEmergencyContactsJson(json: String) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.EMERGENCY_CONTACTS_JSON] = json }
    }

    suspend fun setPrivateNotesJson(json: String) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.PRIVATE_NOTES_JSON] = json }
    }

    suspend fun setSmartHomeUrl(url: String) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.SMART_HOME_URL] = url.trim() }
    }

    suspend fun setLaptopSyncUrl(url: String) {
        context.jarvisDataStore.edit { prefs -> prefs[Keys.LAPTOP_SYNC_URL] = url.trim() }
    }
}
