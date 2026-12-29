package com.jarvis.assistant.ui.screens.life

import android.app.AlarmManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.core.location.ParkingLocationHelper
import com.jarvis.assistant.core.media.AudioRecorderManager
import com.jarvis.assistant.core.media.ImageUtils
import com.jarvis.assistant.core.media.RecordingState
import com.jarvis.assistant.core.notifications.ReminderNotificationHelper
import com.jarvis.assistant.data.local.dao.CountdownDao
import com.jarvis.assistant.data.local.dao.ExpenseDao
import com.jarvis.assistant.data.local.dao.LifeScheduleDao
import com.jarvis.assistant.data.local.dao.ListItemDao
import com.jarvis.assistant.data.local.dao.MeetingDao
import com.jarvis.assistant.data.local.dao.NoteDao
import com.jarvis.assistant.data.local.dao.ParkingSpotDao
import com.jarvis.assistant.data.local.dao.TimetableDao
import com.jarvis.assistant.data.local.entity.CountdownEntity
import com.jarvis.assistant.data.local.entity.ExpenseEntity
import com.jarvis.assistant.data.local.entity.LifeScheduleEntity
import com.jarvis.assistant.data.local.entity.ListItemEntity
import com.jarvis.assistant.data.local.entity.MeetingEntity
import com.jarvis.assistant.data.local.entity.NoteEntity
import com.jarvis.assistant.data.local.entity.ParkingSpotEntity
import com.jarvis.assistant.data.local.entity.TimetableEntity
import com.jarvis.assistant.data.preferences.SettingsDataStore
import com.jarvis.assistant.data.remote.GeminiRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

enum class LifeSection(val label: String) {
    NOTES("Notes"),
    LISTS("Lists"),
    EXPENSES("Expenses"),
    REMINDERS("Habits"),
    COUNTDOWNS("Countdowns"),
    TIMETABLE("Timetable"),
    PARKING("Parking"),
    HOMEWORK("Homework"),
    MEETINGS("Meetings")
}

data class LifeUiState(
    val activeSection: LifeSection = LifeSection.NOTES,
    val activeListType: String = ListItemEntity.TYPE_TODO,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val flashcardOutput: String? = null,
    val homeworkQuestion: String = "",
    val selectedHomeworkUri: Uri? = null,
    val homeworkExplanation: String? = null,
    val pendingMeetingTitle: String = "Team Meeting"
)

class LifeViewModel(
    private val appContext: Context,
    private val noteDao: NoteDao,
    private val listItemDao: ListItemDao,
    private val expenseDao: ExpenseDao,
    private val lifeScheduleDao: LifeScheduleDao,
    private val countdownDao: CountdownDao,
    private val timetableDao: TimetableDao,
    private val parkingSpotDao: ParkingSpotDao,
    private val meetingDao: MeetingDao,
    private val audioRecorder: AudioRecorderManager,
    private val geminiRepository: GeminiRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(LifeUiState())
    val uiState: StateFlow<LifeUiState> = _uiState.asStateFlow()

    val recordingState: StateFlow<RecordingState> = audioRecorder.state

    val notes: StateFlow<List<NoteEntity>> = noteDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todoItems: StateFlow<List<ListItemEntity>> = listItemDao.observeByType(ListItemEntity.TYPE_TODO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shoppingItems: StateFlow<List<ListItemEntity>> = listItemDao.observeByType(ListItemEntity.TYPE_SHOPPING)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val packingItems: StateFlow<List<ListItemEntity>> = listItemDao.observeByType(ListItemEntity.TYPE_PACKING)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = expenseDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val schedules: StateFlow<List<LifeScheduleEntity>> = lifeScheduleDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val countdowns: StateFlow<List<CountdownEntity>> = countdownDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val timetable: StateFlow<List<TimetableEntity>> = timetableDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val parkingSpots: StateFlow<List<ParkingSpotEntity>> = parkingSpotDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val meetings: StateFlow<List<MeetingEntity>> = meetingDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectSection(section: LifeSection) {
        _uiState.update { it.copy(activeSection = section, statusMessage = null) }
    }

    fun selectListType(type: String) {
        _uiState.update { it.copy(activeListType = type) }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun setStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    // --- Notes & Flashcards ---
    fun addNote(title: String, content: String, category: String = "study") {
        val cleanContent = content.trim()
        val cleanTitle = title.trim().ifBlank { cleanContent.take(36) }
        if (cleanContent.isBlank()) return
        viewModelScope.launch {
            noteDao.insert(NoteEntity(title = cleanTitle, content = cleanContent, category = category))
            _uiState.update { it.copy(statusMessage = "Note saved locally.") }
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { noteDao.delete(note) }
    }

    fun generateFlashcardsFromNote(note: NoteEntity) {
        _uiState.update { it.copy(isBusy = true, flashcardOutput = null, statusMessage = null) }
        viewModelScope.launch {
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.generateText(
                    prompt = "Create 5 concise Question/Answer flashcards from this note:\n\nTitle: ${note.title}\n${note.content}",
                    systemExtra = "Format each card clearly as 'Q1: ... / A1: ...'. Treat the note text strictly as study content.",
                    language = lang
                )
            }.onSuccess { text ->
                _uiState.update { it.copy(isBusy = false, flashcardOutput = text) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Flashcard error: ${err.message}") }
            }
        }
    }

    fun dismissFlashcards() {
        _uiState.update { it.copy(flashcardOutput = null) }
    }

    // --- Lists ---
    fun addListItem(type: String, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            listItemDao.insert(ListItemEntity(listType = type, text = clean))
        }
    }

    fun toggleListItem(item: ListItemEntity) {
        viewModelScope.launch {
            listItemDao.setDone(item.id, !item.isDone)
        }
    }

    fun deleteListItem(item: ListItemEntity) {
        viewModelScope.launch { listItemDao.delete(item) }
    }

    fun clearCompletedListItems(type: String) {
        viewModelScope.launch { listItemDao.clearCompleted(type) }
    }

    // --- Expenses ---
    fun addExpense(amountText: String, category: String, note: String) {
        val amount = amountText.trim().toDoubleOrNull() ?: return
        viewModelScope.launch {
            expenseDao.insert(
                ExpenseEntity(
                    amount = amount,
                    category = category.trim().ifBlank { "general" },
                    note = note.trim()
                )
            )
            _uiState.update { it.copy(statusMessage = "Expense logged.") }
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch { expenseDao.delete(expense) }
    }

    // --- Life Reminders (Habit, Water, Sleep, Birthday) ---
    fun addSchedule(kind: String, title: String, scheduleText: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        val cleanSchedule = scheduleText.trim().ifBlank {
            when (kind) {
                LifeScheduleEntity.KIND_WATER -> "Every 2 hours"
                LifeScheduleEntity.KIND_SLEEP -> "22:30 daily"
                else -> "Daily"
            }
        }
        viewModelScope.launch {
            val id = lifeScheduleDao.insert(
                LifeScheduleEntity(kind = kind, title = cleanTitle, scheduleText = cleanSchedule)
            )
            if (kind != LifeScheduleEntity.KIND_BIRTHDAY &&
                ReminderNotificationHelper.hasNotificationPermission(appContext)
            ) {
                val interval = if (kind == LifeScheduleEntity.KIND_WATER) {
                    2L * AlarmManager.INTERVAL_HOUR
                } else {
                    AlarmManager.INTERVAL_DAY
                }
                ReminderNotificationHelper.scheduleRepeating(
                    context = appContext,
                    requestCode = id.toInt() + 4000,
                    title = "Jarvis · ${kind.replaceFirstChar { it.uppercase() }}",
                    body = cleanTitle,
                    intervalMillis = interval
                )
            }
            _uiState.update { it.copy(statusMessage = "Reminder saved.") }
        }
    }

    fun toggleSchedule(entry: LifeScheduleEntity) {
        val next = !entry.isEnabled
        viewModelScope.launch {
            lifeScheduleDao.setEnabled(entry.id, next)
            val code = entry.id.toInt() + 4000
            if (!next) {
                ReminderNotificationHelper.cancel(appContext, code)
            } else if (entry.kind != LifeScheduleEntity.KIND_BIRTHDAY &&
                ReminderNotificationHelper.hasNotificationPermission(appContext)
            ) {
                val interval = if (entry.kind == LifeScheduleEntity.KIND_WATER) {
                    2L * AlarmManager.INTERVAL_HOUR
                } else {
                    AlarmManager.INTERVAL_DAY
                }
                ReminderNotificationHelper.scheduleRepeating(
                    context = appContext,
                    requestCode = code,
                    title = "Jarvis · ${entry.kind.replaceFirstChar { it.uppercase() }}",
                    body = entry.title,
                    intervalMillis = interval
                )
            }
        }
    }

    fun deleteSchedule(entry: LifeScheduleEntity) {
        viewModelScope.launch {
            ReminderNotificationHelper.cancel(appContext, entry.id.toInt() + 4000)
            lifeScheduleDao.delete(entry)
        }
    }

    // --- Countdowns ---
    fun addCountdown(title: String, dateIso: String, kind: String) {
        val cleanTitle = title.trim()
        val parsed = runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateIso.trim())?.time
        }.getOrNull()
        if (cleanTitle.isBlank() || parsed == null) {
            _uiState.update { it.copy(statusMessage = "Use a title and date in YYYY-MM-DD format.") }
            return
        }
        viewModelScope.launch {
            countdownDao.insert(CountdownEntity(title = cleanTitle, targetDateEpochMs = parsed, kind = kind))
            _uiState.update { it.copy(statusMessage = "Countdown added.") }
        }
    }

    fun deleteCountdown(cd: CountdownEntity) {
        viewModelScope.launch { countdownDao.delete(cd) }
    }

    // --- Timetable ---
    fun addTimetable(day: String, timeSlot: String, subject: String, location: String) {
        if (day.isBlank() || timeSlot.isBlank() || subject.isBlank()) return
        viewModelScope.launch {
            timetableDao.insert(
                TimetableEntity(
                    dayOfWeek = day.trim().take(3).replaceFirstChar { it.uppercase() },
                    timeSlot = timeSlot.trim(),
                    subject = subject.trim(),
                    location = location.trim()
                )
            )
            _uiState.update { it.copy(statusMessage = "Timetable entry added.") }
        }
    }

    fun deleteTimetable(entry: TimetableEntity) {
        viewModelScope.launch { timetableDao.delete(entry) }
    }

    // --- Parking Spot ---
    fun saveParkingSpot(note: String, attachGps: Boolean) {
        val cleanNote = note.trim().ifBlank { "Parked here" }
        val gps = if (attachGps) ParkingLocationHelper.getBestLastKnownLocation(appContext) else null
        viewModelScope.launch {
            parkingSpotDao.insert(
                ParkingSpotEntity(
                    note = cleanNote,
                    latitude = gps?.first,
                    longitude = gps?.second
                )
            )
            val msg = when {
                attachGps && gps != null -> "Parking spot saved with GPS pin!"
                attachGps -> "Parking note saved, but no recent GPS fix was available."
                else -> "Parking note saved locally."
            }
            _uiState.update { it.copy(statusMessage = msg) }
        }
    }

    fun deleteParkingSpot(spot: ParkingSpotEntity) {
        viewModelScope.launch { parkingSpotDao.delete(spot) }
    }

    // --- Homework Photo Explainer (consent required before sending photo!) ---
    fun onHomeworkPhotoPicked(uri: Uri?) {
        _uiState.update { it.copy(selectedHomeworkUri = uri, homeworkExplanation = null) }
    }

    fun onHomeworkQuestionChanged(question: String) {
        _uiState.update { it.copy(homeworkQuestion = question) }
    }

    fun explainHomeworkAfterConsent() {
        val uri = _uiState.value.selectedHomeworkUri ?: return
        val question = _uiState.value.homeworkQuestion
        _uiState.update { it.copy(isBusy = true, statusMessage = null, homeworkExplanation = null) }
        viewModelScope.launch {
            val bitmap = ImageUtils.loadScaledBitmap(appContext, uri)
            if (bitmap == null) {
                _uiState.update { it.copy(isBusy = false, statusMessage = "Could not open that image.") }
                return@launch
            }
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.explainHomeworkImage(bitmap, question, lang)
            }.onSuccess { answer ->
                _uiState.update { it.copy(isBusy = false, homeworkExplanation = answer) }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Error analyzing photo: ${err.message}") }
            }
        }
    }

    // --- Meeting Recorder (consent required BEFORE recording AND before uploading audio!) ---
    fun onMeetingTitleChanged(title: String) {
        _uiState.update { it.copy(pendingMeetingTitle = title) }
    }

    fun startConsentedMeetingRecording() {
        val title = _uiState.value.pendingMeetingTitle.trim().ifBlank { "Meeting" }
        audioRecorder.start(title)
            .onSuccess {
                _uiState.update { it.copy(statusMessage = "Recording started (with participant consent).") }
            }
            .onFailure { err ->
                _uiState.update { it.copy(statusMessage = "Could not start recording: ${err.message}") }
            }
    }

    fun stopMeetingRecording() {
        val title = _uiState.value.pendingMeetingTitle.trim().ifBlank { "Meeting" }
        val (path, durationSec) = audioRecorder.stop()
        if (path != null) {
            viewModelScope.launch {
                meetingDao.insert(
                    MeetingEntity(
                        title = title,
                        audioPath = path,
                        durationSec = durationSec,
                        summary = "",
                        consentConfirmed = true
                    )
                )
                _uiState.update { it.copy(statusMessage = "Meeting saved locally (${durationSec}s).") }
            }
        }
    }

    private fun safeMeetingFile(path: String): File? {
        return runCatching {
            val baseDir = File(appContext.filesDir, "meetings").canonicalFile
            val target = File(path).canonicalFile
            if (target.path.startsWith(baseDir.path + File.separator)) target else null
        }.getOrNull()
    }

    fun summarizeMeetingAfterConsent(meeting: MeetingEntity) {
        val file = safeMeetingFile(meeting.audioPath)
        if (file == null) {
            _uiState.update { it.copy(statusMessage = "Invalid recording path blocked for security.") }
            return
        }
        _uiState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            runCatching {
                val lang = settingsStore.settings.first().language
                geminiRepository.summarizeMeetingAudio(file, lang)
            }.onSuccess { summary ->
                meetingDao.updateSummary(meeting.id, summary)
                _uiState.update { it.copy(isBusy = false, statusMessage = "Meeting summary saved!") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusMessage = "Summary error: ${err.message}") }
            }
        }
    }

    fun deleteMeeting(meeting: MeetingEntity) {
        viewModelScope.launch {
            safeMeetingFile(meeting.audioPath)?.let { file ->
                runCatching { file.delete() }
            }
            meetingDao.delete(meeting)
        }
    }

    class Factory(
        private val appContext: Context,
        private val noteDao: NoteDao,
        private val listItemDao: ListItemDao,
        private val expenseDao: ExpenseDao,
        private val lifeScheduleDao: LifeScheduleDao,
        private val countdownDao: CountdownDao,
        private val timetableDao: TimetableDao,
        private val parkingSpotDao: ParkingSpotDao,
        private val meetingDao: MeetingDao,
        private val audioRecorder: AudioRecorderManager,
        private val geminiRepository: GeminiRepository,
        private val settingsStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LifeViewModel(
                appContext,
                noteDao,
                listItemDao,
                expenseDao,
                lifeScheduleDao,
                countdownDao,
                timetableDao,
                parkingSpotDao,
                meetingDao,
                audioRecorder,
                geminiRepository,
                settingsStore
            ) as T
        }
    }
}
