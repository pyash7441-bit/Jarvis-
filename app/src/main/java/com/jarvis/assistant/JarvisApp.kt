package com.jarvis.assistant

import android.app.Application
import com.jarvis.assistant.core.health.StepCounterManager
import com.jarvis.assistant.core.media.AudioRecorderManager
import com.jarvis.assistant.core.speech.SpeechManager
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.core.system.BatteryMonitor
import com.jarvis.assistant.data.local.JarvisDatabase
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.data.remote.GeminiRepository
import com.jarvis.assistant.skills.AlarmSkill
import com.jarvis.assistant.skills.BriefingSkill
import com.jarvis.assistant.skills.CalculatorSkill
import com.jarvis.assistant.skills.CalendarReminderSkill
import com.jarvis.assistant.skills.CallSkill
import com.jarvis.assistant.skills.ClipboardRewriteSkill
import com.jarvis.assistant.skills.CountdownSkill
import com.jarvis.assistant.skills.CricketScoreSkill
import com.jarvis.assistant.skills.CurrencySkill
import com.jarvis.assistant.skills.CustomRoutineSkill
import com.jarvis.assistant.skills.DeviceInsightsSkill
import com.jarvis.assistant.skills.EmailDraftSkill
import com.jarvis.assistant.skills.ExpenseTrackerSkill
import com.jarvis.assistant.skills.FindPhoneSkill
import com.jarvis.assistant.skills.FunMoodSkill
import com.jarvis.assistant.skills.ImageGenSkill
import com.jarvis.assistant.skills.LifeScheduleSkill
import com.jarvis.assistant.skills.ListsSkill
import com.jarvis.assistant.skills.MapsNearbySkill
import com.jarvis.assistant.skills.MediaControlSkill
import com.jarvis.assistant.skills.NewsSkill
import com.jarvis.assistant.skills.NotesSkill
import com.jarvis.assistant.skills.OpenAppSkill
import com.jarvis.assistant.skills.OpenStudioSkill
import com.jarvis.assistant.skills.ParkingSpotSkill
import com.jarvis.assistant.skills.PersonalityWakeSkill
import com.jarvis.assistant.skills.QuoteSkill
import com.jarvis.assistant.skills.SafetyShortcutSkill
import com.jarvis.assistant.skills.SettingsPanelSkill
import com.jarvis.assistant.skills.SkillRegistry
import com.jarvis.assistant.skills.SkillRouter
import com.jarvis.assistant.skills.SmartHomeSkill
import com.jarvis.assistant.skills.SmsSkill
import com.jarvis.assistant.skills.SocialCaptionSkill
import com.jarvis.assistant.skills.StudyLifeCoachSkill
import com.jarvis.assistant.skills.StudyTimerSkill
import com.jarvis.assistant.skills.SwitchLanguageSkill
import com.jarvis.assistant.skills.TimerSkill
import com.jarvis.assistant.skills.TimetableSkill
import com.jarvis.assistant.skills.TorchSkill
import com.jarvis.assistant.skills.TranslateSkill
import com.jarvis.assistant.skills.UnitConverterSkill
import com.jarvis.assistant.skills.VolumeSkill
import com.jarvis.assistant.skills.WeatherSkill
import com.jarvis.assistant.skills.WebSearchSkill
import com.jarvis.assistant.skills.WhatsAppSkill

/**
 * Application entry point for Jarvis.
 * Holds app-wide lazy singletons so rotation/navigation never leaks speech engines, DB, or AI router.
 */
class JarvisApp : Application() {

    val database: JarvisDatabase by lazy {
        JarvisDatabase.getInstance(applicationContext)
    }

    val settingsStore: SettingsDataStore by lazy {
        SettingsDataStore(applicationContext)
    }

    val ttsManager: TtsManager by lazy {
        TtsManager(applicationContext)
    }

    val speechManager: SpeechManager by lazy {
        SpeechManager(applicationContext)
    }

    val audioRecorder: AudioRecorderManager by lazy {
        AudioRecorderManager(applicationContext)
    }

    val batteryMonitor: BatteryMonitor by lazy {
        BatteryMonitor(applicationContext, settingsStore, database.memoryDao(), ttsManager)
    }

    val stepCounterManager: StepCounterManager by lazy {
        StepCounterManager(applicationContext, settingsStore)
    }

    val customRoutineSkill: CustomRoutineSkill by lazy {
        CustomRoutineSkill(
            customCommandDao = database.customCommandDao(),
            routineDao = database.routineDao()
        )
    }

    private val weatherSkill: WeatherSkill by lazy {
        WeatherSkill(memoryDao = database.memoryDao())
    }

    private val newsSkill: NewsSkill by lazy {
        NewsSkill()
    }

    private val quoteSkill: QuoteSkill by lazy {
        QuoteSkill()
    }

    private val briefingSkill: BriefingSkill by lazy {
        BriefingSkill(
            weatherSkill = weatherSkill,
            newsSkill = newsSkill,
            quoteSkill = quoteSkill,
            reminderDao = database.reminderDao(),
            memoryDao = database.memoryDao()
        )
    }

    val skillRegistry: SkillRegistry by lazy {
        SkillRegistry(
            skills = listOf(
                // User-defined phrases take priority over built-ins
                customRoutineSkill,
                // Phase 1
                SwitchLanguageSkill(),
                // Phase 2 · Step 1 (Device controls — zero new permissions)
                TorchSkill(),
                VolumeSkill(),
                MediaControlSkill(),
                SettingsPanelSkill(),
                // Phase 2 · Step 2 (Apps, Clock & Calendar)
                OpenAppSkill(),
                AlarmSkill(),
                TimerSkill(),
                CalendarReminderSkill(database.reminderDao()),
                // Phase 2 · Step 3 (Communication — always confirms first!)
                CallSkill(),
                SmsSkill(),
                WhatsAppSkill(),
                EmailDraftSkill(),
                // Phase 3 (Live Information, Tools & Briefings — BriefingSkill before individual sources)
                briefingSkill,
                weatherSkill,
                newsSkill,
                CricketScoreSkill(),
                CurrencySkill(),
                UnitConverterSkill(),
                CalculatorSkill(),
                MapsNearbySkill(),
                quoteSkill,
                WebSearchSkill(),
                TranslateSkill(),
                // Phase 4 (Study, Work & Daily Life)
                NotesSkill(database.noteDao()),
                ListsSkill(database.listItemDao()),
                ExpenseTrackerSkill(database.expenseDao()),
                LifeScheduleSkill(database.lifeScheduleDao()),
                CountdownSkill(database.countdownDao()),
                TimetableSkill(database.timetableDao()),
                StudyTimerSkill(),
                ParkingSpotSkill(database.parkingSpotDao()),
                StudyLifeCoachSkill(database.noteDao()),
                // Phase 5 (Camera, Documents & Creation)
                OpenStudioSkill(),
                ClipboardRewriteSkill(),
                SocialCaptionSkill(),
                ImageGenSkill(),
                // Phase 6 (Alerts, Health, Personality & Fun)
                PersonalityWakeSkill(settingsStore, database.memoryDao()),
                DeviceInsightsSkill(batteryMonitor, stepCounterManager, settingsStore),
                FunMoodSkill(),
                // Phase 7 (Wake Word, Safety & Advanced)
                FindPhoneSkill(),
                SmartHomeSkill(settingsStore),
                SafetyShortcutSkill()
            )
        )
    }

    val geminiRepository: GeminiRepository by lazy {
        GeminiRepository(skillRegistry)
    }

    val skillRouter: SkillRouter by lazy {
        SkillRouter(skillRegistry, geminiRepository)
    }

    override fun onCreate() {
        super.onCreate()
        batteryMonitor.start()
    }

    override fun onTerminate() {
        batteryMonitor.stop()
        stepCounterManager.stopListening()
        audioRecorder.releaseQuietly()
        speechManager.destroy()
        ttsManager.shutdown()
        super.onTerminate()
    }
}
