package com.jarvis.assistant.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local reminder saved on the phone (also optionally opened in the Calendar app).
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val dueText: String = "",
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
