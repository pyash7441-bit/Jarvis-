package com.jarvis.assistant.core.safety

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Rings the phone loudly for "Hey Jarvis, where are you?" using the alarm stream.
 * Temporarily boosts alarm volume and restores the user's previous volume when stopped.
 */
object FindPhoneHelper {

    private var activeRingtone: Ringtone? = null
    private var previousAlarmVolume: Int? = null

    private val _isRinging = MutableStateFlow(false)
    val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

    fun startRinging(context: Context) {
        stopRinging(context)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager != null) {
            previousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
            }
        }
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)?.apply {
            audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        }
        activeRingtone = ringtone
        runCatching { ringtone?.play() }
        _isRinging.value = true
    }

    fun stopRinging(context: Context) {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
        val prev = previousAlarmVolume
        if (prev != null) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            runCatching { audioManager?.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0) }
            previousAlarmVolume = null
        }
        _isRinging.value = false
    }
}
