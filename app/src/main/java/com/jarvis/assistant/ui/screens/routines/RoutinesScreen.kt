package com.jarvis.assistant.ui.screens.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.ui.components.ConfirmDialog

private enum class EditorKind { REMINDER, COMMAND, ROUTINE }

@Composable
fun RoutinesScreen(
    viewModel: RoutinesViewModel,
    modifier: Modifier = Modifier
) {
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val commands by viewModel.customCommands.collectAsStateWithLifecycle()
    val routines by viewModel.routines.collectAsStateWithLifecycle()
    val lastRunMessage by viewModel.lastRunMessage.collectAsStateWithLifecycle()

    var editorKind by remember { mutableStateOf<EditorKind?>(null) }
    var deletePrompt by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }

    editorKind?.let { kind ->
        QuickAddDialog(
            kind = kind,
            onSave = { title, actionsOrDue, description ->
                when (kind) {
                    EditorKind.REMINDER -> viewModel.addReminder(title, actionsOrDue)
                    EditorKind.COMMAND -> viewModel.saveCustomCommand(title, actionsOrDue, description)
                    EditorKind.ROUTINE -> viewModel.saveRoutine(title, actionsOrDue, description)
                }
                editorKind = null
            },
            onDismiss = { editorKind = null }
        )
    }

    deletePrompt?.let { (title, message, onDelete) ->
        ConfirmDialog(
            title = title,
            message = message,
            onConfirm = {
                onDelete()
                deletePrompt = null
            },
            onDismiss = { deletePrompt = null }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "Routines & Reminders",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Say a phrase like \"study mode\" or \"good night\" — works offline!",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (lastRunMessage != null) {
            item(key = "last_run") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = lastRunMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearMessage() }) {
                            Text("OK")
                        }
                    }
                }
            }
        }

        // Routines Section
        item(key = "routines_header") {
            SectionHeader(
                title = "Routines",
                onAdd = { editorKind = EditorKind.ROUTINE }
            )
        }
        items(items = routines, key = { "routine_${it.id}" }) { routine ->
            ActionCard(
                title = routine.name,
                subtitle = routine.description.ifBlank { routine.actions },
                onRun = { viewModel.runActions(routine.name, routine.actions) },
                onDelete = {
                    deletePrompt = Triple(
                        "Delete routine?",
                        "Delete \"${routine.name}\"?",
                        { viewModel.deleteRoutine(routine.id) }
                    )
                }
            )
        }

        // Custom Commands Section
        item(key = "commands_header") {
            SectionHeader(
                title = "Custom Commands",
                onAdd = { editorKind = EditorKind.COMMAND }
            )
        }
        items(items = commands, key = { "cmd_${it.id}" }) { cmd ->
            ActionCard(
                title = cmd.triggerPhrase,
                subtitle = cmd.description.ifBlank { cmd.actions },
                onRun = { viewModel.runActions(cmd.triggerPhrase, cmd.actions) },
                onDelete = {
                    deletePrompt = Triple(
                        "Delete command?",
                        "Delete \"${cmd.triggerPhrase}\"?",
                        { viewModel.deleteCustomCommand(cmd.id) }
                    )
                }
            )
        }

        // Reminders Section
        item(key = "reminders_header") {
            SectionHeader(
                title = "Reminders",
                onAdd = { editorKind = EditorKind.REMINDER }
            )
        }
        if (reminders.isEmpty()) {
            item(key = "reminders_empty") {
                Text(
                    text = "No reminders yet. Say \"Remind me to buy milk\" or tap Add above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            items(items = reminders, key = { "rem_${it.id}" }) { reminder ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = reminder.isDone,
                            onCheckedChange = { viewModel.toggleReminder(reminder.id, it) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = reminder.title,
                                style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (reminder.isDone) TextDecoration.LineThrough else null,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (reminder.dueText.isNotBlank()) {
                                Text(
                                    text = reminder.dueText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = {
                            deletePrompt = Triple(
                                "Delete reminder?",
                                "Delete \"${reminder.title}\"?",
                                { viewModel.deleteReminder(reminder.id) }
                            )
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete reminder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item(key = "action_syntax_help") {
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Text(
                    text = "Action format (separate with ;):\n" +
                        "torch:on | torch:off | volume:set:media:20 | volume:mute | " +
                        "alarm:07:30 | timer:25m | open:YouTube | settings:wifi | say:Done!",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, onAdd: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(onClick = onAdd, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Add")
        }
    }
}

@Composable
private fun ActionCard(
    title: String,
    subtitle: String,
    onRun: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRun) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Run now",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickAddDialog(
    kind: EditorKind,
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    val dialogTitle = when (kind) {
        EditorKind.REMINDER -> "Add Reminder"
        EditorKind.COMMAND -> "Add Custom Command"
        EditorKind.ROUTINE -> "Add Routine"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            when (kind) {
                                EditorKind.REMINDER -> "Reminder title"
                                EditorKind.COMMAND -> "Trigger phrase (e.g. coding mode)"
                                EditorKind.ROUTINE -> "Routine name (e.g. morning)"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = second,
                    onValueChange = { second = it },
                    label = {
                        Text(
                            when (kind) {
                                EditorKind.REMINDER -> "When (optional, e.g. 6 PM)"
                                else -> "Actions (e.g. torch:off;volume:set:media:20)"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (kind != EditorKind.REMINDER) {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Short description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, second, description) },
                enabled = title.isNotBlank() && (kind == EditorKind.REMINDER || second.isNotBlank())
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
