package com.jarvis.assistant.ui.screens.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.local.entity.MemoryEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemoryViewModel(
    private val memoryDao: MemoryDao
) : ViewModel() {

    val memories: StateFlow<List<MemoryEntity>> = memoryDao
        .observeMemories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun saveMemory(label: String, value: String, existingId: Long? = null) {
        val cleanLabel = label.trim()
        val cleanValue = value.trim()
        if (cleanLabel.isEmpty() || cleanValue.isEmpty()) return

        viewModelScope.launch {
            if (existingId != null) {
                memoryDao.updateMemory(
                    MemoryEntity(
                        id = existingId,
                        label = cleanLabel,
                        value = cleanValue,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else {
                memoryDao.upsertMemory(
                    MemoryEntity(
                        label = cleanLabel,
                        value = cleanValue,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            memoryDao.deleteMemory(id)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryDao.deleteAllMemories()
        }
    }

    class Factory(private val memoryDao: MemoryDao) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MemoryViewModel(memoryDao) as T
        }
    }
}
