package com.jarvis.assistant.ui.screens.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.core.config.AiConfig
import com.jarvis.assistant.core.language.AppLanguage
import com.jarvis.assistant.core.permissions.PermissionHelper
import com.jarvis.assistant.core.speech.TtsManager
import com.jarvis.assistant.data.local.entity.MessageEntity
import com.jarvis.assistant.ui.components.JarvisOrb
import com.jarvis.assistant.ui.components.MicStatusBanner
import com.jarvis.assistant.ui.components.MissingVoiceDialog
import com.jarvis.assistant.ui.components.PermissionRationaleDialog
import com.jarvis.assistant.ui.theme.JarvisAmber
import com.jarvis.assistant.ui.theme.JarvisRose
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenLifeHub: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    onOpenWellness: () -> Unit = {},
    onOpenSafety: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()

    val orbState = viewModel.currentOrbState(ttsState, speechState, uiState)

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    // Re-check installed voices whenever the user comes back from Android TTS Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshVoices()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-scroll to newest message
    LaunchedEffect(messages.size, speechState.partialTranscript) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    if (uiState.showMissingVoiceDialog) {
        MissingVoiceDialog(
            language = ttsState.currentLanguage,
            onOpenSettings = { TtsManager.openTtsInstallSettings(context) },
            onRecheck = { viewModel.refreshVoices() },
            onDismiss = { viewModel.dismissMissingVoiceDialog() }
        )
    }

    if (uiState.showMicRationaleDialog) {
        PermissionRationaleDialog(
            title = "Allow microphone access?",
            explanation = "Jarvis needs your microphone only while you tap the mic button to turn your speech into text. " +
                "You will always see a clear \"Microphone is ON\" bar whenever listening is active. " +
                "Jarvis never records in the background.",
            confirmText = "Continue",
            dismissText = "Cancel",
            onConfirm = {
                viewModel.dismissMicRationale()
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { viewModel.dismissMicRationale() }
        )
    }

    if (uiState.showContactsRationaleDialog) {
        PermissionRationaleDialog(
            title = "Allow contacts access?",
            explanation = "Jarvis searches your contacts ONLY on your phone to look up a phone number or email when you ask to call or message someone. " +
                "Your contact list is NEVER sent to Gemini.",
            confirmText = "Allow",
            dismissText = "Not now",
            onConfirm = {
                viewModel.dismissContactsRationale()
                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            },
            onDismiss = { viewModel.dismissContactsRationale() }
        )
    }

    uiState.pendingConfirmation?.let { pending ->
        com.jarvis.assistant.ui.components.ConfirmDialog(
            title = pending.title,
            message = pending.message,
            confirmText = pending.confirmLabel,
            dismissText = "Cancel",
            isDestructive = false,
            onConfirm = { viewModel.confirmPendingAction() },
            onDismiss = { viewModel.dismissPendingAction() }
        )
    }

    var voiceMenuExpanded by remember { mutableStateOf(false) }
    var voiceControlsExpanded by remember { mutableStateOf(false) }

    val handleMicTap = {
        val hasPermission = PermissionHelper.hasRecordAudioPermission(context)
        viewModel.onMicTapped(hasPermission)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Header bar with New Chat button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AiConfig.ASSISTANT_NAME,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "All 7 Phases Ready · EN / हिं / मर",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onOpenSafety) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Open Safety & Advanced Hub",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onOpenWellness) {
                Icon(
                    imageVector = Icons.Rounded.SelfImprovement,
                    contentDescription = "Open Alerts, Health & Fun",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onOpenStudio) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Open Camera & Docs Studio",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onOpenLifeHub) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = "Open Life Hub",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { viewModel.startNewChat() }) {
                Icon(
                    imageVector = Icons.Rounded.AddComment,
                    contentDescription = "New chat",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Scrollable top controls + persisted chat history
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!uiState.privacyNoticeAccepted) {
                item(key = "privacy_notice") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Free AI Privacy Notice",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "The free Gemini tier may use sent messages to improve models. Never share passwords, OTPs, or bank messages.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { viewModel.acceptPrivacyNotice() },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Got it")
                            }
                        }
                    }
                }
            }

            item(key = "mic_banner") {
                MicStatusBanner(
                    isMicOn = speechState.isListening,
                    language = ttsState.currentLanguage,
                    onStopClick = { viewModel.stopListening() }
                )
            }

            item(key = "orb") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    JarvisOrb(
                        state = orbState,
                        rmsDb = speechState.rmsDb,
                        onClick = handleMicTap,
                        size = if (messages.isEmpty()) 156.dp else 112.dp
                    )
                }
            }

            item(key = "lang_chips") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    AppLanguage.entries.forEach { language ->
                        val selected = language == ttsState.currentLanguage
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectLanguage(language) },
                            label = { Text(language.shortLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }

            if (ttsState.isInitialized && ttsState.isMissingVoiceData) {
                item(key = "missing_voice") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = JarvisAmber
                                )
                                Text(
                                    text = "${ttsState.currentLanguage.displayName} voice not installed",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.openMissingVoiceDialog() }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("How to Install")
                                }
                                TextButton(onClick = { viewModel.refreshVoices() }) {
                                    Text("Recheck")
                                }
                            }
                        }
                    }
                }
            }

            val speechError = speechState.errorMessage
            if (speechError != null) {
                item(key = "speech_error") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = speechError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearSpeechError() }) {
                                Text("OK")
                            }
                        }
                    }
                }
            }

            val infoError = ttsState.initError ?: uiState.statusMessage
            if (infoError != null) {
                item(key = "info_error") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = infoError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (uiState.showMicSettingsHint) {
                                    TextButton(onClick = { PermissionHelper.openAppSettings(context) }) {
                                        Text("Open App Settings")
                                    }
                                }
                                if (ttsState.initError != null) {
                                    TextButton(onClick = { TtsManager.openTtsInstallSettings(context) }) {
                                        Text("Open TTS Settings")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Voice Settings (persisted via DataStore)
            item(key = "voice_settings") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        TextButton(
                            onClick = { voiceControlsExpanded = !voiceControlsExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Voice Settings (${ttsState.currentLanguage.displayName})",
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Start
                            )
                            Icon(
                                imageVector = if (voiceControlsExpanded) {
                                    Icons.Rounded.ExpandLess
                                } else {
                                    Icons.Rounded.ExpandMore
                                },
                                contentDescription = "Toggle voice settings"
                            )
                        }

                        AnimatedVisibility(visible = voiceControlsExpanded) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val selectedVoiceLabel = ttsState.availableVoices
                                    .firstOrNull { it.name == ttsState.selectedVoiceName }
                                    ?.label
                                    ?: if (ttsState.availableVoices.isEmpty()) "Default system voice" else "Choose voice"

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { voiceMenuExpanded = true },
                                        enabled = ttsState.availableVoices.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = selectedVoiceLabel,
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Start
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDropDown,
                                            contentDescription = "Select voice"
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = voiceMenuExpanded,
                                        onDismissRequest = { voiceMenuExpanded = false }
                                    ) {
                                        ttsState.availableVoices.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option.label) },
                                                onClick = {
                                                    viewModel.selectVoice(option.name)
                                                    voiceMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                val formattedSpeed = String.format(Locale.US, "%.1fx", ttsState.speechRate)
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Speech Speed",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = formattedSpeed,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Slider(
                                        value = ttsState.speechRate,
                                        onValueChange = { viewModel.setSpeechRate(it) },
                                        valueRange = TtsManager.MIN_SPEED..TtsManager.MAX_SPEED
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { viewModel.testVoice() },
                                        modifier = Modifier.weight(1f),
                                        enabled = ttsState.isInitialized
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        Text("Test Voice")
                                    }
                                    if (ttsState.isSpeaking) {
                                        OutlinedButton(onClick = { viewModel.stopSpeaking() }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Stop,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("Stop")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (messages.isEmpty() && speechState.partialTranscript.isEmpty()) {
                item(key = "empty_hint") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Tap the Orb or type below.\nTry \"Switch to Hindi\" (works offline!) or ask Gemini anything.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.submitQuickPrompt("Switch to Hindi") }) {
                                Text("Switch to Hindi")
                            }
                            OutlinedButton(onClick = { viewModel.submitQuickPrompt("Who are you?") }) {
                                Text("Who are you?")
                            }
                        }
                    }
                }
            }

            items(items = messages, key = { it.id }) { message ->
                ChatBubble(message = message)
            }

            if (speechState.partialTranscript.isNotEmpty()) {
                item(key = "partial_transcript") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Hearing: ${speechState.partialTranscript}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Bottom input bar (Text box + Send + Mic button)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.textInput,
                    onValueChange = { viewModel.onTextInputChanged(it) },
                    placeholder = {
                        Text("Message Jarvis (${ttsState.currentLanguage.shortLabel})…")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { viewModel.submitTextInput() }),
                    modifier = Modifier.weight(1f)
                )

                if (uiState.textInput.isNotBlank()) {
                    FilledIconButton(
                        onClick = { viewModel.submitTextInput() },
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message"
                        )
                    }
                }

                FilledIconButton(
                    onClick = handleMicTap,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (speechState.isListening) JarvisRose else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (speechState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (speechState.isListening) "Stop listening" else "Speak to Jarvis"
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: MessageEntity) {
    val isUser = message.role == MessageEntity.ROLE_USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (!isUser) {
                    val sourceLabel = when {
                        message.source == "local" -> "Offline skill"
                        message.source == "gemini" -> "Gemini"
                        message.source == "privacy" -> "Privacy guard"
                        message.source == "error" -> "Notice"
                        message.source.startsWith("skill:") -> "AI skill"
                        else -> null
                    }
                    if (sourceLabel != null) {
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
