package com.jarvis.assistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.jarvis.assistant.data.local.dao.ChatDao
import com.jarvis.assistant.data.local.dao.CountdownDao
import com.jarvis.assistant.data.local.dao.CustomCommandDao
import com.jarvis.assistant.data.local.dao.ExpenseDao
import com.jarvis.assistant.data.local.dao.LifeScheduleDao
import com.jarvis.assistant.data.local.dao.ListItemDao
import com.jarvis.assistant.data.local.dao.MeetingDao
import com.jarvis.assistant.data.local.dao.MemoryDao
import com.jarvis.assistant.data.local.dao.NoteDao
import com.jarvis.assistant.data.local.dao.ParkingSpotDao
import com.jarvis.assistant.data.local.dao.ReminderDao
import com.jarvis.assistant.data.local.dao.RoutineDao
import com.jarvis.assistant.data.local.dao.TimetableDao
import com.jarvis.assistant.data.local.entity.ConversationEntity
import com.jarvis.assistant.data.local.entity.CountdownEntity
import com.jarvis.assistant.data.local.entity.CustomCommandEntity
import com.jarvis.assistant.data.local.entity.ExpenseEntity
import com.jarvis.assistant.data.local.entity.LifeScheduleEntity
import com.jarvis.assistant.data.local.entity.ListItemEntity
import com.jarvis.assistant.data.local.entity.MeetingEntity
import com.jarvis.assistant.data.local.entity.MemoryEntity
import com.jarvis.assistant.data.local.entity.MessageEntity
import com.jarvis.assistant.data.local.entity.NoteEntity
import com.jarvis.assistant.data.local.entity.ParkingSpotEntity
import com.jarvis.assistant.data.local.entity.ReminderEntity
import com.jarvis.assistant.data.local.entity.RoutineEntity
import com.jarvis.assistant.data.local.entity.TimetableEntity

/**
 * Local Room database for Jarvis.
 * v1: conversations, messages, user_memories (Phase 1)
 * v2: reminders, custom_commands, routines (Phase 2)
 * v3: notes, list_items, expenses, life_schedules, countdowns, timetable_entries,
 *     parking_spots, meetings (Phase 4) — migrated safely without losing any earlier data.
 */
@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MemoryEntity::class,
        ReminderEntity::class,
        CustomCommandEntity::class,
        RoutineEntity::class,
        NoteEntity::class,
        ListItemEntity::class,
        ExpenseEntity::class,
        LifeScheduleEntity::class,
        CountdownEntity::class,
        TimetableEntity::class,
        ParkingSpotEntity::class,
        MeetingEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class JarvisDatabase : RoomDatabase() {

    abstract fun chatDao(): ChatDao
    abstract fun memoryDao(): MemoryDao
    abstract fun reminderDao(): ReminderDao
    abstract fun customCommandDao(): CustomCommandDao
    abstract fun routineDao(): RoutineDao
    abstract fun noteDao(): NoteDao
    abstract fun listItemDao(): ListItemDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun lifeScheduleDao(): LifeScheduleDao
    abstract fun countdownDao(): CountdownDao
    abstract fun timetableDao(): TimetableDao
    abstract fun parkingSpotDao(): ParkingSpotDao
    abstract fun meetingDao(): MeetingDao

    companion object {
        private const val DB_NAME = "jarvis.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `dueText` TEXT NOT NULL,
                        `isDone` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_commands` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `triggerPhrase` TEXT NOT NULL,
                        `actions` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_commands_triggerPhrase` ON `custom_commands` (`triggerPhrase`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `routines` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `actions` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_routines_name` ON `routines` (`name`)"
                )
                seedDefaults(db)
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `list_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `listType` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `isDone` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expenses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `amount` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `life_schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `scheduleText` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `countdowns` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `targetDateEpochMs` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `timetable_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dayOfWeek` TEXT NOT NULL,
                        `timeSlot` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `location` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `parking_spots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `note` TEXT NOT NULL,
                        `latitude` REAL,
                        `longitude` REAL,
                        `savedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meetings` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `audioPath` TEXT NOT NULL,
                        `durationSec` INTEGER NOT NULL,
                        `summary` TEXT NOT NULL,
                        `consentConfirmed` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val SEED_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                seedDefaults(db)
            }
        }

        private fun seedDefaults(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            db.execSQL(
                "INSERT OR IGNORE INTO custom_commands (triggerPhrase, actions, description, updatedAt) VALUES (?, ?, ?, ?)",
                arrayOf(
                    "study mode",
                    "volume:set:media:15;torch:off;timer:25m;say:Study mode started. Focus for 25 minutes!",
                    "Lower media volume, turn off torch, start a 25-minute Pomodoro timer",
                    now
                )
            )
            db.execSQL(
                "INSERT OR IGNORE INTO routines (name, actions, description, updatedAt) VALUES (?, ?, ?, ?)",
                arrayOf(
                    "good night",
                    "torch:off;volume:set:media:10;alarm:07:00;say:Good night! Torch is off, volume lowered, and alarm set for 7 AM.",
                    "Turn off torch, lower volume, and set a 7:00 AM alarm",
                    now
                )
            )
        }

        @Volatile
        private var instance: JarvisDatabase? = null

        fun getInstance(context: Context): JarvisDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    JarvisDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .addCallback(SEED_CALLBACK)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
