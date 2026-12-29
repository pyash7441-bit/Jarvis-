package com.jarvis.assistant.ui.screens.safety

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.core.permissions.PermissionHelper
import com.jarvis.assistant.core.safety.SosEmergencyHelper
import com.jarvis.assistant.core.security.PrivateNotesHelper
import com.jarvis.assistant.ui.components.ConfirmDialog
import com.jarvis.assistant.ui.components.PermissionRationaleDialog
import com.jarvis.assistant.ui.theme.JarvisAmber
import com.jarvis.assistant.ui.theme.JarvisRose

@Composable
fun SafetyHubScreen(
    viewModel: SafetyHubViewModel,
    onRequestBiometric: (title: String, onSuccess: () -> Unit) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val wakeRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val isRinging by viewModel.isFindPhoneRinging.collectAsStateWithLifecycle()

    var showMicRationale by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startWakeWordService()
        else viewModel.setStatus("Microphone permission needed for wake word service.")
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text("Safety & Advanced", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Wake Word, SOS, Vault, Backup & Sync · Phase 7",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SafetySection.entries.forEach { sec ->
                FilterChip(
                    selected = uiState.activeSection == sec,
                    onClick = { viewModel.selectSection(sec) },
                    label = { Text(sec.label) }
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::clearStatus) { Text("OK") }
                }
            }
        }

        when (uiState.activeSection) {
            SafetySection.WAKE -> WakeSection(
                wakeRunning = wakeRunning,
                conversationMode = settings.conversationModeEnabled,
                voiceIdConvenience = settings.voiceIdConvenienceOnly,
                onToggleWakeService = {
                    if (wakeRunning) {
                        viewModel.stopWakeWordService()
                    } else if (!PermissionHelper.hasRecordAudioPermission(context)) {
                        showMicRationale = true
                    } else {
                        viewModel.startWakeWordService()
                    }
                },
                onToggleConversationMode = viewModel::setConversationMode,
                onToggleVoiceId = viewModel::setVoiceIdConvenienceOnly
            )

            SafetySection.SAFETY -> SosAndFindSection(
                isRinging = isRinging,
                sosCountdown = uiState.sosCountdownSeconds,
                emergencyContactsJson = settings.emergencyContactsJson,
                onStartRing = viewModel::startFindPhoneRing,
                onStopRing = viewModel::stopFindPhoneRing,
                onStartSos = viewModel::startSosCountdown,
                onCancelSos = viewModel::cancelSosCountdown,
                onDial = viewModel::dialEmergencyContact,
                onAddContact = viewModel::addEmergencyContact,
                onRequestRemoveContact = { name, id ->
                    pendingDelete = "Remove emergency contact \"$name\"?" to { viewModel.removeEmergencyContact(id) }
                }
            )

            SafetySection.VAULT -> VaultSection(
                appLockEnabled = settings.appLockEnabled,
                vaultUnlocked = uiState.vaultUnlocked,
                privateNotesJson = settings.privateNotesJson,
                onToggleAppLock = { enable ->
                    if (enable) {
                        onRequestBiometric("Enable Jarvis App Lock") { viewModel.setAppLockEnabled(true) }
                    } else {
                        onRequestBiometric("Disable Jarvis App Lock") { viewModel.setAppLockEnabled(false) }
                    }
                },
                onUnlockVault = {
                    onRequestBiometric("Unlock Private Notes") { viewModel.setVaultUnlocked(true) }
                },
                onLockVault = { viewModel.setVaultUnlocked(false) },
                onAddPrivateNote = viewModel::addPrivateNote,
                onRequestDeleteNote = { title, id ->
                    pendingDelete = "Delete private note \"$title\"?" to { viewModel.deletePrivateNote(id) }
                }
            )

            SafetySection.ADVANCED -> AdvancedSection(
                smartHomeUrl = settings.smartHomeUrl,
                laptopSyncUrl = settings.laptopSyncUrl,
                onExportBackup = { exportLauncher.launch("jarvis_backup_${System.currentTimeMillis()}.json") },
                onSaveSmartHome = viewModel::saveSmartHomeUrl,
                onTestSmartHome = viewModel::testSmartHomeWebhook,
                onSaveLaptopSync = viewModel::saveLaptopSyncUrl,
                onTestLaptopSync = viewModel::sendLaptopSyncPing
            )
        }
    }

    if (showMicRationale) {
        PermissionRationaleDialog(
            title = "Allow Microphone for Wake Listener?",
            explanation = "Jarvis shows a persistent 'MIC ACTIVE' notification whenever the wake-word foreground service runs.",
            onConfirm = {
                showMicRationale = false
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showMicRationale = false }
        )
    }

    pendingDelete?.let { (message, action) ->
        ConfirmDialog(
            title = "Confirm delete",
            message = message,
            confirmText = "Delete",
            onConfirm = {
                action()
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun WakeSection(
    wakeRunning: Boolean,
    conversationMode: Boolean,
    voiceIdConvenience: Boolean,
    onToggleWakeService: () -> Unit,
    onToggleConversationMode: (Boolean) -> Unit,
    onToggleVoiceId: (Boolean) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("\"Hey Jarvis\" Wake Word (Free · No Porcupine)", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "Always-on hotword detection uses openWakeWord (Apache-2.0, free). This foreground service shell always displays a persistent MIC ACTIVE notification. Drop `melspectrogram.onnx`, `embedding_model.onnx`, and `hey_jarvis_v0.1.onnx` into assets/ when ready to attach ONNX Runtime.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = onToggleWakeService) {
                        Text(if (wakeRunning) "Stop Wake Service" else "Start Wake Service")
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Conversation Mode", style = MaterialTheme.typography.titleSmall)
                            Text("Auto-listen again after Jarvis speaks (no repeating wake word).", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = conversationMode, onCheckedChange = onToggleConversationMode)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("Voice Recognition (Convenience ONLY)", style = MaterialTheme.typography.titleSmall)
                            Text("Never used for security, app lock, or private notes.", style = MaterialTheme.typography.bodySmall, color = JarvisAmber)
                        }
                        Switch(checked = voiceIdConvenience, onCheckedChange = onToggleVoiceId)
                    }
                }
            }
        }
    }
}

@Composable
private fun SosAndFindSection(
    isRinging: Boolean,
    sosCountdown: Int?,
    emergencyContactsJson: String,
    onStartRing: () -> Unit,
    onStopRing: () -> Unit,
    onStartSos: () -> Unit,
    onCancelSos: () -> Unit,
    onDial: (String) -> Unit,
    onAddContact: (String, String) -> Unit,
    onRequestRemoveContact: (String, String) -> Unit
) {
    val contacts = remember(emergencyContactsJson) { SosEmergencyHelper.parseContacts(emergencyContactsJson) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Find Phone loud ring
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text("\"Hey Jarvis, where are you?\" Loud Ring", style = MaterialTheme.typography.titleSmall)
                    }
                    Button(
                        onClick = if (isRinging) onStopRing else onStartRing,
                        colors = if (isRinging) ButtonDefaults.buttonColors(containerColor = JarvisRose) else ButtonDefaults.buttonColors()
                    ) {
                        Text(if (isRinging) "Stop Ringing" else "Ring Loudly Now")
                    }
                }
            }
        }

        // SOS with 5-second cancelable countdown
        item {
            Card(colors = CardDefaults.cardColors(containerColor = JarvisRose.copy(alpha = 0.14f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = JarvisRose)
                        Spacer(Modifier.width(6.dp))
                        Text("SOS Emergency (5-Second Countdown)", style = MaterialTheme.typography.titleSmall, color = JarvisRose)
                    }
                    Text(
                        "Uses a cancelable 5-second countdown, then opens a Play-safe pre-filled SMS with your GPS Google Maps link to your chosen contacts.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (sosCountdown != null) {
                        Text("Sending SOS in $sosCountdown…", style = MaterialTheme.typography.headlineMedium, color = JarvisRose)
                        Button(onClick = onCancelSos, colors = ButtonDefaults.buttonColors(containerColor = JarvisRose)) {
                            Text("CANCEL SOS")
                        }
                    } else {
                        Button(onClick = onStartSos, colors = ButtonDefaults.buttonColors(containerColor = JarvisRose)) {
                            Text("TRIGGER SOS (5s Countdown)")
                        }
                    }
                }
            }
        }

        // Emergency Contacts
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Emergency Contacts (stored locally)", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = { onAddContact(name, phone); name = ""; phone = "" },
                        enabled = name.isNotBlank() && phone.isNotBlank()
                    ) { Text("Add Contact") }
                }
            }
        }

        items(contacts, key = { it.id }) { c ->
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleSmall)
                        Text(c.phone, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDial(c.phone) }) {
                        Icon(Icons.Rounded.Call, contentDescription = "Dial emergency contact", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onRequestRemoveContact(c.name, c.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove contact")
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultSection(
    appLockEnabled: Boolean,
    vaultUnlocked: Boolean,
    privateNotesJson: String,
    onToggleAppLock: (Boolean) -> Unit,
    onUnlockVault: () -> Unit,
    onLockVault: () -> Unit,
    onAddPrivateNote: (String, String) -> Unit,
    onRequestDeleteNote: (String, String) -> Unit
) {
    val notes = remember(privateNotesJson) { PrivateNotesHelper.parse(privateNotesJson) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Fingerprint / PIN App Lock", style = MaterialTheme.typography.titleSmall)
                        Text("Uses AndroidX Biometric Compose 1.4.0.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = appLockEnabled, onCheckedChange = onToggleAppLock)
                }
            }
        }

        if (!vaultUnlocked) {
            item {
                Card {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Private Notes Locked", style = MaterialTheme.typography.titleMedium)
                        Text("Never sent to Gemini AI and excluded from JSON backups.", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = onUnlockVault) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Unlock Vault")
                        }
                    }
                }
            }
        } else {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Add Private Note", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = onLockVault) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Lock")
                            }
                        }
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Private text...") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        Button(onClick = { onAddPrivateNote(title, content); title = ""; content = "" }, enabled = content.isNotBlank()) {
                            Text("Save Private Note")
                        }
                    }
                }
            }
            items(notes, key = { it.id }) { n ->
                Card {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall)
                            Text(n.content, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onRequestDeleteNote(n.title, n.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete private note")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedSection(
    smartHomeUrl: String,
    laptopSyncUrl: String,
    onExportBackup: () -> Unit,
    onSaveSmartHome: (String) -> Unit,
    onTestSmartHome: (String) -> Unit,
    onSaveLaptopSync: (String) -> Unit,
    onTestLaptopSync: (String) -> Unit
) {
    var homeInput by remember(smartHomeUrl) { mutableStateOf(smartHomeUrl) }
    var syncInput by remember(laptopSyncUrl) { mutableStateOf(laptopSyncUrl) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backup & Export (Notes, Chats, Expenses)", style = MaterialTheme.typography.titleSmall)
                    Text("Saves a clean `.json` backup via Android's file picker (no storage permission needed). Locked Private Notes are excluded.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = onExportBackup) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON Backup")
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Smart Home Control (Home Assistant / Webhook)", style = MaterialTheme.typography.titleSmall)
                    Text("Enter a local webhook URL (free, zero cloud fees). Ask Jarvis 'Turn on living room light' to trigger it.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = homeInput, onValueChange = { homeInput = it }, label = { Text("http://192.168.1.50:8123/api/webhook/jarvis") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSaveSmartHome(homeInput) }) { Text("Save") }
                        OutlinedButton(onClick = { onTestSmartHome(homeInput) }, enabled = homeInput.isNotBlank()) { Text("Test") }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Laptop & Smartwatch Sync", style = MaterialTheme.typography.titleSmall)
                    Text("Laptop: point to a local Python/Node endpoint on your Wi-Fi. Smartwatch: Wear OS requires a separate `:wear` Gradle module using the Wearable Data Layer API.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = syncInput, onValueChange = { syncInput = it }, label = { Text("http://192.168.1.100:8080/jarvis-sync") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSaveLaptopSync(syncInput) }) { Text("Save") }
                        OutlinedButton(onClick = { onTestLaptopSync(syncInput) }, enabled = syncInput.isNotBlank()) { Text("Ping") }
                    }
                }
            }
        }
        item {
            Card {
                Column(Modifier.padding(14.dp)) {
                    Text("Home Screen Widget Ready!", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text("Long-press your Android home screen → Widgets → Jarvis to add the quick-launch Ask widget.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
