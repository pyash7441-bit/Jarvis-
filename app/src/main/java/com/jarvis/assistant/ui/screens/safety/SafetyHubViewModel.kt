package com.jarvis.assistant.ui.screens.safety

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.core.backup.BackupExportHelper
import com.jarvis.assistant.core.safety.EmergencyContact
import com.jarvis.assistant.core.safety.FindPhoneHelper
import com.jarvis.assistant.core.safety.SosEmergencyHelper
import com.jarvis.assistant.core.security.PrivateNote
import com.jarvis.assistant.core.security.PrivateNotesHelper
import com.jarvis.assistant.core.sync.LocalWebhookHelper
import com.jarvis.assistant.core.wakeword.WakeWordService
import com.jarvis.assistant.data.local.JarvisDatabase
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.data.preferences.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

enum class SafetySection(val label: String) {
    WAKE("Wake Word"),
    SAFETY("SOS & Find"),
    VAULT("Vault"),
    ADVANCED("Advanced")
}

data class SafetyUiState(
    val activeSection: SafetySection = SafetySection.SAFETY,
    val statusMessage: String? = null,
    val sosCountdownSeconds: Int? = null,
    val vaultUnlocked: Boolean = false,
    val isBusy: Boolean = false
)

class SafetyHubViewModel(
    private val appContext: Context,
    private val database: JarvisDatabase,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(SafetyUiState())
    val uiState: StateFlow<SafetyUiState> = _uiState.asStateFlow()

    val settings: StateFlow<UserSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val isWakeServiceRunning: StateFlow<Boolean> = WakeWordService.isRunning
    val isFindPhoneRinging: StateFlow<Boolean> = FindPhoneHelper.isRinging

    private var sosJob: Job? = null

    fun selectSection(section: SafetySection) {
        _uiState.update { it.copy(activeSection = section, statusMessage = null) }
    }

    fun clearStatus() = _uiState.update { it.copy(statusMessage = null) }
    fun setStatus(msg: String) = _uiState.update { it.copy(statusMessage = msg) }

    // --- Wake word & Conversation mode ---
    fun setConversationMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setConversationModeEnabled(enabled) }
    }

    fun setVoiceIdConvenienceOnly(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setVoiceIdConvenienceOnly(enabled) }
    }

    fun startWakeWordService() {
        runCatching { WakeWordService.start(appContext) }
            .onSuccess { setStatus("Wake listener service started (persistent MIC notification shown).") }
            .onFailure { setStatus("Could not start wake service: ${it.message}") }
    }

    fun stopWakeWordService() {
        runCatching { WakeWordService.stop(appContext) }
        setStatus("Wake listener service stopped.")
    }

    // --- Find Phone & SOS (5-second cancelable countdown!) ---
    fun startFindPhoneRing() {
        FindPhoneHelper.startRinging(appContext)
        setStatus("Ringing loudly on alarm volume!")
    }

    fun stopFindPhoneRing() {
        FindPhoneHelper.stopRinging(appContext)
        setStatus("Stopped ringing.")
    }

    fun startSosCountdown() {
        if (sosJob != null) return
        sosJob = viewModelScope.launch {
            val contacts = SosEmergencyHelper.parseContacts(settingsStore.settings.first().emergencyContactsJson)
            if (contacts.isEmpty()) {
                setStatus("Add at least one emergency contact below first!")
                sosJob = null
                return@launch
            }
            for (sec in 5 downTo 1) {
                _uiState.update { it.copy(sosCountdownSeconds = sec) }
                delay(1_000)
            }
            _uiState.update { it.copy(sosCountdownSeconds = null) }
            sosJob = null
            val ok = SosEmergencyHelper.openSosSms(appContext, contacts)
            setStatus(
                if (ok) "Opened pre-filled SOS SMS with your GPS link! Tap Send immediately."
                else "Could not open SMS app. Use the emergency dialer button below."
            )
        }
    }

    fun cancelSosCountdown() {
        sosJob?.cancel()
        sosJob = null
        _uiState.update { it.copy(sosCountdownSeconds = null, statusMessage = "SOS canceled safely.") }
    }

    fun dialEmergencyContact(phone: String) {
        val ok = SosEmergencyHelper.openEmergencyDialer(appContext, phone)
        if (!ok) setStatus("Could not open dialer for $phone.")
    }

    fun addEmergencyContact(name: String, phone: String) {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        if (cleanName.isBlank() || cleanPhone.isBlank()) return
        viewModelScope.launch {
            val current = SosEmergencyHelper.parseContacts(settingsStore.settings.first().emergencyContactsJson)
            val next = current + EmergencyContact(System.currentTimeMillis().toString(), cleanName, cleanPhone)
            settingsStore.setEmergencyContactsJson(SosEmergencyHelper.encodeContacts(next))
            setStatus("Emergency contact added locally.")
        }
    }

    fun removeEmergencyContact(id: String) {
        viewModelScope.launch {
            val current = SosEmergencyHelper.parseContacts(settingsStore.settings.first().emergencyContactsJson)
            settingsStore.setEmergencyContactsJson(SosEmergencyHelper.encodeContacts(current.filterNot { it.id == id }))
        }
    }

    // --- Vault (Biometric App Lock & Private Notes) ---
    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAppLockEnabled(enabled)
            setStatus(if (enabled) "Fingerprint/PIN app lock enabled!" else "App lock disabled.")
        }
    }

    fun setVaultUnlocked(unlocked: Boolean) {
        _uiState.update { it.copy(vaultUnlocked = unlocked) }
    }

    fun addPrivateNote(title: String, content: String) {
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return
        viewModelScope.launch {
            runCatching {
                val current = PrivateNotesHelper.parse(settingsStore.settings.first().privateNotesJson)
                val next = listOf(
                    PrivateNote(
                        id = System.currentTimeMillis().toString(),
                        title = title.trim().ifBlank { cleanContent.take(30) },
                        content = cleanContent,
                        updatedAt = System.currentTimeMillis()
                    )
                ) + current
                settingsStore.setPrivateNotesJson(PrivateNotesHelper.encode(next))
            }.onSuccess {
                setStatus("Private note encrypted & saved locally (never sent to AI).")
            }.onFailure { err ->
                setStatus("Could not encrypt private note: ${err.message}")
            }
        }
    }

    fun deletePrivateNote(id: String) {
        viewModelScope.launch {
            runCatching {
                val current = PrivateNotesHelper.parse(settingsStore.settings.first().privateNotesJson)
                settingsStore.setPrivateNotesJson(PrivateNotesHelper.encode(current.filterNot { it.id == id }))
            }.onFailure { err ->
                setStatus("Could not update private vault: ${err.message}")
            }
        }
    }

    // --- Backup Export, Smart Home & Laptop Sync ---
    fun exportBackupToUri(uri: Uri) {
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            runCatching {
                val json = BackupExportHelper.buildBackupJson(database)
                BackupExportHelper.writeToUri(appContext, uri, json).getOrThrow()
            }.onSuccess {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Backup JSON exported successfully!") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Export error: ${err.message}") }
            }
        }
    }

    fun saveSmartHomeUrl(url: String) {
        viewModelScope.launch {
            settingsStore.setSmartHomeUrl(url)
            setStatus("Smart home webhook URL saved.")
        }
    }

    fun testSmartHomeWebhook(url: String) {
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val payload = JSONObject().apply {
                put("source", "jarvis")
                put("device", "test")
                put("action", "ping")
            }.toString()
            LocalWebhookHelper.postJson(url, payload)
                .onSuccess { code -> _uiState.update { it.copy(isBusy = false, statusMessage = "Webhook OK (HTTP $code)!") } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, statusMessage = "Webhook failed: ${err.message}") } }
        }
    }

    fun saveLaptopSyncUrl(url: String) {
        viewModelScope.launch {
            settingsStore.setLaptopSyncUrl(url)
            setStatus("Laptop LAN sync URL saved.")
        }
    }

    fun sendLaptopSyncPing(url: String) {
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val payload = JSONObject().apply {
                put("source", "jarvis_android")
                put("event", "sync_ping")
                put("timestamp", System.currentTimeMillis())
            }.toString()
            LocalWebhookHelper.postJson(url, payload)
                .onSuccess { code -> _uiState.update { it.copy(isBusy = false, statusMessage = "Laptop sync ping sent (HTTP $code)!") } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, statusMessage = "Sync failed: ${err.message}") } }
        }
    }

    override fun onCleared() {
        sosJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val appContext: Context,
        private val database: JarvisDatabase,
        private val settingsStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SafetyHubViewModel(appContext, database, settingsStore) as T
        }
    }
}
