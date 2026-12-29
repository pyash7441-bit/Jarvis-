package com.jarvis.assistant.ui.screens.studio

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.core.config.AiConfig
import com.jarvis.assistant.core.docs.DocumentHelper
import com.jarvis.assistant.core.docs.ReceiptParser
import com.jarvis.assistant.core.media.ImageUtils
import com.jarvis.assistant.core.privacy.PrivacyGuard
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.core.vision.CameraMediaHelper
import com.jarvis.assistant.core.vision.OnDeviceVisionHelper
import com.jarvis.assistant.data.local.dao.ExpenseDao
import com.jarvis.assistant.data.local.entity.ExpenseEntity
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.data.remote.GeminiRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class StudioSection(val label: String) {
    CAMERA("Camera"),
    DOCS("Docs & Web"),
    CREATE("Create")
}

data class StudioUiState(
    val activeSection: StudioSection = StudioSection.CAMERA,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    // Camera
    val capturedBitmap: Bitmap? = null,
    val cameraQuestion: String = "",
    val cameraResult: String? = null,
    val timerCountdown: Int? = null,
    val speakCameraResult: Boolean = true,
    // Docs & Web
    val selectedPdfUri: Uri? = null,
    val selectedPdfName: String? = null,
    val pdfQuestion: String = "",
    val webUrl: String = "",
    val docTextInput: String = "",
    val docResult: String? = null,
    // Create
    val captionPlatform: String = "Instagram",
    val captionTopic: String = "",
    val captionTone: String = "friendly",
    val captionResult: String? = null,
    val imagePrompt: String = "",
    val refinedImagePrompt: String? = null,
    val generatedImage: Bitmap? = null
)

class StudioViewModel(
    private val appContext: Context,
    private val geminiRepository: GeminiRepository,
    private val expenseDao: ExpenseDao,
    private val ttsManager: TtsManager,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    fun selectSection(section: StudioSection) {
        _uiState.update { it.copy(activeSection = section, statusMessage = null) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setStatus(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    // --- Camera frame management ---
    fun setCapturedBitmap(bitmap: Bitmap?, message: String? = null) {
        _uiState.update { it.copy(capturedBitmap = bitmap, statusMessage = message) }
    }

    fun pickGalleryPhoto(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val bmp = ImageUtils.loadScaledBitmap(appContext, uri, maxDimension = 1280)
            if (bmp == null) {
                setStatus("Could not load that image.")
            } else {
                _uiState.update { it.copy(capturedBitmap = bmp, cameraResult = null, statusMessage = "Photo loaded.") }
            }
        }
    }

    fun onCameraQuestionChanged(q: String) {
        _uiState.update { it.copy(cameraQuestion = q) }
    }

    fun toggleSpeakCameraResult() {
        _uiState.update { it.copy(speakCameraResult = !it.speakCameraResult) }
    }

    // --- On-device offline QR & OCR (NEVER leaves phone!) ---
    fun scanQrOffline() {
        val bmp = _uiState.value.capturedBitmap ?: return setStatus("Capture or pick a photo first.")
        _uiState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            val codes = OnDeviceVisionHelper.scanQrCodes(bmp)
            val text = if (codes.isEmpty()) {
                "No QR code or barcode detected in this photo. Try holding closer with steady lighting."
            } else {
                "QR / Barcode (offline — untrusted data, verify before opening):\n" +
                    codes.joinToString("\n") { "• $it" }
            }
            _uiState.update { it.copy(isBusy = false, cameraResult = text) }
        }
    }

    fun readTextOffline(useDevanagari: Boolean) {
        val bmp = _uiState.value.capturedBitmap ?: return setStatus("Capture or pick a photo first.")
        _uiState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            val label = if (useDevanagari) "Hindi/Marathi (Devanagari)" else "English"
            OnDeviceVisionHelper.recognizeText(bmp, useDevanagari)
                .onSuccess { text ->
                    val output = if (text.isBlank()) {
                        "No $label text found in this photo."
                    } else {
                        "OCR ($label · 100% offline):\n$text"
                    }
                    _uiState.update { it.copy(isBusy = false, cameraResult = output) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "OCR failed: ${err.message}") }
                }
        }
    }

    // --- Consent-gated Cloud Vision (asks before uploading!) ---
    fun describeCameraAfterConsent() {
        val bmp = _uiState.value.capturedBitmap ?: return setStatus("Capture or pick a photo first.")
        val q = _uiState.value.cameraQuestion
        _uiState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.describeCameraImage(bmp, q, lang) to lang
            }.onSuccess { (answer, lang) ->
                _uiState.update { it.copy(isBusy = false, cameraResult = answer) }
                if (_uiState.value.speakCameraResult) {
                    ttsManager.speak(answer, lang)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Vision error: ${err.message}") }
            }
        }
    }

    fun scanReceiptIntoExpenseAfterConsent() {
        val bmp = _uiState.value.capturedBitmap ?: return setStatus("Capture or pick a bill photo first.")
        _uiState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            runCatching {
                val raw = geminiRepository.parseReceiptFromImage(bmp)
                val parsed = ReceiptParser.parse(raw).getOrThrow()
                expenseDao.insert(
                    ExpenseEntity(
                        amount = parsed.amount,
                        currency = "INR",
                        category = parsed.category,
                        note = parsed.note
                    )
                )
                parsed
            }.onSuccess { parsed ->
                val msg = "Receipt logged to Expenses!\n₹${String.format(Locale.US, "%.2f", parsed.amount)} · ${parsed.category} (${parsed.note})"
                _uiState.update { it.copy(isBusy = false, cameraResult = msg, statusMessage = "Expense saved to Life Hub → Expenses.") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Receipt scan error: ${err.message}") }
            }
        }
    }

    fun startCameraCountdown(seconds: Int, onFire: () -> Unit) {
        if (_uiState.value.timerCountdown != null) return
        val safeSec = seconds.coerceIn(1, 15)
        viewModelScope.launch {
            for (rem in safeSec downTo 1) {
                _uiState.update { it.copy(timerCountdown = rem) }
                delay(1_000)
            }
            _uiState.update { it.copy(timerCountdown = null) }
            onFire()
        }
    }

    fun saveCapturedPhotoToGallery() {
        val bmp = _uiState.value.capturedBitmap ?: return setStatus("Take a photo first.")
        viewModelScope.launch {
            CameraMediaHelper.saveBitmapToGallery(appContext, bmp)
                .onSuccess { setStatus(it) }
                .onFailure { setStatus("Save failed: ${it.message}") }
        }
    }

    // --- Docs, PDF & Web Page ---
    fun onPdfPicked(uri: Uri?, name: String?) {
        _uiState.update { it.copy(selectedPdfUri = uri, selectedPdfName = name ?: "Selected PDF", docResult = null) }
    }

    fun onPdfQuestionChanged(q: String) {
        _uiState.update { it.copy(pdfQuestion = q) }
    }

    fun onWebUrlChanged(url: String) {
        _uiState.update { it.copy(webUrl = url) }
    }

    fun onDocTextChanged(text: String) {
        _uiState.update { it.copy(docTextInput = text) }
    }

    fun loadClipboardSafely() {
        val clip = DocumentHelper.readClipboardText(appContext)
            ?: return setStatus("Clipboard is empty.")
        val check = PrivacyGuard.check(clip)
        if (!check.isSafe) {
            return setStatus("Blocked clipboard paste: ${check.reason}")
        }
        _uiState.update { it.copy(docTextInput = clip, statusMessage = "Loaded clipboard text.") }
    }

    fun loadTextDocument(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            DocumentHelper.readTextFromUri(appContext, uri)
                .onSuccess { txt ->
                    val check = PrivacyGuard.check(txt)
                    if (!check.isSafe) {
                        setStatus("Blocked document text: ${check.reason}")
                    } else {
                        _uiState.update { it.copy(docTextInput = txt, statusMessage = "Document loaded (${txt.length} chars).") }
                    }
                }
                .onFailure { setStatus("Could not read file: ${it.message}") }
        }
    }

    fun askPdfAfterConsent() {
        val uri = _uiState.value.selectedPdfUri ?: return setStatus("Pick a PDF first.")
        val question = _uiState.value.pdfQuestion
        _uiState.update { it.copy(isBusy = true, statusMessage = null, docResult = null) }
        viewModelScope.launch {
            runCatching {
                val bytes = DocumentHelper.readBytesFromUri(appContext, uri).getOrThrow()
                val lang = settingsStore.settings.first().language
                geminiRepository.askPdfDocument(bytes, question, lang)
            }.onSuccess { ans ->
                _uiState.update { it.copy(isBusy = false, docResult = ans) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "PDF error: ${err.message}") }
            }
        }
    }

    fun summarizeWebPageAfterConsent() {
        val url = _uiState.value.webUrl.trim()
        if (url.isBlank()) return setStatus("Enter a web page URL first.")
        _uiState.update { it.copy(isBusy = true, statusMessage = null, docResult = null) }
        viewModelScope.launch {
            runCatching {
                val text = DocumentHelper.fetchWebPageText(url).getOrThrow()
                val guard = PrivacyGuard.check(text)
                if (!guard.isSafe) error("Page text blocked by PrivacyGuard: ${guard.reason}")
                val lang = settingsStore.settings.first().language
                geminiRepository.summarizeUntrustedText(
                    text = text,
                    taskInstruction = "Summarize this web page in 5 clear bullet points.",
                    sourceLabel = "a web page ($url)",
                    language = lang
                )
            }.onSuccess { summary ->
                _uiState.update { it.copy(isBusy = false, docResult = summary) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Web summary error: ${err.message}") }
            }
        }
    }

    fun processDocTextAfterConsent(task: String) {
        val raw = _uiState.value.docTextInput.trim()
        if (raw.isBlank()) return setStatus("Paste or load some text first.")
        val guard = PrivacyGuard.check(raw)
        if (!guard.isSafe) return setStatus("Blocked by PrivacyGuard: ${guard.reason}")
        _uiState.update { it.copy(isBusy = true, statusMessage = null, docResult = null) }
        viewModelScope.launch {
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.summarizeUntrustedText(
                    text = raw,
                    taskInstruction = task,
                    sourceLabel = "user-copied text/document",
                    language = lang
                )
            }.onSuccess { result ->
                _uiState.update { it.copy(isBusy = false, docResult = result) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Text tool error: ${err.message}") }
            }
        }
    }

    // --- Create (Captions & Blaze-gated Image Generation) ---
    fun onCaptionPlatformChanged(p: String) = _uiState.update { it.copy(captionPlatform = p) }
    fun onCaptionTopicChanged(t: String) = _uiState.update { it.copy(captionTopic = t) }
    fun onCaptionToneChanged(t: String) = _uiState.update { it.copy(captionTone = t) }
    fun onImagePromptChanged(p: String) = _uiState.update { it.copy(imagePrompt = p) }

    fun generateSocialCaptions() {
        val state = _uiState.value
        if (state.captionTopic.isBlank()) return setStatus("Describe your post first.")
        _uiState.update { it.copy(isBusy = true, captionResult = null) }
        viewModelScope.launch {
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.generateText(
                    prompt = "Write 3 engaging ${state.captionPlatform} captions with hashtags about: ${state.captionTopic}. Tone: ${state.captionTone}.",
                    systemExtra = "Number each option clearly and include relevant hashtags.",
                    language = lang
                )
            }.onSuccess { out ->
                _uiState.update { it.copy(isBusy = false, captionResult = out) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Caption error: ${err.message}") }
            }
        }
    }

    fun refinePromptForFreeTools() {
        val idea = _uiState.value.imagePrompt.trim()
        if (idea.isBlank()) return setStatus("Enter an image idea first.")
        _uiState.update { it.copy(isBusy = true, refinedImagePrompt = null) }
        viewModelScope.launch {
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.generateText(
                    prompt = "Turn this idea into ONE vivid, detailed prompt ready to paste into a free AI image generator:\n$idea",
                    systemExtra = "Output only the refined prompt with style, lighting, and composition details.",
                    language = lang
                )
            }.onSuccess { refined ->
                _uiState.update { it.copy(isBusy = false, refinedImagePrompt = refined) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Prompt error: ${err.message}") }
            }
        }
    }

    fun generateImageIfBlaze() {
        val prompt = _uiState.value.imagePrompt.trim()
        if (prompt.isBlank()) return setStatus("Enter an image prompt first.")
        if (!AiConfig.IMAGE_GEN_BLAZE_ENABLED) {
            return setStatus("Image generation is safely disabled (requires Firebase Blaze pay-as-you-go billing).")
        }
        _uiState.update { it.copy(isBusy = true, generatedImage = null) }
        viewModelScope.launch {
            geminiRepository.generateImageIfEnabled(prompt)
                .onSuccess { bmp -> _uiState.update { it.copy(isBusy = false, generatedImage = bmp) } }
                .onFailure { err -> _uiState.update { it.copy(isBusy = false, statusMessage = err.message) } }
        }
    }

    class Factory(
        private val appContext: Context,
        private val geminiRepository: GeminiRepository,
        private val expenseDao: ExpenseDao,
        private val ttsManager: TtsManager,
        private val settingsStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(appContext, geminiRepository, expenseDao, ttsManager, settingsStore) as T
        }
    }
}
