package com.jarvis.assistant.ui.screens.wellness

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.core.health.StepCounterManager
import com.jarvis.assistant.core.health.StepUiState
import com.jarvis.assistant.core.location.LocationReminder
import com.jarvis.assistant.core.location.LocationReminderHelper
import com.jarvis.assistant.core.location.ParkingLocationHelper
import com.jarvis.assistant.core.notifications.CapturedNotification
import com.jarvis.assistant.core.notifications.JarvisNotificationListener
import com.jarvis.assistant.core.personality.PersonalityMode
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.core.system.BatteryMonitor
import com.jarvis.assistant.core.system.BatteryUiState
import com.jarvis.assistant.core.system.StorageHelper
import com.jarvis.assistant.core.system.StorageReport
import com.jarvis.assistant.core.usage.AppUsageRow
import com.jarvis.assistant.core.usage.ScreenTimeHelper
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.data.preferences.UserSettings
import com.jarvis.assistant.data.remote.GeminiRepository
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

enum class WellnessSection(val label: String) {
    ALERTS("Alerts"),
    HEALTH("Health"),
    DEVICE("Device"),
    FUN("Fun")
}

data class WellnessUiState(
    val activeSection: WellnessSection = WellnessSection.ALERTS,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val draftReplyText: String? = null,
    val funOutput: String? = null,
    val screenTimeApps: List<AppUsageRow> = emptyList(),
    val storageReport: StorageReport? = null,
    val nearbyRemindersStatus: String? = null,
    // Breathing timer
    val isBreathingRunning: Boolean = false,
    val breathingPhase: String = "Ready",
    val breathingSecondsLeft: Int = 0,
    val breathingVoiceCues: Boolean = true
)

class WellnessFunViewModel(
    private val appContext: Context,
    private val settingsStore: SettingsDataStore,
    private val memoryDao: MemoryDao,
    private val ttsManager: TtsManager,
    private val batteryMonitor: BatteryMonitor,
    private val stepCounterManager: StepCounterManager,
    private val geminiRepository: GeminiRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WellnessUiState())
    val uiState: StateFlow<WellnessUiState> = _uiState.asStateFlow()

    val settings: StateFlow<UserSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val notifications: StateFlow<List<CapturedNotification>> = JarvisNotificationListener.recentNotifications
    val battery: StateFlow<BatteryUiState> = batteryMonitor.state
    val steps: StateFlow<StepUiState> = stepCounterManager.state

    private var breathingJob: Job? = null

    init {
        refreshDeviceData()
    }

    fun selectSection(section: WellnessSection) {
        _uiState.update { it.copy(activeSection = section, statusMessage = null) }
        if (section == WellnessSection.HEALTH || section == WellnessSection.DEVICE) {
            refreshDeviceData()
        }
    }

    fun clearStatus() = _uiState.update { it.copy(statusMessage = null) }
    fun setStatus(msg: String) = _uiState.update { it.copy(statusMessage = msg) }

    fun refreshDeviceData() {
        batteryMonitor.readBatterySnapshot()
        stepCounterManager.startListening()
        _uiState.update {
            it.copy(
                screenTimeApps = ScreenTimeHelper.getTodayTopApps(appContext),
                storageReport = StorageHelper.inspect(appContext)
            )
        }
    }

    // --- Alerts & Caller ---
    fun setReadNotifications(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setReadNotificationsEnabled(enabled) }
    }

    fun setAnnounceCaller(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAnnounceCallerEnabled(enabled) }
    }

    fun readNotificationAloud(n: CapturedNotification) {
        if (n.isSensitive) {
            setStatus("Skipped sensitive notification (OTP/password/bank).")
            return
        }
        viewModelScope.launch {
            val lang = settingsStore.settings.first().language
            ttsManager.speak("From ${n.title}: ${n.text}", lang)
        }
    }

    fun draftReplyAfterConsent(n: CapturedNotification) {
        if (n.isSensitive) {
            setStatus("Blocked: sensitive notifications are never sent to Gemini.")
            return
        }
        _uiState.update { it.copy(isBusy = true, draftReplyText = null) }
        viewModelScope.launch {
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.summarizeUntrustedText(
                    text = "From: ${n.title}\nMessage: ${n.text}",
                    taskInstruction = "Draft 2 short, polite reply options (one brief, one warm) to this message.",
                    sourceLabel = "a phone notification",
                    language = lang
                )
            }.onSuccess { draft ->
                _uiState.update { it.copy(isBusy = false, draftReplyText = draft) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Draft error: ${err.message}") }
            }
        }
    }

    fun clearNotifications() {
        JarvisNotificationListener.clearAll()
        _uiState.update { it.copy(draftReplyText = null, statusMessage = "Notification list cleared.") }
    }

    // --- Breathing & Meditation Timer ---
    fun toggleBreathingVoiceCues() {
        _uiState.update { it.copy(breathingVoiceCues = !it.breathingVoiceCues) }
    }

    fun startBoxBreathing(rounds: Int = 4) {
        stopBreathing()
        breathingJob = viewModelScope.launch {
            val lang = settingsStore.settings.first().language
            val phases = listOf("Inhale" to 4, "Hold" to 4, "Exhale" to 4, "Hold" to 4)
            _uiState.update { it.copy(isBreathingRunning = true) }
            repeat(rounds) {
                for ((label, secs) in phases) {
                    if (_uiState.value.breathingVoiceCues) ttsManager.speak(label, lang)
                    for (rem in secs downTo 1) {
                        _uiState.update { it.copy(breathingPhase = label, breathingSecondsLeft = rem) }
                        delay(1_000)
                    }
                }
            }
            if (_uiState.value.breathingVoiceCues) ttsManager.speak("Great job. Session complete.", lang)
            _uiState.update { it.copy(isBreathingRunning = false, breathingPhase = "Complete!", breathingSecondsLeft = 0) }
        }
    }

    fun startCalm478(rounds: Int = 3) {
        stopBreathing()
        breathingJob = viewModelScope.launch {
            val lang = settingsStore.settings.first().language
            val phases = listOf("Inhale" to 4, "Hold" to 7, "Exhale slowly" to 8)
            _uiState.update { it.copy(isBreathingRunning = true) }
            repeat(rounds) {
                for ((label, secs) in phases) {
                    if (_uiState.value.breathingVoiceCues) ttsManager.speak(label, lang)
                    for (rem in secs downTo 1) {
                        _uiState.update { it.copy(breathingPhase = label, breathingSecondsLeft = rem) }
                        delay(1_000)
                    }
                }
            }
            if (_uiState.value.breathingVoiceCues) ttsManager.speak("Well done. Feel calm.", lang)
            _uiState.update { it.copy(isBreathingRunning = false, breathingPhase = "Complete!", breathingSecondsLeft = 0) }
        }
    }

    fun stopBreathing() {
        breathingJob?.cancel()
        breathingJob = null
        _uiState.update { it.copy(isBreathingRunning = false, breathingPhase = "Ready", breathingSecondsLeft = 0) }
    }

    // --- Device (Battery, Storage, Location Reminders) ---
    fun setChargingGreeting(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setChargingGreetingEnabled(enabled) }
    }

    fun setLowBatteryAlert(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setLowBatteryAlertEnabled(enabled) }
    }

    fun clearJarvisCache() {
        val ok = StorageHelper.clearJarvisCache(appContext)
        _uiState.update {
            it.copy(
                storageReport = StorageHelper.inspect(appContext),
                statusMessage = if (ok) "Cleared Jarvis temporary cache." else "Nothing to clear."
            )
        }
    }

    fun addLocationReminderAtCurrentGps(title: String) {
        val clean = title.trim()
        if (clean.isBlank()) return
        val gps = ParkingLocationHelper.getBestLastKnownLocation(appContext)
        if (gps == null) {
            setStatus("No GPS fix available. Grant Location and open Maps once if needed.")
            return
        }
        viewModelScope.launch {
            val current = LocationReminderHelper.parseList(settingsStore.settings.first().locationRemindersJson)
            val next = current + LocationReminder(
                id = System.currentTimeMillis().toString(),
                title = clean,
                latitude = gps.first,
                longitude = gps.second
            )
            settingsStore.setLocationRemindersJson(LocationReminderHelper.encodeList(next))
            setStatus("Location reminder saved at current GPS!")
        }
    }

    fun deleteLocationReminder(id: String) {
        viewModelScope.launch {
            val current = LocationReminderHelper.parseList(settingsStore.settings.first().locationRemindersJson)
            settingsStore.setLocationRemindersJson(LocationReminderHelper.encodeList(current.filterNot { it.id == id }))
        }
    }

    fun checkNearbyLocationReminders() {
        viewModelScope.launch {
            val nearby = LocationReminderHelper.findNearby(appContext, settingsStore)
            val msg = if (nearby.isEmpty()) {
                "No saved location reminders are within 300m right now."
            } else {
                "Triggered nearby:\n" + nearby.joinToString("\n") { (r, d) -> "• ${r.title} (${d}m away)" }
            }
            _uiState.update { it.copy(nearbyRemindersStatus = msg) }
        }
    }

    // --- Personality, Wake Reply & Fun ---
    fun setPersonality(mode: PersonalityMode) {
        viewModelScope.launch {
            settingsStore.setPersonalityMode(mode)
            setStatus("Personality set to ${mode.label}.")
        }
    }

    fun setWakeReply(reply: String) {
        viewModelScope.launch {
            settingsStore.setCustomWakeReply(reply)
            setStatus("Custom wake reply saved!")
        }
    }

    fun testGreeting() {
        viewModelScope.launch {
            val s = settingsStore.settings.first()
            val name = memoryDao.getAllMemories()
                .firstOrNull { it.label.contains("name", ignoreCase = true) }
                ?.value?.takeIf { it.isNotBlank() } ?: "friend"
            val line = "${s.customWakeReply} Hello, $name! Ready to help."
            ttsManager.speak(line, s.language)
            setStatus(line)
        }
    }

    fun runFunPrompt(label: String, prompt: String) {
        _uiState.update { it.copy(isBusy = true, funOutput = null) }
        viewModelScope.launch {
            runCatching {
                val s = settingsStore.settings.first()
                geminiRepository.generateText(
                    prompt = prompt,
                    systemExtra = s.personalityMode.aiInstruction,
                    language = s.language
                )
            }.onSuccess { text ->
                _uiState.update { it.copy(isBusy = false, funOutput = "$label:\n\n$text") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Fun error: ${err.message}") }
            }
        }
    }

    override fun onCleared() {
        stopBreathing()
        stepCounterManager.stopListening()
        super.onCleared()
    }

    class Factory(
        private val appContext: Context,
        private val settingsStore: SettingsDataStore,
        private val memoryDao: MemoryDao,
        private val ttsManager: TtsManager,
        private val batteryMonitor: BatteryMonitor,
        private val stepCounterManager: StepCounterManager,
        private val geminiRepository: GeminiRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WellnessFunViewModel(
                appContext, settingsStore, memoryDao, ttsManager, batteryMonitor, stepCounterManager, geminiRepository
            ) as T
        }
    }
}
