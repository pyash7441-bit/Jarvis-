package com.jarvis.assistant.ui.screens.wellness

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.core.calls.CallerAnnouncerReceiver
import com.jarvis.assistant.core.location.LocationReminderHelper
import com.jarvis.assistant.core.location.ParkingLocationHelper
import com.jarvis.assistant.core.notifications.CapturedNotification
import com.jarvis.assistant.core.notifications.JarvisNotificationListener
import com.jarvis.assistant.core.personality.PersonalityMode
import com.jarvis.assistant.core.system.StorageHelper
import com.jarvis.assistant.core.usage.ScreenTimeHelper
import com.jarvis.assistant.ui.components.ConfirmDialog
import com.jarvis.assistant.ui.components.PermissionRationaleDialog
import java.util.Locale

@Composable
fun WellnessFunScreen(
    viewModel: WellnessFunViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val battery by viewModel.battery.collectAsStateWithLifecycle()
    val steps by viewModel.steps.collectAsStateWithLifecycle()

    var pendingDraftNotif by remember { mutableStateOf<CapturedNotification?>(null) }
    var showPhoneRationale by remember { mutableStateOf(false) }
    var showActivityRationale by remember { mutableStateOf(false) }
    var showLocationRationale by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }

    // Refresh permissions/settings when returning from Android Settings screens
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
                viewModel.refreshDeviceData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val phonePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val ok = results[Manifest.permission.READ_PHONE_STATE] == true &&
            results[Manifest.permission.READ_CALL_LOG] == true
        viewModel.setAnnounceCaller(ok)
        viewModel.setStatus(
            if (ok) "Caller name announcer enabled!"
            else "Phone permissions denied. Caller announcer remains off."
        )
    }

    val activityPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshDeviceData()
            viewModel.setStatus("Step tracking enabled!")
        } else {
            viewModel.setStatus("Physical activity permission denied.")
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val ok = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.setStatus(if (ok) "Location allowed! You can now add GPS reminders." else "Location denied.")
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text("Alerts, Health & Fun", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Notifications, Wellness, Device & Personality · Phase 6",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = viewModel::refreshDeviceData) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WellnessSection.entries.forEach { sec ->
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

        // reference refreshKey so Compose recomputes manual access flags on resume
        val hasNotifAccess = remember(refreshKey) { JarvisNotificationListener.isAccessGranted(context) }
        val hasUsageAccess = remember(refreshKey) { ScreenTimeHelper.hasUsageAccess(context) }
        val hasLocationPerm = remember(refreshKey) { ParkingLocationHelper.hasLocationPermission(context) }

        when (uiState.activeSection) {
            WellnessSection.ALERTS -> AlertsSection(
                hasNotifAccess = hasNotifAccess,
                readNotifsEnabled = settings.readNotificationsEnabled,
                announceCallerEnabled = settings.announceCallerEnabled,
                notifications = notifications,
                draftReplyText = uiState.draftReplyText,
                onOpenNotifSettings = { JarvisNotificationListener.openNotificationAccessSettings(context) },
                onToggleReadNotifs = viewModel::setReadNotifications,
                onToggleAnnounceCaller = { enable ->
                    if (enable && !CallerAnnouncerReceiver.hasPhonePermissions(context)) {
                        showPhoneRationale = true
                    } else {
                        viewModel.setAnnounceCaller(enable)
                    }
                },
                onReadAloud = viewModel::readNotificationAloud,
                onRequestDraft = { pendingDraftNotif = it },
                onClearNotifs = viewModel::clearNotifications
            )

            WellnessSection.HEALTH -> HealthSection(
                uiState = uiState,
                steps = steps,
                hasUsageAccess = hasUsageAccess,
                onRequestActivityPerm = { showActivityRationale = true },
                onOpenUsageSettings = { ScreenTimeHelper.openUsageAccessSettings(context) },
                onToggleVoiceCues = viewModel::toggleBreathingVoiceCues,
                onStartBox = { viewModel.startBoxBreathing(4) },
                onStart478 = { viewModel.startCalm478(3) },
                onStopBreathing = viewModel::stopBreathing
            )

            WellnessSection.DEVICE -> DeviceSection(
                batteryPercent = battery.percent,
                isCharging = battery.isCharging,
                chargingGreeting = settings.chargingGreetingEnabled,
                lowBatteryAlert = settings.lowBatteryAlertEnabled,
                storageReport = uiState.storageReport,
                locationRemindersJson = settings.locationRemindersJson,
                nearbyStatus = uiState.nearbyRemindersStatus,
                hasLocationPerm = hasLocationPerm,
                onToggleChargingGreeting = viewModel::setChargingGreeting,
                onToggleLowBatteryAlert = viewModel::setLowBatteryAlert,
                onClearCache = viewModel::clearJarvisCache,
                onOpenStorageSettings = { StorageHelper.openStorageSettings(context) },
                onRequestLocationPerm = { showLocationRationale = true },
                onAddLocationReminder = viewModel::addLocationReminderAtCurrentGps,
                onDeleteLocationReminder = viewModel::deleteLocationReminder,
                onCheckNearby = viewModel::checkNearbyLocationReminders
            )

            WellnessSection.FUN -> FunSection(
                activePersonality = settings.personalityMode,
                customWakeReply = settings.customWakeReply,
                funOutput = uiState.funOutput,
                onSelectPersonality = viewModel::setPersonality,
                onSaveWakeReply = viewModel::setWakeReply,
                onTestGreeting = viewModel::testGreeting,
                onRunFunPrompt = viewModel::runFunPrompt
            )
        }
    }

    pendingDraftNotif?.let { n ->
        ConfirmDialog(
            title = "Send notification to free AI?",
            message = "To draft a reply, this message from \"${n.title}\" will be sent to free Gemini AI. Sensitive OTP/bank alerts are already blocked.",
            confirmText = "Draft Reply",
            onConfirm = {
                viewModel.draftReplyAfterConsent(n)
                pendingDraftNotif = null
            },
            onDismiss = { pendingDraftNotif = null }
        )
    }

    if (showPhoneRationale) {
        PermissionRationaleDialog(
            title = "Allow Caller Name Announcer?",
            explanation = "Jarvis needs READ_PHONE_STATE and READ_CALL_LOG only to look up incoming callers locally in your Contacts and speak their name. Numbers are never sent to AI. (Note: restricted on Google Play; for personal sideloaded use.)",
            onConfirm = {
                showPhoneRationale = false
                phonePermLauncher.launch(
                    arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG)
                )
            },
            onDismiss = { showPhoneRationale = false }
        )
    }

    if (showActivityRationale) {
        PermissionRationaleDialog(
            title = "Allow Step Counter?",
            explanation = "Jarvis uses your phone's built-in step counter sensor (zero cloud upload) to show today's steps.",
            onConfirm = {
                showActivityRationale = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    activityPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }
            },
            onDismiss = { showActivityRationale = false }
        )
    }

    if (showLocationRationale) {
        PermissionRationaleDialog(
            title = "Allow Location for reminders?",
            explanation = "Jarvis reads your GPS only when saving or checking location reminders in foreground (no continuous background tracking).",
            onConfirm = {
                showLocationRationale = false
                locationPermLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            },
            onDismiss = { showLocationRationale = false }
        )
    }
}

@Composable
private fun AlertsSection(
    hasNotifAccess: Boolean,
    readNotifsEnabled: Boolean,
    announceCallerEnabled: Boolean,
    notifications: List<CapturedNotification>,
    draftReplyText: String?,
    onOpenNotifSettings: () -> Unit,
    onToggleReadNotifs: (Boolean) -> Unit,
    onToggleAnnounceCaller: (Boolean) -> Unit,
    onReadAloud: (CapturedNotification) -> Unit,
    onRequestDraft: (CapturedNotification) -> Unit,
    onClearNotifs: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Notification Reader & Reply Drafter", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Android requires manual Notification Access. OTPs & bank messages are auto-hidden and never sent to Gemini.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!hasNotifAccess) {
                        Button(onClick = onOpenNotifSettings) { Text("Grant Notification Access") }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Read new notifications aloud")
                            Switch(checked = readNotifsEnabled, onCheckedChange = onToggleReadNotifs)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Announce incoming caller name")
                        Switch(checked = announceCallerEnabled, onCheckedChange = onToggleAnnounceCaller)
                    }
                }
            }
        }
        draftReplyText?.let { draft ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Draft Reply Options (never sent automatically)", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(draft, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if (notifications.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent Notifications (untrusted data)", style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = onClearNotifs) { Text("Clear") }
                }
            }
        }
        items(notifications, key = { it.id }) { n ->
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleSmall)
                    Text(n.text, style = MaterialTheme.typography.bodySmall)
                    if (!n.isSensitive) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onReadAloud(n) }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Read")
                            }
                            TextButton(onClick = { onRequestDraft(n) }) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Draft Reply")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthSection(
    uiState: WellnessUiState,
    steps: com.jarvis.assistant.core.health.StepUiState,
    hasUsageAccess: Boolean,
    onRequestActivityPerm: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onToggleVoiceCues: () -> Unit,
    onStartBox: () -> Unit,
    onStart478: () -> Unit,
    onStopBreathing: () -> Unit
) {
    val targetScale = when (uiState.breathingPhase) {
        "Inhale" -> 1.0f
        "Hold" -> 0.92f
        "Exhale", "Exhale slowly" -> 0.55f
        else -> 0.65f
    }
    val orbScale by animateFloatAsState(targetValue = targetScale, label = "breathingScale")
    val primaryColor = MaterialTheme.colorScheme.primary

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Steps
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Step Count Today", style = MaterialTheme.typography.titleSmall)
                    when {
                        !steps.isSupported -> Text("This device has no hardware step counter sensor.", style = MaterialTheme.typography.bodySmall)
                        !steps.hasPermission -> {
                            Text("Grant Physical Activity permission to count steps offline.", style = MaterialTheme.typography.bodySmall)
                            Button(onClick = onRequestActivityPerm) { Text("Enable Step Counter") }
                        }
                        else -> Text("${steps.stepsToday} steps", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Breathing & Meditation timer
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Breathing & Meditation Timer", style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Voice", style = MaterialTheme.typography.labelSmall)
                            Switch(checked = uiState.breathingVoiceCues, onCheckedChange = { onToggleVoiceCues() })
                        }
                    }
                    Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(color = primaryColor.copy(alpha = 0.25f), radius = (size.minDimension / 2f) * orbScale)
                            drawCircle(color = primaryColor.copy(alpha = 0.65f), radius = (size.minDimension / 3f) * orbScale)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(uiState.breathingPhase, style = MaterialTheme.typography.labelLarge)
                            if (uiState.breathingSecondsLeft > 0) {
                                Text("${uiState.breathingSecondsLeft}s", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uiState.isBreathingRunning) {
                            Button(onClick = onStopBreathing) { Text("Stop") }
                        } else {
                            Button(onClick = onStartBox) { Text("Box 4-4-4-4") }
                            OutlinedButton(onClick = onStart478) { Text("Calm 4-7-8") }
                        }
                    }
                }
            }
        }

        // Screen time report
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Screen Time Report (Today)", style = MaterialTheme.typography.titleSmall)
                    if (!hasUsageAccess) {
                        Text("Android requires manual Usage Access approval to show app screen time.", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = onOpenUsageSettings) { Text("Grant Usage Access") }
                    } else if (uiState.screenTimeApps.isEmpty()) {
                        Text("No significant app usage recorded yet today.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        uiState.screenTimeApps.forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(row.appLabel, style = MaterialTheme.typography.bodyMedium)
                                Text("${row.minutes} min", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceSection(
    batteryPercent: Int,
    isCharging: Boolean,
    chargingGreeting: Boolean,
    lowBatteryAlert: Boolean,
    storageReport: com.jarvis.assistant.core.system.StorageReport?,
    locationRemindersJson: String,
    nearbyStatus: String?,
    hasLocationPerm: Boolean,
    onToggleChargingGreeting: (Boolean) -> Unit,
    onToggleLowBatteryAlert: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onRequestLocationPerm: () -> Unit,
    onAddLocationReminder: (String) -> Unit,
    onDeleteLocationReminder: (String) -> Unit,
    onCheckNearby: () -> Unit
) {
    var reminderTitle by remember { mutableStateOf("") }
    val locReminders = remember(locationRemindersJson) { LocationReminderHelper.parseList(locationRemindersJson) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Battery
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (batteryPercent >= 0) "Battery: $batteryPercent% ${if (isCharging) "(Charging)" else ""}" else "Battery status unavailable",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Charging greeting (uses your name)")
                        Switch(checked = chargingGreeting, onCheckedChange = onToggleChargingGreeting)
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Low (≤20%) / Full (≥95%) alerts")
                        Switch(checked = lowBatteryAlert, onCheckedChange = onToggleLowBatteryAlert)
                    }
                }
            }
        }

        // Storage cleanup
        storageReport?.let { rep ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            String.format(Locale.US, "Storage: %.1f GB free / %.1f GB (%d%% used)", rep.freeGb, rep.totalGb, rep.usedPercent),
                            style = MaterialTheme.typography.titleSmall
                        )
                        rep.suggestions.forEach { tip ->
                            Text("• $tip", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onClearCache) { Text("Clear Jarvis Cache") }
                            Button(onClick = onOpenStorageSettings) { Text("Storage Settings") }
                        }
                    }
                }
            }
        }

        // Location reminders (foreground check — Play-safe!)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Location Reminders (Foreground Check)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Honesty note: Continuous background geofencing requires Play Services + restricted background location permission. Jarvis checks proximity when you tap Check Nearby.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reminderTitle,
                        onValueChange = { reminderTitle = it },
                        label = { Text("Reminder when near current GPS") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (!hasLocationPerm) onRequestLocationPerm()
                            else {
                                onAddLocationReminder(reminderTitle)
                                reminderTitle = ""
                            }
                        }) { Text(if (hasLocationPerm) "Pin Here" else "Allow GPS") }
                        OutlinedButton(onClick = onCheckNearby) { Text("Check Nearby") }
                    }
                    nearbyStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
        }

        items(locReminders, key = { it.id }) { r ->
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall)
                        Text(String.format(Locale.US, "%.4f, %.4f (300m)", r.latitude, r.longitude), style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDeleteLocationReminder(r.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete location reminder")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FunSection(
    activePersonality: PersonalityMode,
    customWakeReply: String,
    funOutput: String?,
    onSelectPersonality: (PersonalityMode) -> Unit,
    onSaveWakeReply: (String) -> Unit,
    onTestGreeting: () -> Unit,
    onRunFunPrompt: (String, String) -> Unit
) {
    var wakeInput by remember(customWakeReply) { mutableStateOf(customWakeReply) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Personality & Wake reply
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Personality Mode", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PersonalityMode.entries.forEach { mode ->
                            FilterChip(
                                selected = activePersonality == mode,
                                onClick = { onSelectPersonality(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = wakeInput,
                        onValueChange = { wakeInput = it },
                        label = { Text("Custom wake reply (e.g. Yes, boss!)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSaveWakeReply(wakeInput) }) { Text("Save Reply") }
                        OutlinedButton(onClick = onTestGreeting) { Text("Test Greeting") }
                    }
                }
            }
        }

        // Jokes, Stories, Games & Mood Music
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Fun & Mood Music", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { onRunFunPrompt("Joke", "Tell me one clean, genuinely funny joke.") }) { Text("Joke") }
                        OutlinedButton(onClick = { onRunFunPrompt("Short Story", "Tell me a short uplifting story (~120 words).") }) { Text("Story") }
                        OutlinedButton(onClick = { onRunFunPrompt("Riddle Game", "Give me one clever riddle and wait for my guess.") }) { Text("Riddle Game") }
                        OutlinedButton(onClick = { onRunFunPrompt("Chill Music", "Suggest 5 songs/playlists for a chill relaxing mood (mix of Indian & international).") }) { Text("Chill Music") }
                        OutlinedButton(onClick = { onRunFunPrompt("Focus Music", "Suggest 5 instrumental/study music vibes for deep focus.") }) { Text("Focus Music") }
                    }
                }
            }
        }

        funOutput?.let { out ->
            item {
                Card {
                    Text(out, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                }
            }
        }
    }
}
