package com.jarvis.assistant.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.core.config.AiConfig
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.speech.SpeechManager
import com.jarvis.assistant.core.speech.SpeechUiState
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.core.speech.TtsUiState
import com.jarvis.assistant.data.local.dao.ChatDao
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.local.entity.ConversationEntity
import com.jarvis.assistant.data.local.entity.MessageEntity
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.data.preferences.UserSettings
import com.jarvis.assistant.skills.PendingConfirmation
import com.jarvis.assistant.skills.SkillContext
import com.jarvis.assistant.skills.SkillRouter
import com.jarvis.assistant.ui.components.OrbState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val activeConversationId: Long? = null,
    val textInput: String = "",
    val isThinking: Boolean = false,
    val autoSpeakReplies: Boolean = true,
    val privacyNoticeAccepted: Boolean = true,
    val showMissingVoiceDialog: Boolean = false,
    val showMicRationaleDialog: Boolean = false,
    val showContactsRationaleDialog: Boolean = false,
    val pendingConfirmation: PendingConfirmation? = null,
    val showMicSettingsHint: Boolean = false,
    val statusMessage: String? = null
)

/**
 * MVVM ViewModel for HomeScreen.
 * Step 2: Languages & Text-to-Speech.
 * Step 3: SpeechRecognizer, on-demand mic rationale, live Orb state, and text box.
 * Step 4: Room chat persistence & DataStore settings persistence.
 * Step 5: Pluggable SkillRouter + PrivacyGuard + Firebase AI Logic (Gemini).
 * Step 6: One-time free-tier privacy notice synced with DataStore.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val appContext: Context,
    private val ttsManager: TtsManager,
    private val speechManager: SpeechManager,
    private val chatDao: ChatDao,
    private val memoryDao: MemoryDao,
    private val settingsStore: SettingsDataStore,
    private val skillRouter: SkillRouter
) : ViewModel() {

    val ttsState: StateFlow<TtsUiState> = ttsManager.state
    val speechState: StateFlow<SpeechUiState> = speechManager.state

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val activeConversationIdFlow = MutableStateFlow<Long?>(null)

    val messages: StateFlow<List<MessageEntity>> = activeConversationIdFlow
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else chatDao.observeMessages(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private var cachedSettings: UserSettings = UserSettings()

    init {
        viewModelScope.launch {
            val saved = settingsStore.settings.first()
            cachedSettings = saved
            ttsManager.setSpeechRate(saved.speechRate)
            ttsManager.setLanguage(saved.language, saved.preferredVoiceFor(saved.language))
            _uiState.update {
                it.copy(
                    autoSpeakReplies = saved.autoSpeakReplies,
                    privacyNoticeAccepted = saved.privacyNoticeAccepted
                )
            }

            val lastId = saved.lastConversationId
            if (lastId != null && chatDao.getConversation(lastId) != null) {
                setActiveConversation(lastId)
            }
        }

        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                cachedSettings = settings
                _uiState.update {
                    it.copy(
                        autoSpeakReplies = settings.autoSpeakReplies,
                        privacyNoticeAccepted = settings.privacyNoticeAccepted
                    )
                }
            }
        }

        viewModelScope.launch {
            speechState.collect { speech ->
                val transcript = speech.finalTranscript
                if (!transcript.isNullOrBlank()) {
                    speechManager.consumeFinalTranscript()
                    handleUserInput(transcript)
                }
            }
        }

        // Phase 7: Continuous Conversation Mode — auto-listen after Jarvis finishes speaking
        viewModelScope.launch {
            var wasSpeaking = false
            ttsState.collect { tts ->
                if (wasSpeaking && !tts.isSpeaking &&
                    cachedSettings.conversationModeEnabled &&
                    !_uiState.value.isThinking &&
                    !speechState.value.isListening &&
                    com.jarvis.assistant.core.permissions.PermissionHelper.hasRecordAudioPermission(appContext)
                ) {
                    kotlinx.coroutines.delay(500)
                    if (cachedSettings.conversationModeEnabled && !ttsState.value.isSpeaking) {
                        speechManager.startListening(tts.currentLanguage)
                    }
                }
                wasSpeaking = tts.isSpeaking
            }
        }
    }

    fun currentOrbState(tts: TtsUiState, speech: SpeechUiState, ui: HomeUiState): OrbState {
        return when {
            speech.isListening -> OrbState.LISTENING
            ui.isThinking -> OrbState.THINKING
            tts.isSpeaking -> OrbState.SPEAKING
            else -> OrbState.IDLE
        }
    }

    fun selectLanguage(language: AppLanguage) {
        speechManager.cancel()
        ttsManager.stop()
        val preferredVoice = cachedSettings.preferredVoiceFor(language)
        ttsManager.setLanguage(language, preferredVoice)
        _uiState.update { it.copy(statusMessage = null) }
        viewModelScope.launch {
            settingsStore.setLanguage(language)
        }
    }

    fun selectVoice(voiceName: String) {
        val currentLang = ttsState.value.currentLanguage
        ttsManager.setVoice(voiceName)
        viewModelScope.launch {
            settingsStore.setVoiceForLanguage(currentLang, voiceName)
        }
    }

    fun setSpeechRate(rate: Float) {
        ttsManager.setSpeechRate(rate)
        viewModelScope.launch {
            settingsStore.setSpeechRate(rate)
        }
    }

    fun startNewChat() {
        speechManager.cancel()
        ttsManager.stop()
        activeConversationIdFlow.value = null
        _uiState.update { it.copy(activeConversationId = null, statusMessage = null) }
        viewModelScope.launch {
            settingsStore.setLastConversationId(null)
        }
    }

    fun openConversation(conversationId: Long) {
        viewModelScope.launch {
            if (chatDao.getConversation(conversationId) != null) {
                setActiveConversation(conversationId)
                settingsStore.setLastConversationId(conversationId)
            }
        }
    }

    fun onTextInputChanged(value: String) {
        _uiState.update { it.copy(textInput = value) }
    }

    fun submitTextInput() {
        val clean = _uiState.value.textInput.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(textInput = "") }
        handleUserInput(clean)
    }

    fun submitQuickPrompt(prompt: String) {
        handleUserInput(prompt)
    }

    fun onMicTapped(hasPermission: Boolean) {
        if (speechState.value.isListening) {
            speechManager.stopListening()
            return
        }
        ttsManager.stop()

        if (!hasPermission) {
            _uiState.update { it.copy(showMicRationaleDialog = true, showMicSettingsHint = false) }
            return
        }
        startListening()
    }

    fun dismissMicRationale() {
        _uiState.update { it.copy(showMicRationaleDialog = false) }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(showMicRationaleDialog = false) }
        if (granted) {
            _uiState.update { it.copy(showMicSettingsHint = false, statusMessage = null) }
            startListening()
        } else {
            _uiState.update {
                it.copy(
                    showMicSettingsHint = true,
                    statusMessage = "Microphone permission was denied. You can still type below, or enable it in App Settings."
                )
            }
        }
    }

    fun startListening() {
        speechManager.clearError()
        speechManager.startListening(ttsState.value.currentLanguage)
    }

    fun stopListening() {
        speechManager.stopListening()
    }

    fun clearSpeechError() {
        speechManager.clearError()
    }

    fun testVoice() {
        val current = ttsState.value
        if (current.isMissingVoiceData || !current.isLanguageAvailable) {
            _uiState.update { it.copy(showMissingVoiceDialog = true) }
            return
        }
        val started = ttsManager.speak(current.currentLanguage.sampleGreeting, current.currentLanguage)
        if (!started) {
            _uiState.update {
                it.copy(
                    statusMessage = current.initError
                        ?: "Could not start voice output. Please check your TTS settings."
                )
            }
        } else {
            _uiState.update { it.copy(statusMessage = null) }
        }
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun refreshVoices() {
        ttsManager.refreshVoices()
    }

    fun openMissingVoiceDialog() {
        _uiState.update { it.copy(showMissingVoiceDialog = true) }
    }

    fun dismissMissingVoiceDialog() {
        _uiState.update { it.copy(showMissingVoiceDialog = false) }
    }

    fun acceptPrivacyNotice() {
        _uiState.update { it.copy(privacyNoticeAccepted = true) }
        viewModelScope.launch {
            settingsStore.setPrivacyNoticeAccepted(true)
        }
    }

    fun confirmPendingAction() {
        val pending = _uiState.value.pendingConfirmation
        _uiState.update { it.copy(pendingConfirmation = null) }
        pending?.onConfirm?.invoke()
    }

    fun dismissPendingAction() {
        _uiState.update { it.copy(pendingConfirmation = null) }
    }

    fun dismissContactsRationale() {
        _uiState.update { it.copy(showContactsRationaleDialog = false) }
    }

    fun onContactsPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(showContactsRationaleDialog = false) }
        if (!granted) {
            _uiState.update {
                it.copy(
                    statusMessage = "Contacts permission was denied. You can still give a phone number or email directly."
                )
            }
        } else {
            _uiState.update {
                it.copy(statusMessage = "Contacts allowed locally. Ask me to call or message them again!")
            }
        }
    }

    private fun setActiveConversation(id: Long) {
        activeConversationIdFlow.value = id
        _uiState.update { it.copy(activeConversationId = id) }
    }

    /**
     * Routes every spoken or typed message through SkillRouter:
     * 1) Local offline skill match
     * 2) PrivacyGuard check
     * 3) Gemini function calling (skill selection) or normal chat
     */
    private fun handleUserInput(text: String) {
        val activeLanguage = ttsState.value.currentLanguage
        _uiState.update { it.copy(isThinking = true, statusMessage = null) }

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val conversationId = activeConversationIdFlow.value ?: run {
                val title = text.take(40).ifBlank { "New Chat" }
                val newId = chatDao.insertConversation(
                    ConversationEntity(
                        title = title,
                        languageTag = activeLanguage.bcp47Tag,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                setActiveConversation(newId)
                settingsStore.setLastConversationId(newId)
                newId
            }

            // Snapshot recent history before inserting the new message
            val recentHistory = chatDao
                .getRecentMessages(conversationId, AiConfig.MAX_HISTORY_MESSAGES)
                .reversed()
            val memories = memoryDao.getAllMemories()

            chatDao.insertMessage(
                MessageEntity(
                    conversationId = conversationId,
                    role = MessageEntity.ROLE_USER,
                    content = text,
                    languageTag = activeLanguage.bcp47Tag,
                    source = "user",
                    createdAt = now
                )
            )
            chatDao.touchConversation(conversationId, now, activeLanguage.bcp47Tag)

            val skillContext = SkillContext(
                appContext = appContext,
                currentLanguage = activeLanguage,
                onSwitchLanguage = { newLang ->
                    val preferredVoice = cachedSettings.preferredVoiceFor(newLang)
                    ttsManager.setLanguage(newLang, preferredVoice)
                    settingsStore.setLanguage(newLang)
                },
                onRequestConfirmation = { confirmation ->
                    _uiState.update { it.copy(pendingConfirmation = confirmation) }
                },
                onRequestContactsPermission = {
                    _uiState.update { it.copy(showContactsRationaleDialog = true) }
                }
            )

            val routed = skillRouter.route(
                userText = text,
                recentHistory = recentHistory,
                memories = memories,
                context = skillContext,
                personality = cachedSettings.personalityMode
            )

            val replyLanguage = routed.updatedLanguageTag
                ?.let { AppLanguage.fromTag(it) }
                ?: ttsState.value.currentLanguage

            chatDao.insertMessage(
                MessageEntity(
                    conversationId = conversationId,
                    role = MessageEntity.ROLE_ASSISTANT,
                    content = routed.text,
                    languageTag = replyLanguage.bcp47Tag,
                    source = routed.source,
                    createdAt = System.currentTimeMillis()
                )
            )
            chatDao.touchConversation(conversationId, System.currentTimeMillis(), replyLanguage.bcp47Tag)

            _uiState.update { it.copy(isThinking = false) }
            if (_uiState.value.autoSpeakReplies &&
                routed.source != "error" &&
                !ttsState.value.isMissingVoiceData &&
                ttsState.value.isLanguageAvailable
            ) {
                ttsManager.speak(routed.text, replyLanguage)
            }
        }
    }

    class Factory(
        private val appContext: Context,
        private val ttsManager: TtsManager,
        private val speechManager: SpeechManager,
        private val chatDao: ChatDao,
        private val memoryDao: MemoryDao,
        private val settingsStore: SettingsDataStore,
        private val skillRouter: SkillRouter
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                appContext = appContext.applicationContext,
                ttsManager = ttsManager,
                speechManager = speechManager,
                chatDao = chatDao,
                memoryDao = memoryDao,
                settingsStore = settingsStore,
                skillRouter = skillRouter
            ) as T
        }
    }
}
