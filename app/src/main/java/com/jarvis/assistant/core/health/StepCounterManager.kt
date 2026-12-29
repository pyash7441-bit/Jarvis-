package com.jarvis.assistant.core.health

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.preferences.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StepUiState(
    val isSupported: Boolean = true,
    val hasPermission: Boolean = false,
    val stepsToday: Long = 0L,
    val rawSinceBoot: Long = 0L
)

/**
 * Tracks daily steps using Android's built-in TYPE_STEP_COUNTER sensor (zero Play Services!).
 * Stores a daily baseline in DataStore because TYPE_STEP_COUNTER resets only on phone reboot.
 */
class StepCounterManager(
    private val appContext: Context,
    private val settingsStore: SettingsDataStore
) : SensorEventListener {

    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(
        StepUiState(isSupported = stepSensor != null, hasPermission = hasPermission(appContext))
    )
    val state: StateFlow<StepUiState> = _state.asStateFlow()

    fun startListening() {
        val granted = hasPermission(appContext)
        _state.value = _state.value.copy(hasPermission = granted, isSupported = stepSensor != null)
        if (!granted || stepSensor == null) return
        sensorManager?.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stopListening() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val raw = event?.values?.firstOrNull()?.toLong() ?: return
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        scope.launch {
            val saved = settingsStore.settings.first()
            val baseline = if (saved.stepBaselineDay != today || saved.stepBaselineCount < 0L || raw < saved.stepBaselineCount) {
                settingsStore.setStepBaseline(today, raw)
                raw
            } else {
                saved.stepBaselineCount
            }
            _state.value = StepUiState(
                isSupported = true,
                hasPermission = true,
                stepsToday = (raw - baseline).coerceAtLeast(0L),
                rawSinceBoot = raw
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun hasPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }
    }
}
