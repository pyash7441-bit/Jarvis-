package com.jarvis.assistant.core.speech

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Friendly representation of an Android TTS voice shown in the voice picker.
 */
data class TtsVoiceOption(
    val name: String,
    val label: String,
    val isOffline: Boolean,
    val quality: Int
)

data class TtsUiState(
    val isInitialized: Boolean = false,
    val isSpeaking: Boolean = false,
    val initError: String? = null,
    val currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    val isLanguageAvailable: Boolean = true,
    val isMissingVoiceData: Boolean = false,
    val availableVoices: List<TtsVoiceOption> = emptyList(),
    val selectedVoiceName: String? = null,
    val speechRate: Float = 1.0f
)

/**
 * Wraps Android's built-in TextToSpeech engine.
 * - Supports English (en-IN), Hindi (hi-IN), and Marathi (mr-IN).
 * - Detects missing voice packs so the UI can guide the user to install them.
 * - Allows picking a specific voice and speech speed.
 */
class TtsManager(private val appContext: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null

    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(appContext, this)
    }

    override fun onInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            _state.update {
                it.copy(
                    isInitialized = false,
                    initError = "Text-to-Speech could not start on this phone. Make sure 'Speech Services by Google' is installed and enabled."
                )
            }
            return
        }

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = true) }
            }

            override fun onDone(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = false) }
            }

            @Deprecated("Deprecated in Android API, kept for older phones")
            override fun onError(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = false) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _state.update { it.copy(isSpeaking = false) }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                _state.update { it.copy(isSpeaking = false) }
            }
        })

        engine.setSpeechRate(_state.value.speechRate)
        _state.update { it.copy(isInitialized = true, initError = null) }
        applyLanguage(_state.value.currentLanguage, _state.value.selectedVoiceName)
    }

    /**
     * Switches TTS language and checks whether its voice pack is installed.
     */
    fun setLanguage(language: AppLanguage, preferredVoiceName: String? = null) {
        _state.update { it.copy(currentLanguage = language) }
        if (_state.value.isInitialized) {
            applyLanguage(language, preferredVoiceName)
        }
    }

    /**
     * Re-checks installed voices (call when returning from Android TTS Settings).
     */
    fun refreshVoices() {
        val engine = tts ?: return
        if (!_state.value.isInitialized) {
            // Retry initialization in case the user just installed Speech Services
            tts = TextToSpeech(appContext, this)
            return
        }
        if (engine.defaultEngine.isNullOrBlank()) {
            _state.update {
                it.copy(
                    isLanguageAvailable = false,
                    isMissingVoiceData = true,
                    availableVoices = emptyList()
                )
            }
            return
        }
        applyLanguage(_state.value.currentLanguage, _state.value.selectedVoiceName)
    }

    fun setVoice(voiceName: String) {
        val engine = tts ?: return
        val match = safeVoices(engine).firstOrNull { it.name == voiceName } ?: return
        engine.voice = match
        _state.update { it.copy(selectedVoiceName = match.name) }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(MIN_SPEED, MAX_SPEED)
        tts?.setSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
    }

    /**
     * Speaks the given text immediately in the active (or specified) language.
     * Returns false if TTS is not ready or the language voice is missing.
     */
    fun speak(text: String, language: AppLanguage = _state.value.currentLanguage): Boolean {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return false

        val engine = tts ?: return false
        if (!_state.value.isInitialized) return false

        if (language != _state.value.currentLanguage) {
            applyLanguage(language, null)
        }

        if (_state.value.isMissingVoiceData || !_state.value.isLanguageAvailable) {
            return false
        }

        engine.setSpeechRate(_state.value.speechRate)
        val params = Bundle()
        val utteranceId = UUID.randomUUID().toString()
        val result = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        return result == TextToSpeech.SUCCESS
    }

    fun stop() {
        tts?.stop()
        _state.update { it.copy(isSpeaking = false) }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun applyLanguage(language: AppLanguage, preferredVoiceName: String?) {
        val engine = tts ?: return
        val availability = engine.isLanguageAvailable(language.locale)

        val voicesForLang = safeVoices(engine)
            .filter { voiceMatchesLanguage(it, language) }
            .sortedWith(
                compareByDescending<Voice> { it.locale.country.equals("IN", ignoreCase = true) }
                    .thenByDescending { !it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )

        val voiceOptions = voicesForLang.mapIndexed { index, voice ->
            val mode = if (voice.isNetworkConnectionRequired) "Online" else "Offline"
            val region = voice.locale.country.ifBlank { language.locale.country }
            val qualityLabel = when {
                voice.quality >= Voice.QUALITY_HIGH -> "High"
                voice.quality >= Voice.QUALITY_NORMAL -> "Standard"
                else -> "Basic"
            }
            TtsVoiceOption(
                name = voice.name,
                label = "Voice ${index + 1} · $region ($mode, $qualityLabel)",
                isOffline = !voice.isNetworkConnectionRequired,
                quality = voice.quality
            )
        }

        val isMissingData = availability == TextToSpeech.LANG_MISSING_DATA ||
            availability == TextToSpeech.LANG_NOT_SUPPORTED

        val languageAvailable = !isMissingData && voicesForLang.isNotEmpty() ||
            availability >= TextToSpeech.LANG_AVAILABLE

        val chosenVoice: Voice? = if (preferredVoiceName != null) {
            voicesForLang.firstOrNull { it.name == preferredVoiceName }
        } else {
            null
        } ?: voicesForLang.firstOrNull()

        if (chosenVoice != null) {
            engine.voice = chosenVoice
        } else if (languageAvailable) {
            engine.language = language.locale
        }

        _state.update {
            it.copy(
                currentLanguage = language,
                isLanguageAvailable = languageAvailable,
                isMissingVoiceData = !languageAvailable,
                availableVoices = voiceOptions,
                selectedVoiceName = chosenVoice?.name
            )
        }
    }

    private fun voiceMatchesLanguage(voice: Voice, language: AppLanguage): Boolean {
        val voiceLang = voice.locale.language.lowercase()
        val targetLang = language.locale.language.lowercase()
        if (voiceLang != targetLang) return false
        // Avoid mixing non-Indian English accents only when Indian English voices exist
        return true
    }

    private fun safeVoices(engine: TextToSpeech): List<Voice> {
        return try {
            engine.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 1.8f

        /**
         * Opens Android's Text-to-Speech voice data download screen.
         * Falls back safely to TTS settings and then general settings on OEM phones.
         */
        fun openTtsInstallSettings(context: Context) {
            val intents = listOf(
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
                Intent("com.android.settings.TTS_SETTINGS"),
                Intent(android.provider.Settings.ACTION_SETTINGS)
            )
            for (intent in intents) {
                try {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    return
                } catch (_: ActivityNotFoundException) {
                    // Try next fallback
                }
            }
        }
    }
}
