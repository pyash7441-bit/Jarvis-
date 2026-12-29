package com.jarvis.assistant.ui.screens.life

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.core.location.ParkingLocationHelper
import com.jarvis.assistant.core.notifications.ReminderNotificationHelper
import com.jarvis.assistant.core.permissions.PermissionHelper
import com.jarvis.assistant.data.local.entity.LifeScheduleEntity
import com.jarvis.assistant.data.local.entity.ListItemEntity
import com.jarvis.assistant.data.local.entity.MeetingEntity
import com.jarvis.assistant.data.local.entity.NoteEntity
import com.jarvis.assistant.skills.CountdownSkill
import com.jarvis.assistant.ui.components.ConfirmDialog
import com.jarvis.assistant.ui.components.PermissionRationaleDialog
import com.jarvis.assistant.ui.theme.JarvisRose
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun LifeScreen(
    viewModel: LifeViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recording by viewModel.recordingState.collectAsStateWithLifecycle()

    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val todoItems by viewModel.todoItems.collectAsStateWithLifecycle()
    val shoppingItems by viewModel.shoppingItems.collectAsStateWithLifecycle()
    val packingItems by viewModel.packingItems.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val countdowns by viewModel.countdowns.collectAsStateWithLifecycle()
    val timetable by viewModel.timetable.collectAsStateWithLifecycle()
    val parkingSpots by viewModel.parkingSpots.collectAsStateWithLifecycle()
    val meetings by viewModel.meetings.collectAsStateWithLifecycle()

    // Dialog states
    var pendingDeleteConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var pendingFlashcardNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showHomeworkConsentDialog by remember { mutableStateOf(false) }
    var showMeetingConsentDialog by remember { mutableStateOf(false) }
    var pendingSummarizeMeeting by remember { mutableStateOf<MeetingEntity?>(null) }
    var showNotifRationale by remember { mutableStateOf(false) }
    var showLocationRationale by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }

    // Android Photo Picker (no broad READ_MEDIA_IMAGES permission needed!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        viewModel.onHomeworkPhotoPicked(uri)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setStatus(
            if (granted) "Notifications allowed for daily reminders."
            else "Notification permission denied. Reminders stay saved in the app."
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val ok = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.setStatus(
            if (ok) "Location allowed! Tap 'Save with GPS' to pin your spot."
            else "Location denied. You can still save text parking notes."
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showMeetingConsentDialog = true
        } else {
            viewModel.setStatus("Microphone permission is needed to record meetings.")
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Life Hub", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Study, Work & Daily Life · Phase 4",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Live Meeting Recording indicator (ALWAYS visible when recording is ON!)
        if (recording.isRecording) {
            Surface(
                color = JarvisRose.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.FiberManualRecord,
                            contentDescription = "Recording active",
                            tint = JarvisRose
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "REC ON · ${recording.elapsedSeconds}s (consent confirmed)",
                            color = JarvisRose,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Button(
                        onClick = { viewModel.stopMeetingRecording() },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisRose)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop")
                        Spacer(Modifier.width(4.dp))
                        Text("Stop")
                    }
                }
            }
        }

        // Section chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LifeSection.entries) { section ->
                FilterChip(
                    selected = uiState.activeSection == section,
                    onClick = { viewModel.selectSection(section) },
                    label = { Text(section.label) }
                )
            }
        }

        if (uiState.isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        }

        uiState.statusMessage?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.clearStatus() }) { Text("OK") }
                }
            }
        }

        when (uiState.activeSection) {
            LifeSection.NOTES -> NotesSection(
                notes = notes,
                flashcardOutput = uiState.flashcardOutput,
                onDismissFlashcards = viewModel::dismissFlashcards,
                onAdd = viewModel::addNote,
                onRequestFlashcards = { pendingFlashcardNote = it },
                onRequestDelete = { note ->
                    pendingDeleteConfirm = "Delete note \"${note.title}\"?" to { viewModel.deleteNote(note) }
                }
            )

            LifeSection.LISTS -> ListsSection(
                activeType = uiState.activeListType,
                onSelectType = viewModel::selectListType,
                items = when (uiState.activeListType) {
                    ListItemEntity.TYPE_SHOPPING -> shoppingItems
                    ListItemEntity.TYPE_PACKING -> packingItems
                    else -> todoItems
                },
                onAdd = { text -> viewModel.addListItem(uiState.activeListType, text) },
                onToggle = viewModel::toggleListItem,
                onDelete = viewModel::deleteListItem,
                onClearDone = { viewModel.clearCompletedListItems(uiState.activeListType) }
            )

            LifeSection.EXPENSES -> ExpensesSection(
                expenses = expenses,
                onAdd = viewModel::addExpense,
                onRequestDelete = { exp ->
                    pendingDeleteConfirm = "Delete ₹${exp.amount} expense?" to { viewModel.deleteExpense(exp) }
                }
            )

            LifeSection.REMINDERS -> RemindersSection(
                schedules = schedules,
                hasNotifPermission = ReminderNotificationHelper.hasNotificationPermission(context),
                onRequestNotifPermission = { showNotifRationale = true },
                onAdd = viewModel::addSchedule,
                onToggle = viewModel::toggleSchedule,
                onRequestDelete = { item ->
                    pendingDeleteConfirm = "Delete reminder \"${item.title}\"?" to { viewModel.deleteSchedule(item) }
                }
            )

            LifeSection.COUNTDOWNS -> CountdownsSection(
                countdowns = countdowns,
                onAdd = viewModel::addCountdown,
                onRequestDelete = { cd ->
                    pendingDeleteConfirm = "Delete countdown \"${cd.title}\"?" to { viewModel.deleteCountdown(cd) }
                }
            )

            LifeSection.TIMETABLE -> TimetableSection(
                entries = timetable,
                onAdd = viewModel::addTimetable,
                onRequestDelete = { entry ->
                    pendingDeleteConfirm = "Delete ${entry.subject} slot?" to { viewModel.deleteTimetable(entry) }
                }
            )

            LifeSection.PARKING -> ParkingSection(
                spots = parkingSpots,
                hasLocationPermission = ParkingLocationHelper.hasLocationPermission(context),
                onRequestLocationPermission = { showLocationRationale = true },
                onSave = viewModel::saveParkingSpot,
                onNavigate = { lat, lon ->
                    val uri = Uri.parse("google.navigation:q=$lat,$lon&mode=w")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                },
                onRequestDelete = { spot ->
                    pendingDeleteConfirm = "Delete parking spot?" to { viewModel.deleteParkingSpot(spot) }
                }
            )

            LifeSection.HOMEWORK -> HomeworkSection(
                selectedUri = uiState.selectedHomeworkUri,
                question = uiState.homeworkQuestion,
                explanation = uiState.homeworkExplanation,
                onQuestionChanged = viewModel::onHomeworkQuestionChanged,
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRequestExplain = { showHomeworkConsentDialog = true }
            )

            LifeSection.MEETINGS -> MeetingsSection(
                title = uiState.pendingMeetingTitle,
                isRecording = recording.isRecording,
                meetings = meetings,
                onTitleChanged = viewModel::onMeetingTitleChanged,
                onRequestStartRecording = {
                    if (!PermissionHelper.hasRecordAudioPermission(context)) {
                        showMicRationale = true
                    } else {
                        showMeetingConsentDialog = true
                    }
                },
                onRequestSummarize = { pendingSummarizeMeeting = it },
                onRequestDelete = { meeting ->
                    pendingDeleteConfirm = "Delete recording \"${meeting.title}\"?" to { viewModel.deleteMeeting(meeting) }
                }
            )
        }
    }

    // Confirmation & Privacy Consent Dialogs
    pendingDeleteConfirm?.let { (message, action) ->
        ConfirmDialog(
            title = "Confirm delete",
            message = message,
            confirmText = "Delete",
            onConfirm = {
                action()
                pendingDeleteConfirm = null
            },
            onDismiss = { pendingDeleteConfirm = null }
        )
    }

    pendingFlashcardNote?.let { note ->
        ConfirmDialog(
            title = "Send note to free Gemini AI?",
            message = "To generate flashcards, the text of \"${note.title}\" will be sent to the Gemini free tier. Avoid sending passwords, OTPs, or private secrets.",
            confirmText = "Generate",
            onConfirm = {
                viewModel.generateFlashcardsFromNote(note)
                pendingFlashcardNote = null
            },
            onDismiss = { pendingFlashcardNote = null }
        )
    }

    if (showHomeworkConsentDialog) {
        ConfirmDialog(
            title = "Send photo to free Gemini AI?",
            message = "Your selected photo will be resized and sent to Gemini Developer API (free tier) to explain the homework. Do not send personal IDs, faces, or private documents.",
            confirmText = "Send & Explain",
            onConfirm = {
                showHomeworkConsentDialog = false
                viewModel.explainHomeworkAfterConsent()
            },
            onDismiss = { showHomeworkConsentDialog = false }
        )
    }

    if (showMeetingConsentDialog) {
        ConfirmDialog(
            title = "Participant consent required",
            message = "Confirm that EVERYONE in this meeting agreed to be recorded. Recording without consent may be illegal. Audio stays private on your phone unless you choose to summarize it.",
            confirmText = "Everyone Agreed · Record",
            onConfirm = {
                showMeetingConsentDialog = false
                viewModel.startConsentedMeetingRecording()
            },
            onDismiss = { showMeetingConsentDialog = false }
        )
    }

    pendingSummarizeMeeting?.let { meeting ->
        ConfirmDialog(
            title = "Send audio to free Gemini AI?",
            message = "The audio recording \"${meeting.title}\" (${meeting.durationSec}s, max 15 MB) will be sent to Gemini free tier to create a summary. Only proceed if everyone agreed and no sensitive secrets were discussed.",
            confirmText = "Summarize",
            onConfirm = {
                viewModel.summarizeMeetingAfterConsent(meeting)
                pendingSummarizeMeeting = null
            },
            onDismiss = { pendingSummarizeMeeting = null }
        )
    }

    if (showNotifRationale) {
        PermissionRationaleDialog(
            title = "Allow reminder notifications?",
            explanation = "Jarvis uses notification permission only to alert you for water, habit, and sleep reminders you create.",
            onConfirm = {
                showNotifRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = { showNotifRationale = false }
        )
    }

    if (showLocationRationale) {
        PermissionRationaleDialog(
            title = "Allow Location for parking pin?",
            explanation = "Jarvis reads your GPS only when you tap 'Save with GPS' so it can pin where you parked. Location is stored locally on your phone.",
            onConfirm = {
                showLocationRationale = false
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onDismiss = { showLocationRationale = false }
        )
    }

    if (showMicRationale) {
        PermissionRationaleDialog(
            title = "Allow Microphone to record?",
            explanation = "Jarvis needs microphone access only when you explicitly start a consented meeting recording or tap the voice button.",
            onConfirm = {
                showMicRationale = false
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showMicRationale = false }
        )
    }
}

@Composable
private fun NotesSection(
    notes: List<NoteEntity>,
    flashcardOutput: String?,
    onDismissFlashcards: () -> Unit,
    onAdd: (String, String) -> Unit,
    onRequestFlashcards: (NoteEntity) -> Unit,
    onRequestDelete: (NoteEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("New Note", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Write your note...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Button(
                        onClick = {
                            onAdd(title, content)
                            title = ""
                            content = ""
                        },
                        enabled = content.isNotBlank()
                    ) { Text("Save Note") }
                }
            }
        }
        flashcardOutput?.let { cards ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("AI Flashcards", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = onDismissFlashcards) { Text("Close") }
                        }
                        Text(cards, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        items(notes, key = { it.id }) { note ->
            Card {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(note.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onRequestDelete(note) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete note")
                        }
                    }
                    Text(note.content, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = { onRequestFlashcards(note) }) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Make Flashcards")
                    }
                }
            }
        }
    }
}

@Composable
private fun ListsSection(
    activeType: String,
    onSelectType: (String) -> Unit,
    items: List<ListItemEntity>,
    onAdd: (String) -> Unit,
    onToggle: (ListItemEntity) -> Unit,
    onDelete: (ListItemEntity) -> Unit,
    onClearDone: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeType == ListItemEntity.TYPE_TODO,
                    onClick = { onSelectType(ListItemEntity.TYPE_TODO) },
                    label = { Text("To-Do") }
                )
                FilterChip(
                    selected = activeType == ListItemEntity.TYPE_SHOPPING,
                    onClick = { onSelectType(ListItemEntity.TYPE_SHOPPING) },
                    label = { Text("Shopping") }
                )
                FilterChip(
                    selected = activeType == ListItemEntity.TYPE_PACKING,
                    onClick = { onSelectType(ListItemEntity.TYPE_PACKING) },
                    label = { Text("Packing") }
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Add item...") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(onClick = { onAdd(input); input = "" }, enabled = input.isNotBlank()) {
                    Text("Add")
                }
            }
        }
        if (items.any { it.isDone }) {
            item {
                TextButton(onClick = onClearDone) { Text("Clear completed items") }
            }
        }
        items(items, key = { it.id }) { item ->
            Card {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = item.isDone, onCheckedChange = { onToggle(item) })
                    Text(
                        item.text,
                        modifier = Modifier.weight(1f),
                        textDecoration = if (item.isDone) TextDecoration.LineThrough else null
                    )
                    IconButton(onClick = { onDelete(item) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete item")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpensesSection(
    expenses: List<com.jarvis.assistant.data.local.entity.ExpenseEntity>,
    onAdd: (String, String, String) -> Unit,
    onRequestDelete: (com.jarvis.assistant.data.local.entity.ExpenseEntity) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("food") }
    var note by remember { mutableStateOf("") }
    val total = expenses.sumOf { it.amount }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Total Logged", style = MaterialTheme.typography.labelLarge)
                    Text("₹${String.format(Locale.US, "%.2f", total)}", style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Log Expense (or say 'spent 150 on coffee')", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amount, onValueChange = { amount = it },
                            label = { Text("Amount ₹") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                        OutlinedTextField(
                            value = category, onValueChange = { category = it },
                            label = { Text("Category") }, modifier = Modifier.weight(1f), singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = note, onValueChange = { note = it },
                        label = { Text("Note") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    Button(
                        onClick = { onAdd(amount, category, note); amount = ""; note = "" },
                        enabled = amount.toDoubleOrNull() != null
                    ) { Text("Log") }
                }
            }
        }
        items(expenses, key = { it.id }) { exp ->
            val dateStr = SimpleDateFormat("dd MMM", Locale.US).format(Date(exp.createdAt))
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("₹${String.format(Locale.US, "%.2f", exp.amount)} · ${exp.category}", style = MaterialTheme.typography.titleSmall)
                        Text("${exp.note.ifBlank { "No note" }} · $dateStr", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onRequestDelete(exp) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete expense")
                    }
                }
            }
        }
    }
}

@Composable
private fun RemindersSection(
    schedules: List<LifeScheduleEntity>,
    hasNotifPermission: Boolean,
    onRequestNotifPermission: () -> Unit,
    onAdd: (String, String, String) -> Unit,
    onToggle: (LifeScheduleEntity) -> Unit,
    onRequestDelete: (LifeScheduleEntity) -> Unit
) {
    var kind by remember { mutableStateOf(LifeScheduleEntity.KIND_WATER) }
    var title by remember { mutableStateOf("") }
    var scheduleText by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable notifications for repeating alerts.", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onRequestNotifPermission) { Text("Allow") }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("water", "habit", "sleep", "birthday")) { k ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.replaceFirstChar { it.uppercase() }) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. Drink water)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = scheduleText, onValueChange = { scheduleText = it }, label = { Text("When (e.g. Every 2h / 22:30 / 15 Aug)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = { onAdd(kind, title, scheduleText); title = ""; scheduleText = "" }, enabled = title.isNotBlank()) { Text("Save Reminder") }
                }
            }
        }
        items(schedules, key = { it.id }) { item ->
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text("${item.kind.uppercase()} · ${item.scheduleText}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = item.isEnabled, onCheckedChange = { onToggle(item) })
                    IconButton(onClick = { onRequestDelete(item) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete reminder")
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownsSection(
    countdowns: List<com.jarvis.assistant.data.local.entity.CountdownEntity>,
    onAdd: (String, String, String) -> Unit,
    onRequestDelete: (com.jarvis.assistant.data.local.entity.CountdownEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("exam") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = kind == "exam", onClick = { kind = "exam" }, label = { Text("Exam") })
                        FilterChip(selected = kind == "event", onClick = { kind = "event" }, label = { Text("Event") })
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = { onAdd(title, dateIso, kind); title = ""; dateIso = "" }, enabled = title.isNotBlank() && dateIso.isNotBlank()) { Text("Add Countdown") }
                }
            }
        }
        items(countdowns, key = { it.id }) { cd ->
            val days = TimeUnit.MILLISECONDS.toDays(cd.targetDateEpochMs - System.currentTimeMillis())
            Card {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(cd.title, style = MaterialTheme.typography.titleMedium)
                        Text("${cd.kind.uppercase()} · ${CountdownSkill.formatDays(days)}", color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onRequestDelete(cd) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete countdown")
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableSection(
    entries: List<com.jarvis.assistant.data.local.entity.TimetableEntity>,
    onAdd: (String, String, String, String) -> Unit,
    onRequestDelete: (com.jarvis.assistant.data.local.entity.TimetableEntity) -> Unit
) {
    var day by remember { mutableStateOf("Mon") }
    var slot by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Day (Mon)") }, modifier = Modifier.weight(0.4f), singleLine = true)
                        OutlinedTextField(value = slot, onValueChange = { slot = it }, label = { Text("Time (09:00-10:00)") }, modifier = Modifier.weight(0.6f), singleLine = true)
                    }
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject / Meeting") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Room / Link (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = { onAdd(day, slot, subject, location); slot = ""; subject = ""; location = "" }, enabled = slot.isNotBlank() && subject.isNotBlank()) { Text("Add Slot") }
                }
            }
        }
        items(entries, key = { it.id }) { e ->
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${e.dayOfWeek} · ${e.timeSlot}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(e.subject, style = MaterialTheme.typography.titleSmall)
                        if (e.location.isNotBlank()) Text(e.location, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onRequestDelete(e) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete slot")
                    }
                }
            }
        }
    }
}

@Composable
private fun ParkingSection(
    spots: List<com.jarvis.assistant.data.local.entity.ParkingSpotEntity>,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onSave: (String, Boolean) -> Unit,
    onNavigate: (Double, Double) -> Unit,
    onRequestDelete: (com.jarvis.assistant.data.local.entity.ParkingSpotEntity) -> Unit
) {
    var note by remember { mutableStateOf("") }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Parking note (e.g. B2 Pillar 14)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSave(note, false); note = "" }) { Text("Save Note") }
                        OutlinedButton(onClick = {
                            if (hasLocationPermission) {
                                onSave(note, true)
                                note = ""
                            } else {
                                onRequestLocationPermission()
                            }
                        }) { Text(if (hasLocationPermission) "Save with GPS" else "Enable GPS") }
                    }
                }
            }
        }
        items(spots, key = { it.id }) { spot ->
            val time = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(spot.savedAt))
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(spot.note, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (spot.latitude != null) "$time · GPS pinned" else "$time · Text note only",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (spot.latitude != null && spot.longitude != null) {
                        IconButton(onClick = { onNavigate(spot.latitude, spot.longitude) }) {
                            Icon(Icons.Rounded.Directions, contentDescription = "Navigate to parking")
                        }
                    }
                    IconButton(onClick = { onRequestDelete(spot) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete parking")
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeworkSection(
    selectedUri: Uri?,
    question: String,
    explanation: String?,
    onQuestionChanged: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onRequestExplain: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Homework Explainer (Photo Picker)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Uses Android's built-in Photo Picker (no storage permission needed). Jarvis always asks before sending a photo to free Gemini AI.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(onClick = onPickPhoto) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (selectedUri == null) "Pick Homework Photo" else "Change Photo")
                    }
                    if (selectedUri != null) {
                        Text("Photo selected and ready.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedTextField(
                        value = question,
                        onValueChange = onQuestionChanged,
                        label = { Text("Optional question (e.g. Solve #3)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = onRequestExplain,
                        enabled = selectedUri != null
                    ) { Text("Explain Step by Step") }
                }
            }
        }
        explanation?.let { text ->
            item {
                Card {
                    Column(Modifier.padding(14.dp)) {
                        Text("Explanation", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun MeetingsSection(
    title: String,
    isRecording: Boolean,
    meetings: List<MeetingEntity>,
    onTitleChanged: (String) -> Unit,
    onRequestStartRecording: () -> Unit,
    onRequestSummarize: (MeetingEntity) -> Unit,
    onRequestDelete: (MeetingEntity) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Meeting Recorder (Consent Required)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Audio is stored privately on your phone (.m4a). You must confirm everyone agreed before recording, and again before uploading audio to Gemini (max 15 MB).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = onTitleChanged,
                        label = { Text("Meeting title") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isRecording
                    )
                    Button(
                        onClick = onRequestStartRecording,
                        enabled = !isRecording
                    ) {
                        Icon(Icons.Rounded.FiberManualRecord, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Start Consented Recording")
                    }
                }
            }
        }
        items(meetings, key = { it.id }) { m ->
            val date = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(m.createdAt))
            Card {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium)
                            Text("$date · ${m.durationSec}s · Consent ✓", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onRequestDelete(m) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete meeting")
                        }
                    }
                    if (m.summary.isNotBlank()) {
                        Text(m.summary, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        OutlinedButton(onClick = { onRequestSummarize(m) }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Summarize with Gemini")
                        }
                    }
                }
            }
        }
    }
}
