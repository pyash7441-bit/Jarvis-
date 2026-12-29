package com.jarvis.assistant.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Stores user facts and preferences (e.g. name, city, favorite tone) locally on the device.
 * The user can view, edit, and delete every single memory entry in Step 6.
 */
@Entity(
    tableName = "user_memories",
    indices = [Index(value = ["label"], unique = true)]
)
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val value: String,
    val updatedAt: Long = System.currentTimeMillis()
)
