package com.jarvis.assistant.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String = "general",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "list_items")
data class ListItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** One of: "todo", "shopping", "packing" */
    val listType: String,
    val text: String,
    val isDone: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_TODO = "todo"
        const val TYPE_SHOPPING = "shopping"
        const val TYPE_PACKING = "packing"
    }
}

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val currency: String = "INR",
    val category: String = "general",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "life_schedules")
data class LifeScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** One of: "habit", "water", "sleep", "birthday" */
    val kind: String,
    val title: String,
    val scheduleText: String,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val KIND_HABIT = "habit"
        const val KIND_WATER = "water"
        const val KIND_SLEEP = "sleep"
        const val KIND_BIRTHDAY = "birthday"
    }
}

@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetDateEpochMs: Long,
    /** One of: "exam", "event" */
    val kind: String = "event",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "timetable_entries")
data class TimetableEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayOfWeek: String,
    val timeSlot: String,
    val subject: String,
    val location: String = ""
)

@Entity(tableName = "parking_spots")
data class ParkingSpotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val note: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "meetings")
data class MeetingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val audioPath: String,
    val durationSec: Int = 0,
    val summary: String = "",
    val consentConfirmed: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
