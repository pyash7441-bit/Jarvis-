package com.jarvis.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Biometric.Fallback
import androidx.biometric.AuthenticationResult
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvis.assistant.ui.navigation.JarvisNavGraph
import com.jarvis.assistant.ui.screens.history.HistoryViewModel
import com.jarvis.assistant.ui.screens.home.HomeViewModel
import com.jarvis.assistant.ui.screens.life.LifeViewModel
import com.jarvis.assistant.ui.screens.memory.MemoryViewModel
import com.jarvis.assistant.ui.screens.routines.RoutinesViewModel
import com.jarvis.assistant.ui.screens.safety.SafetyHubViewModel
import com.jarvis.assistant.ui.screens.settings.SettingsViewModel
import com.jarvis.assistant.ui.screens.studio.StudioViewModel
import com.jarvis.assistant.ui.screens.wellness.WellnessFunViewModel
import com.jarvis.assistant.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as JarvisApp

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            JarvisTheme {
                // Single root Biometric Compose 1.4.0 launcher (no FragmentActivity needed, avoids Issue 555875039!)
                var pendingAuthSuccess by remember { mutableStateOf<(() -> Unit)?>(null) }
                var authInProgress by remember { mutableStateOf(false) }
                var authError by remember { mutableStateOf<String?>(null) }
                val authLauncher = rememberAuthenticationLauncher { result ->
                    authInProgress = false
                    when (result) {
                        is AuthenticationResult.Success -> {
                            authError = null
                            val action = pendingAuthSuccess
                            pendingAuthSuccess = null
                            action?.invoke()
                        }
                        is AuthenticationResult.Error -> {
                            pendingAuthSuccess = null
                            authError = result.errString.toString()
                        }
                        is AuthenticationResult.CustomFallbackSelected -> {
                            pendingAuthSuccess = null
                        }
                    }
                }
                val requestBiometric: (String, () -> Unit) -> Unit = { title, onSuccess ->
                    authInProgress = true
                    pendingAuthSuccess = onSuccess
                    val req = AuthenticationRequest.biometricRequest(
                        title,
                        Fallback.DeviceCredential,
                    ) {
                        setMinStrength(AuthenticationRequest.Biometric.Strength.Class2)
                        setIsConfirmationRequired(false)
                    }
                    authLauncher.launch(req)
                }

                val settings by app.settingsStore.settings.collectAsStateWithLifecycle(
                    initialValue = com.jarvis.assistant.data.preferences.UserSettings()
                )
                var isAppUnlocked by remember { mutableStateOf(false) }
                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

                // Security fix: re-lock Jarvis when user backgrounds the app (unless biometric sheet is open)
                androidx.compose.runtime.DisposableEffect(lifecycleOwner, settings.appLockEnabled) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP &&
                            settings.appLockEnabled &&
                            !authInProgress
                        ) {
                            isAppUnlocked = false
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(settings.appLockEnabled) {
                    if (!settings.appLockEnabled) {
                        isAppUnlocked = true
                    }
                }

                if (settings.appLockEnabled && !isAppUnlocked) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(12.dp))
                            Text("Jarvis is Locked", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                authError ?: "Unlock with your fingerprint, face, or device PIN.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(20.dp))
                            Button(onClick = { requestBiometric("Unlock Jarvis") { isAppUnlocked = true } }) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                                Text("  Unlock")
                            }
                        }
                    }
                } else {
                    val homeViewModel: HomeViewModel = viewModel(
                        factory = HomeViewModel.Factory(
                            appContext = app.applicationContext,
                            ttsManager = app.ttsManager,
                            speechManager = app.speechManager,
                            chatDao = app.database.chatDao(),
                            memoryDao = app.database.memoryDao(),
                            settingsStore = app.settingsStore,
                            skillRouter = app.skillRouter
                        )
                    )
                    val lifeViewModel: LifeViewModel = viewModel(
                        factory = LifeViewModel.Factory(
                            appContext = app.applicationContext,
                            noteDao = app.database.noteDao(),
                            listItemDao = app.database.listItemDao(),
                            expenseDao = app.database.expenseDao(),
                            lifeScheduleDao = app.database.lifeScheduleDao(),
                            countdownDao = app.database.countdownDao(),
                            timetableDao = app.database.timetableDao(),
                            parkingSpotDao = app.database.parkingSpotDao(),
                            meetingDao = app.database.meetingDao(),
                            audioRecorder = app.audioRecorder,
                            geminiRepository = app.geminiRepository,
                            settingsStore = app.settingsStore
                        )
                    )
                    val studioViewModel: StudioViewModel = viewModel(
                        factory = StudioViewModel.Factory(
                            appContext = app.applicationContext,
                            geminiRepository = app.geminiRepository,
                            expenseDao = app.database.expenseDao(),
                            ttsManager = app.ttsManager,
                            settingsStore = app.settingsStore
                        )
                    )
                    val wellnessFunViewModel: WellnessFunViewModel = viewModel(
                        factory = WellnessFunViewModel.Factory(
                            appContext = app.applicationContext,
                            settingsStore = app.settingsStore,
                            memoryDao = app.database.memoryDao(),
                            ttsManager = app.ttsManager,
                            batteryMonitor = app.batteryMonitor,
                            stepCounterManager = app.stepCounterManager,
                            geminiRepository = app.geminiRepository
                        )
                    )
                    val safetyHubViewModel: SafetyHubViewModel = viewModel(
                        factory = SafetyHubViewModel.Factory(
                            appContext = app.applicationContext,
                            database = app.database,
                            settingsStore = app.settingsStore
                        )
                    )
                    val routinesViewModel: RoutinesViewModel = viewModel(
                        factory = RoutinesViewModel.Factory(
                            appContext = app.applicationContext,
                            reminderDao = app.database.reminderDao(),
                            customCommandDao = app.database.customCommandDao(),
                            routineDao = app.database.routineDao(),
                            customRoutineSkill = app.customRoutineSkill,
                            ttsManager = app.ttsManager,
                            settingsStore = app.settingsStore
                        )
                    )
                    val historyViewModel: HistoryViewModel = viewModel(
                        factory = HistoryViewModel.Factory(
                            chatDao = app.database.chatDao(),
                            settingsStore = app.settingsStore
                        )
                    )
                    val memoryViewModel: MemoryViewModel = viewModel(
                        factory = MemoryViewModel.Factory(
                            memoryDao = app.database.memoryDao()
                        )
                    )
                    val settingsViewModel: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.Factory(
                            ttsManager = app.ttsManager,
                            settingsStore = app.settingsStore,
                            chatDao = app.database.chatDao(),
                            memoryDao = app.database.memoryDao()
                        )
                    )

                    JarvisNavGraph(
                        homeViewModel = homeViewModel,
                        lifeViewModel = lifeViewModel,
                        studioViewModel = studioViewModel,
                        wellnessFunViewModel = wellnessFunViewModel,
                        safetyHubViewModel = safetyHubViewModel,
                        onRequestBiometric = requestBiometric,
                        speechManager = app.speechManager,
                        routinesViewModel = routinesViewModel,
                        historyViewModel = historyViewModel,
                        memoryViewModel = memoryViewModel,
                        settingsViewModel = settingsViewModel
                    )
                }
            }
        }
    }
}
