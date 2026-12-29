package com.jarvis.assistant.ui.screens.routines

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.data.local.dao.CustomCommandDao
import com.jarvis.assistant.data.local.dao.ReminderDao
import com.jarvis.assistant.data.local.dao.RoutineDao
import com.jarvis.assistant.data.local.entity.CustomCommandEntity
import com.jarvis.assistant.data.local.entity.ReminderEntity
import com.jarvis.assistant.data.local.entity.RoutineEntity
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.skills.CustomRoutineSkill
import com.jarvis.assistant.skills.SkillContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoutinesViewModel(
    private val appContext: Context,
    private val reminderDao: ReminderDao,
    private val customCommandDao: CustomCommandDao,
    private val routineDao: RoutineDao,
    private val customRoutineSkill: CustomRoutineSkill,
    private val ttsManager: TtsManager,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    val reminders: StateFlow<List<ReminderEntity>> = reminderDao
        .observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customCommands: StateFlow<List<CustomCommandEntity>> = customCommandDao
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = routineDao
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _lastRunMessage = MutableStateFlow<String?>(null)
    val lastRunMessage: StateFlow<String?> = _lastRunMessage.asStateFlow()

    fun clearMessage() {
        _lastRunMessage.value = null
    }

    fun addReminder(title: String, dueText: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            reminderDao.insert(ReminderEntity(title = clean, dueText = dueText.trim()))
        }
    }

    fun toggleReminder(id: Long, isDone: Boolean) {
        viewModelScope.launch {
            reminderDao.setDone(id, isDone)
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            reminderDao.delete(id)
        }
    }

    fun saveCustomCommand(trigger: String, actions: String, description: String) {
        val cleanTrigger = trigger.trim().lowercase()
        val cleanActions = actions.trim()
        if (cleanTrigger.isEmpty() || cleanActions.isEmpty()) return
        viewModelScope.launch {
            customCommandDao.upsert(
                CustomCommandEntity(
                    triggerPhrase = cleanTrigger,
                    actions = cleanActions,
                    description = description.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteCustomCommand(id: Long) {
        viewModelScope.launch {
            customCommandDao.delete(id)
        }
    }

    fun saveRoutine(name: String, actions: String, description: String) {
        val cleanName = name.trim().lowercase()
        val cleanActions = actions.trim()
        if (cleanName.isEmpty() || cleanActions.isEmpty()) return
        viewModelScope.launch {
            routineDao.upsert(
                RoutineEntity(
                    name = cleanName,
                    actions = cleanActions,
                    description = description.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteRoutine(id: Long) {
        viewModelScope.launch {
            routineDao.delete(id)
        }
    }

    fun runActions(name: String, actions: String) {
        viewModelScope.launch {
            val saved = settingsStore.settings.first()
            val ctx = SkillContext(
                appContext = appContext,
                currentLanguage = saved.language,
                onSwitchLanguage = { newLang ->
                    ttsManager.setLanguage(newLang, saved.preferredVoiceFor(newLang))
                    settingsStore.setLanguage(newLang)
                }
            )
            val result = customRoutineSkill.executeActions(name, actions, ctx)
            _lastRunMessage.value = result.spokenReply
            if (saved.autoSpeakReplies &&
                !ttsManager.state.value.isMissingVoiceData &&
                ttsManager.state.value.isLanguageAvailable
            ) {
                ttsManager.speak(result.spokenReply, AppLanguage.fromTag(saved.language.bcp47Tag))
            }
        }
    }

    class Factory(
        private val appContext: Context,
        private val reminderDao: ReminderDao,
        private val customCommandDao: CustomCommandDao,
        private val routineDao: RoutineDao,
        private val customRoutineSkill: CustomRoutineSkill,
        private val ttsManager: TtsManager,
        private val settingsStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RoutinesViewModel(
                appContext = appContext.applicationContext,
                reminderDao = reminderDao,
                customCommandDao = customCommandDao,
                routineDao = routineDao,
                customRoutineSkill = customRoutineSkill,
                ttsManager = ttsManager,
                settingsStore = settingsStore
            ) as T
        }
    }
}
