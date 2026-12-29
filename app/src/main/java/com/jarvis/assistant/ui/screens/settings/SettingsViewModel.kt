package com.jarvis.assistant.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.core.speech.TtsUiState
import com.jarvis.assistant.data.local.dao.ChatDao
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.data.preferences.UserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val ttsManager: TtsManager,
    private val settingsStore: SettingsDataStore,
    private val chatDao: ChatDao,
    private val memoryDao: MemoryDao
) : ViewModel() {

    val ttsState: StateFlow<TtsUiState> = ttsManager.state

    val userSettings: StateFlow<UserSettings> = settingsStore.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettings()
        )

    fun selectLanguage(language: AppLanguage) {
        viewModelScope.launch {
            val saved = settingsStore.settings.first()
            ttsManager.stop()
            ttsManager.setLanguage(language, saved.preferredVoiceFor(language))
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

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAutoSpeakReplies(enabled)
        }
    }

    fun testVoice() {
        val current = ttsState.value
        ttsManager.speak(current.currentLanguage.sampleGreeting, current.currentLanguage)
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun refreshVoices() {
        ttsManager.refreshVoices()
    }

    fun clearAllChats() {
        viewModelScope.launch {
            chatDao.deleteAllConversations()
            settingsStore.setLastConversationId(null)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryDao.deleteAllMemories()
        }
    }

    class Factory(
        private val ttsManager: TtsManager,
        private val settingsStore: SettingsDataStore,
        private val chatDao: ChatDao,
        private val memoryDao: MemoryDao
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(ttsManager, settingsStore, chatDao, memoryDao) as T
        }
    }
}
