package com.jarvis.assistant.core.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.jarvis.assistant.core.language.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SpeechUiState(
    val isAvailable: Boolean = true,
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val finalTranscript: String? = null,
    val rmsDb: Float = 0f,
    val activeLanguage: AppLanguage = AppLanguage.ENGLISH,
    val errorMessage: String? = null
)

/**
 * Wraps Android's built-in SpeechRecognizer for English (en-IN), Hindi (hi-IN), and Marathi (mr-IN).
 * Android requires SpeechRecognizer calls to happen on the Main thread — this class handles that safely.
 */
class SpeechManager(private val appContext: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(
        SpeechUiState(isAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
    )
    val state: StateFlow<SpeechUiState> = _state.asStateFlow()

    fun startListening(language: AppLanguage) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.update {
                    it.copy(
                        isAvailable = false,
                        isListening = false,
                        errorMessage = "Speech recognition is not available on this phone. " +
                            "Please install or enable 'Speech Services by Google' or the Google app."
                    )
                }
                return@post
            }

            // Re-create cleanly to avoid stuck states across OEM devices
            destroyInternal()

            val instance = SpeechRecognizer.createSpeechRecognizer(appContext)
            instance.setRecognitionListener(createListener())
            recognizer = instance

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47Tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            }

            _state.update {
                it.copy(
                    isAvailable = true,
                    isListening = true,
                    activeLanguage = language,
                    partialTranscript = "",
                    finalTranscript = null,
                    rmsDb = 0f,
                    errorMessage = null
                )
            }

            try {
                instance.startListening(intent)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isListening = false,
                        rmsDb = 0f,
                        errorMessage = "Could not start the microphone: ${e.message ?: "unknown error"}"
                    )
                }
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
                // Ignore if already stopped
            }
            _state.update { it.copy(isListening = false, rmsDb = 0f) }
        }
    }

    fun cancel() {
        mainHandler.post {
            try {
                recognizer?.cancel()
            } catch (_: Exception) {
                // Ignore
            }
            _state.update { it.copy(isListening = false, partialTranscript = "", rmsDb = 0f) }
        }
    }

    fun consumeFinalTranscript(): String? {
        val text = _state.value.finalTranscript
        if (text != null) {
            _state.update { it.copy(finalTranscript = null) }
        }
        return text
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun destroy() {
        mainHandler.post {
            destroyInternal()
            _state.update { it.copy(isListening = false, rmsDb = 0f) }
        }
    }

    private fun destroyInternal() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
            // Safe cleanup
        }
        recognizer = null
    }

    private fun createListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.update { it.copy(isListening = true, errorMessage = null) }
        }

        override fun onBeginningOfSpeech() {
            _state.update { it.copy(isListening = true) }
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = rmsdB.coerceIn(-2f, 12f)
            _state.update { it.copy(rmsDb = normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.update { it.copy(isListening = false, rmsDb = 0f) }
        }

        override fun onError(error: Int) {
            val message = errorToMessage(error)
            _state.update {
                it.copy(
                    isListening = false,
                    rmsDb = 0f,
                    errorMessage = message
                )
            }
            destroyInternal()
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            _state.update {
                it.copy(
                    isListening = false,
                    rmsDb = 0f,
                    partialTranscript = "",
                    finalTranscript = best.ifEmpty { null },
                    errorMessage = if (best.isEmpty()) "I didn't catch that. Please try again." else null
                )
            }
            destroyInternal()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull()?.trim().orEmpty()
            if (partial.isNotEmpty()) {
                _state.update { it.copy(partialTranscript = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun errorToMessage(errorCode: Int): String? {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Check if another app is using the mic."
            SpeechRecognizer.ERROR_CLIENT -> null // Usually triggered when the user cancels
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed to listen."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during speech recognition. Check your internet or download offline speech data."
            SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that. Try speaking clearly."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a second and try again."
            SpeechRecognizer.ERROR_SERVER -> "Speech service error. Please try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap the mic and try again."
            else -> "Could not recognize speech (code $errorCode)."
        }
    }
}
