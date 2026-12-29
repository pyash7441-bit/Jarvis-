package com.jarvis.assistant.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * User-defined custom command such as "study mode".
 * `actions` uses semicolon-separated steps, e.g.:
 * "volume:set:media:15;torch:off;timer:25m;say:Study mode started"
 */
@Entity(
    tableName = "custom_commands",
    indices = [Index(value = ["triggerPhrase"], unique = true)]
)
data class CustomCommandEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val triggerPhrase: String,
    val actions: String,
    val description: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
