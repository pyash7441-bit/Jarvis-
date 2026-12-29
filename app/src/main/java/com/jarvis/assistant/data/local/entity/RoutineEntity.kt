package com.jarvis.assistant.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Multi-step routine such as "good night" (set alarm, lower volume, turn off torch).
 * `actions` uses semicolon-separated steps, e.g.:
 * "torch:off;volume:set:media:10;alarm:07:00;say:Good night!"
 */
@Entity(
    tableName = "routines",
    indices = [Index(value = ["name"], unique = true)]
)
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val actions: String,
    val description: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
