package com.jarvis.assistant.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.jarvis.assistant.data.local.entity.CountdownEntity
import com.jarvis.assistant.data.local.entity.ExpenseEntity
import com.jarvis.assistant.data.local.entity.LifeScheduleEntity
import com.jarvis.assistant.data.local.entity.ListItemEntity
import com.jarvis.assistant.data.local.entity.MeetingEntity
import com.jarvis.assistant.data.local.entity.NoteEntity
import com.jarvis.assistant.data.local.entity.ParkingSpotEntity
import com.jarvis.assistant.data.local.entity.TimetableEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC LIMIT 20")
    suspend fun getRecent(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%' ORDER BY updatedAt DESC")
    suspend fun search(query: String): List<NoteEntity>

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)
}

@Dao
interface ListItemDao {
    @Query("SELECT * FROM list_items WHERE listType = :type ORDER BY isDone ASC, createdAt DESC")
    fun observeByType(type: String): Flow<List<ListItemEntity>>

    @Query("SELECT * FROM list_items WHERE listType = :type ORDER BY isDone ASC, createdAt DESC")
    suspend fun getByType(type: String): List<ListItemEntity>

    @Insert
    suspend fun insert(item: ListItemEntity): Long

    @Query("UPDATE list_items SET isDone = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Delete
    suspend fun delete(item: ListItemEntity)

    @Query("DELETE FROM list_items WHERE listType = :type AND isDone = 1")
    suspend fun clearCompleted(type: String)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE createdAt >= :sinceMs ORDER BY createdAt DESC")
    suspend fun getSince(sinceMs: Long): List<ExpenseEntity>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE createdAt >= :sinceMs")
    suspend fun totalSince(sinceMs: Long): Double

    @Insert
    suspend fun insert(expense: ExpenseEntity): Long

    @Delete
    suspend fun delete(expense: ExpenseEntity)
}

@Dao
interface LifeScheduleDao {
    @Query("SELECT * FROM life_schedules ORDER BY kind ASC, createdAt DESC")
    fun observeAll(): Flow<List<LifeScheduleEntity>>

    @Query("SELECT * FROM life_schedules WHERE kind = :kind ORDER BY createdAt DESC")
    suspend fun getByKind(kind: String): List<LifeScheduleEntity>

    @Insert
    suspend fun insert(entry: LifeScheduleEntity): Long

    @Query("UPDATE life_schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Delete
    suspend fun delete(entry: LifeScheduleEntity)
}

@Dao
interface CountdownDao {
    @Query("SELECT * FROM countdowns ORDER BY targetDateEpochMs ASC")
    fun observeAll(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdowns ORDER BY targetDateEpochMs ASC")
    suspend fun getAll(): List<CountdownEntity>

    @Insert
    suspend fun insert(countdown: CountdownEntity): Long

    @Delete
    suspend fun delete(countdown: CountdownEntity)
}

@Dao
interface TimetableDao {
    @Query("SELECT * FROM timetable_entries ORDER BY dayOfWeek ASC, timeSlot ASC")
    fun observeAll(): Flow<List<TimetableEntity>>

    @Query("SELECT * FROM timetable_entries WHERE LOWER(dayOfWeek) = LOWER(:day) ORDER BY timeSlot ASC")
    suspend fun getForDay(day: String): List<TimetableEntity>

    @Insert
    suspend fun insert(entry: TimetableEntity): Long

    @Delete
    suspend fun delete(entry: TimetableEntity)
}

@Dao
interface ParkingSpotDao {
    @Query("SELECT * FROM parking_spots ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<ParkingSpotEntity>>

    @Query("SELECT * FROM parking_spots ORDER BY savedAt DESC LIMIT 1")
    suspend fun getLatest(): ParkingSpotEntity?

    @Insert
    suspend fun insert(spot: ParkingSpotEntity): Long

    @Delete
    suspend fun delete(spot: ParkingSpotEntity)
}

@Dao
interface MeetingDao {
    @Query("SELECT * FROM meetings ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MeetingEntity>>

    @Insert
    suspend fun insert(meeting: MeetingEntity): Long

    @Query("UPDATE meetings SET summary = :summary WHERE id = :id")
    suspend fun updateSummary(id: Long, summary: String)

    @Delete
    suspend fun delete(meeting: MeetingEntity)
}
