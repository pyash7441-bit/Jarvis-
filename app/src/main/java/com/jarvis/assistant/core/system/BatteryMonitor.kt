package com.jarvis.assistant.core.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.preferences.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class BatteryUiState(
    val percent: Int = -1,
    val isCharging: Boolean = false
)

/**
 * Monitors battery percentage, low/full alerts, and charging greetings while Jarvis is alive.
 * Uses zero special permissions!
 */
class BatteryMonitor(
    private val appContext: Context,
    private val settingsStore: SettingsDataStore,
    private val memoryDao: MemoryDao,
    private val ttsManager: TtsManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastAlertLevel: Int = -1
    private var registered = false

    private val _state = MutableStateFlow(BatteryUiState())
    val state: StateFlow<BatteryUiState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    _state.value = BatteryUiState(percent = pct, isCharging = charging)
                    maybeSpeakBatteryAlert(pct, charging)
                }
                Intent.ACTION_POWER_CONNECTED -> speakChargingGreeting(pluggedIn = true)
                Intent.ACTION_POWER_DISCONNECTED -> {
                    lastAlertLevel = -1
                    speakChargingGreeting(pluggedIn = false)
                }
            }
        }
    }

    fun start() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            registered = true
        }
    }

    fun stop() {
        if (!registered) return
        runCatching { appContext.unregisterReceiver(receiver) }
        registered = false
    }

    private fun maybeSpeakBatteryAlert(pct: Int, charging: Boolean) {
        if (pct < 0) return
        scope.launch {
            val settings = settingsStore.settings.first()
            if (!settings.lowBatteryAlertEnabled) return@launch
            if (!charging && pct in 1..20 && lastAlertLevel != 20) {
                lastAlertLevel = 20
                val name = lookupUserName()
                ttsManager.speak("Heads up $name, battery is low at $pct percent. Please plug in soon.", settings.language)
            } else if (charging && pct >= 95 && lastAlertLevel != 95) {
                lastAlertLevel = 95
                val name = lookupUserName()
                ttsManager.speak("Hey $name, battery is at $pct percent. You can unplug now to protect battery health.", settings.language)
            }
        }
    }

    private fun speakChargingGreeting(pluggedIn: Boolean) {
        scope.launch {
            val settings = settingsStore.settings.first()
            if (!settings.chargingGreetingEnabled) return@launch
            val name = lookupUserName()
            val wake = settings.customWakeReply
            val line = if (pluggedIn) {
                "$wake Charging started, $name! Powering back up."
            } else {
                "Charger unplugged, $name. Battery is at ${_state.value.percent.coerceAtLeast(0)} percent."
            }
            ttsManager.speak(line, settings.language)
        }
    }

    private suspend fun lookupUserName(): String {
        val memories = runCatching { memoryDao.getAllMemories() }.getOrDefault(emptyList())
        return memories.firstOrNull {
            it.label.contains("name", ignoreCase = true)
        }?.value?.takeIf { it.isNotBlank() } ?: "friend"
    }

    fun readBatterySnapshot(): BatteryUiState {
        val sticky = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val snap = BatteryUiState(percent = pct, isCharging = charging)
        _state.value = snap
        return snap
    }
}
