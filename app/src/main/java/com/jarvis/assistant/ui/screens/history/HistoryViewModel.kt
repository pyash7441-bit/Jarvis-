package com.jarvis.assistant.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.data.local.dao.ChatDao
import com.jarvis.assistant.data.local.entity.ConversationEntity
import com.jarvis.assistant.data.preferences.SettingsDataStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val chatDao: ChatDao,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    val conversations: StateFlow<List<ConversationEntity>> = chatDao
        .observeConversations()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            chatDao.deleteConversation(id)
            val saved = settingsStore.settings.first()
            if (saved.lastConversationId == id) {
                settingsStore.setLastConversationId(null)
            }
        }
    }

    fun deleteAllConversations() {
        viewModelScope.launch {
            chatDao.deleteAllConversations()
            settingsStore.setLastConversationId(null)
        }
    }

    class Factory(
        private val chatDao: ChatDao,
        private val settingsStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HistoryViewModel(chatDao, settingsStore) as T
        }
    }
}
