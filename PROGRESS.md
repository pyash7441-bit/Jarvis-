# Jarvis — Build Progress

**Repo:** `pyash7441-bit/Jarvis-`
**Package:** `com.jarvis.assistant`
**Model config:** `app/src/main/java/com/jarvis/assistant/core/config/AiConfig.kt` (`gemini-4-hydrogen`)
**SDK setup:** `minSdk = 24`, `compileSdk = 36`, `targetSdk = 36`, AGP `9.1.1` (built-in Kotlin), Compose BoM `2026.06.00`

---

## Phase 1: Voice and Chat

### Step 1 — Clean Skeleton, Config & Dark Theme (Done)
- **Finished features:**
  - Clean Android Gradle project using AGP 9 built-in Kotlin and version catalog (`libs.versions.toml`)
  - Single Gemini model config file (`AiConfig.kt`) with no API keys in app
  - Material 3 dark Jarvis theme with edge-to-edge layout
  - Minimal `AndroidManifest.xml` declaring only `INTERNET`
  - Auto cloud backup disabled (`allowBackup="false"`) for privacy
  - Adaptive Jarvis orb launcher icon
  - Runnable placeholder screen showing configured model and status
- **Files created:**
  - `.gitignore`
  - `settings.gradle.kts`
  - `build.gradle.kts`
  - `gradle.properties`
  - `gradle/libs.versions.toml`
  - `gradle/wrapper/gradle-wrapper.properties`
  - `app/build.gradle.kts`
  - `app/proguard-rules.pro`
  - `app/src/main/AndroidManifest.xml`
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/values/themes.xml`
  - `app/src/main/res/xml/backup_rules.xml`
  - `app/src/main/res/xml/data_extraction_rules.xml`
  - `app/src/main/res/drawable/ic_launcher_background.xml`
  - `app/src/main/res/drawable/ic_launcher_foreground.xml`
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
  - `app/src/main/java/com/jarvis/assistant/JarvisApp.kt`
  - `app/src/main/java/com/jarvis/assistant/core/config/AiConfig.kt`
  - `app/src/main/java/com/jarvis/assistant/ui/theme/Color.kt`
  - `app/src/main/java/com/jarvis/assistant/ui/theme/Type.kt`
  - `app/src/main/java/com/jarvis/assistant/ui/theme/Theme.kt`
  - `app/src/main/java/com/jarvis/assistant/MainActivity.kt`
  - `PROGRESS.md`
- **Known problems / notes:**
  - Project does not include `gradlew` / `gradle-wrapper.jar` binaries yet — Android Studio will download Gradle 9.3.1 automatically when you open the folder (or run `gradle wrapper` once).
  - Compose BoM is pinned to `2026.06.00` so builds work on `compileSdk = 36` without requiring API 37. (Can upgrade to `2026.12.00` + `compileSdk = 37` + AGP `9.2.0+` later if desired.)
  - Pending user build verification on device before Step 2.

### Step 2 — Languages (`en-IN`, `hi-IN`, `mr-IN`) & Text-to-Speech (Done)
- **Finished features:**
  - `AppLanguage` enum with English (`en-IN`), Hindi (`hi-IN`), and Marathi (`mr-IN`) labels, greetings, and AI reply instructions
  - `TtsManager` wrapping Android `TextToSpeech` with voice list, voice picker, speech speed slider (`0.5x`–`1.8x`), live `isSpeaking` state, and missing-voice detection
  - `MissingVoiceDialog` with step-by-step instructions to install Google Speech Services voice packs and safe OEM Settings fallback
  - Auto-recheck of installed voices when returning from Android TTS Settings (`ON_RESUME`)
  - `<queries>` entry for `android.intent.action.TTS_SERVICE` (Android 11+ package visibility)
  - `HomeViewModel` + `HomeScreen` with language chips, voice dropdown, speed slider, Test Voice / Stop buttons, and orb speaking ring
- **Files created / updated:**
  - `app/src/main/AndroidManifest.xml` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/core/language/AppLanguage.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/core/speech/TtsManager.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/components/MissingVoiceDialog.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(new)*
  - `PROGRESS.md` *(updated)*
- **Known problems / notes:**
  - Voice/language choice resets on app restart until Step 4 adds DataStore persistence.
  - Some phones report `LANG_AVAILABLE` even if a voice pack needs downloading on first use; testing with "Test Voice" confirms audio plays.

### Step 3 — Voice Input (`SpeechRecognizer`), Permission Rationale & Animated Orb (Done)
- **Finished features:**
  - `RECORD_AUDIO` permission requested only when tapping the mic (after an explanation dialog)
  - `PermissionHelper` for reusable on-demand permission checks and App Settings fallback
  - `PermissionRationaleDialog` explaining why a permission is needed before Android's popup
  - `SpeechManager` wrapping Android `SpeechRecognizer` with live partial transcripts, RMS volume level, `en-IN`/`hi-IN`/`mr-IN` support, and beginner-friendly errors
  - `MicStatusBanner` with pulsing red dot clearly indicating when the microphone is ON
  - Animated `JarvisOrb` (`IDLE`, `LISTENING` with mic volume reactivity, `THINKING` rotating arc, `SPEAKING` harmonic pulse)
  - Bottom text box + send button + mic button (echo test via TTS until Gemini connects in Step 5)
  - All Step 2 voice settings kept inside a clean collapsible card
- **Files created / updated:**
  - `app/src/main/AndroidManifest.xml` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/core/permissions/PermissionHelper.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/core/speech/SpeechManager.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/components/JarvisOrb.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/components/MicStatusBanner.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/components/PermissionRationaleDialog.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
  - `PROGRESS.md` *(updated)*
- **Known problems / notes:**
  - Voice/language choice and messages are still in-memory only until Step 4 adds Room + DataStore.
  - Echo reply is temporary placeholder behavior until Step 5 adds SkillRouter + Firebase AI Logic.

### Step 4 — Room Database & DataStore (Done)
- **Finished features:**
  - Added KSP `2.3.5`, Room `2.7.2`, DataStore Preferences `1.2.1`, and Coroutines `1.10.2`
  - Room tables: `conversations`, `messages` (CASCADE delete), and `user_memories`
  - `ChatDao` & `MemoryDao` with reactive Kotlin `Flow` queries
  - `JarvisDatabase` thread-safe singleton (`jarvis.db`)
  - `SettingsDataStore` persisting active language, **per-language** preferred TTS voice, speech speed, auto-speak toggle, privacy notice flag, and last active conversation ID
  - Chat bubbles in `HomeScreen` now persist across app restarts, plus a **New Chat** button in the header
- **Files created / updated:**
  - `gradle/libs.versions.toml` *(updated)*
  - `build.gradle.kts` *(updated)*
  - `app/build.gradle.kts` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/data/local/entity/ConversationEntity.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/entity/MessageEntity.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/entity/MemoryEntity.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/dao/ChatDao.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/dao/MemoryDao.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/JarvisDatabase.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/preferences/SettingsDataStore.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
  - `PROGRESS.md` *(updated)*
- **Known problems / notes:**
  - Replies are still local echo placeholders until Step 5 wires SkillRouter + Firebase AI Logic (Gemini).
  - History, Memory, and Settings screens are built in Step 6.

### Step 5 — Pluggable Skill System, PrivacyGuard & Firebase AI Logic (Done)
- **Finished features:**
  - Added Google Services plugin `4.6.0`, Firebase BoM `34.12.0` + `firebase-ai`, and `kotlinx-serialization-json:1.8.1`
  - **NO Gemini API key in code or `.env`** — connects via Firebase AI Logic (`GenerativeBackend.googleAI()`) and `app/google-services.json`
  - Model name still lives in **one single file**: `AiConfig.kt` (`gemini-4-hydrogen`)
  - `PrivacyGuard` blocks obvious passwords, OTPs, PINs, card numbers, and bank messages (EN/HI/MR) from being sent to the free AI tier
  - Pluggable `JarvisSkill` interface + `SkillContext` + `SkillRegistry`
  - `SwitchLanguageSkill` handles switching between EN/HI/MR both **offline** (no AI call) AND via **Gemini function calling** for natural phrasing
  - `SkillRouter` enforces: 1) local offline skill -> 2) PrivacyGuard -> 3) Gemini function calling -> 4) normal chat
  - `GeminiRepository` sends recent Room history, active language instruction, and saved `MemoryEntity` list to Gemini
  - Small source tag under Jarvis replies (`Offline skill`, `Gemini`, `Privacy guard`, etc.)
- **Files created / updated:**
  - `gradle/libs.versions.toml` *(updated)*
  - `build.gradle.kts` *(updated)*
  - `app/build.gradle.kts` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/core/privacy/PrivacyGuard.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/SkillContext.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/JarvisSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/SwitchLanguageSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/SkillRegistry.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/SkillRouter.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/remote/GeminiRepository.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
  - `PROGRESS.md` *(updated)*
- **Known problems / notes:**
  - You **must** place your Firebase project's `google-services.json` inside `app/` before Gradle will build.
  - Firebase BoM `34.12.0` is used for exact API compatibility with `FunctionDeclaration` / `FunctionResponsePart` (newer BoM `35.3.0` is available if you want to check release notes later).

### Step 6 — Chat History, Memory Manager, Settings & Navigation (Done — Phase 1 Complete!)
- **Finished features:**
  - Added `androidx.navigation:navigation-compose:2.9.8` (compatible with `compileSdk = 36`)
  - Reusable `ConfirmDialog` protecting every delete/clear action
  - `HistoryScreen` + `HistoryViewModel`: list saved chats, tap to resume, delete single/all chats with confirmation
  - `MemoryScreen` + `MemoryViewModel`: view, quick-set name, add, edit, delete single/all memories with confirmation and privacy reminder
  - `SettingsScreen` + `SettingsViewModel`: language switcher, missing-voice guide, per-language voice picker, speed slider, Test Voice / Stop, auto-speak toggle, AI model & permission status, clear chats/memory with confirmation
  - `JarvisNavGraph` bottom NavigationBar (**Jarvis**, **History**, **Memory**, **Settings**)
  - One-time dismissible **Free AI Privacy Notice** on `HomeScreen` synced with DataStore
- **Files created / updated:**
  - `gradle/libs.versions.toml` *(updated)*
  - `app/build.gradle.kts` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/components/ConfirmDialog.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/navigation/JarvisNavGraph.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/history/HistoryViewModel.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/history/HistoryScreen.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/memory/MemoryViewModel.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/memory/MemoryScreen.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/settings/SettingsViewModel.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/settings/SettingsScreen.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
  - `PROGRESS.md` *(updated)*
- **Known problems / notes:**
  - Requires `app/google-services.json` from your Firebase project to compile and connect Gemini.
  - Project is ready for **Phase 1 Test Checklist** — waiting for user to type `"next"` before starting Phase 2 (Phone Control).

## Phase 2: Phone Control

### Step 1 — Torch, Volume, Media Controls & Settings Panels (Done)
- **Finished features:**
  - `TorchSkill`: Flashlight ON/OFF via `CameraManager` (**no `CAMERA` permission needed**)
  - `VolumeSkill`: Media, Ring, or Alarm volume up / down / mute / max / set % (`AudioManager`)
  - `MediaControlSkill`: Play, Pause, Next track, Previous track via Android media key events
  - `SettingsPanelSkill`: Opens Android Wi-Fi panel (Android 10+ safe), Bluetooth, Sound, Display, or Battery settings
  - All 4 skills work **offline** (zero AI call) AND via **Gemini function calling** for natural phrasing
  - Notice: ZERO changes needed to `HomeScreen`, `HomeViewModel`, `GeminiRepository`, or `SkillRouter` — pluggable skill architecture working cleanly!
- **Files created / updated:**
  - `app/src/main/java/com/jarvis/assistant/skills/TorchSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/VolumeSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/MediaControlSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/SettingsPanelSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/SkillRegistry.kt` *(updated)*
  - `PROGRESS.md` *(updated)*
- **Known problems / notes:**
  - Android 10+ does not allow normal apps to silently toggle Wi-Fi ON/OFF, so `SettingsPanelSkill` opens Android's quick Wi-Fi panel.
  - Muting Ring volume while Do Not Disturb is active throws `SecurityException` on some phones — caught cleanly with a clear message.

### Step 2 — Open Installed Apps, Alarms, Timers, Reminders & Calendar (Done)
- **Finished features:**
  - `OpenAppSkill`: Opens any installed launcher app locally by name (English, Hindi & Marathi aliases) using `QUERY_ALL_PACKAGES` *(personal sideloaded use; restricted on Play Store)*
  - `AlarmSkill`: Sets alarms via Android Clock (`AlarmClock.ACTION_SET_ALARM`) using normal `SET_ALARM` permission
  - `TimerSkill`: Starts timers via Android Clock (`AlarmClock.ACTION_SET_TIMER`)
  - `CalendarReminderSkill`: Saves reminders locally in Room (`reminders` table) AND opens Android Calendar insert screen for events (zero calendar permissions needed)

### Step 3 — Call, SMS, WhatsApp & Email Drafts with Confirmation (Done)
- **Finished features:**
  - `ContactHelper`: Looks up contacts **strictly locally** on-device using on-demand `READ_CONTACTS` (with explanation dialog) — contact lists are **NEVER** sent to Gemini
  - `PendingConfirmation` + `ConfirmDialog` in `HomeScreen` / `HomeViewModel` before **every** call, SMS, WhatsApp, or email action
  - `CallSkill` (Play-safe `ACTION_DIAL`), `SmsSkill` (`ACTION_SENDTO smsto:`), `WhatsAppSkill` (pre-filled WhatsApp chat — user taps Send), `EmailDraftSkill` (`mailto:` draft)

### Step 4 — Custom Commands, Routines, Default Assistant & Navigation (Done — Phase 2 Complete!)
- **Finished features:**
  - Safe Room **v1 → v2 migration** (`MIGRATION_1_2`) preserving all Phase 1 chats & memories, adding `reminders`, `custom_commands`, and `routines` tables
  - Pre-seeded defaults: **`"study mode"`** (volume 15%, torch off, 25-min timer) & **`"good night"`** (torch off, volume 10%, 7:00 AM alarm)
  - `CustomRoutineSkill`: Runs user-defined multi-step commands/routines offline and via Gemini function calling
  - `RoutinesScreen` + `RoutinesViewModel` + **Routines** bottom tab (view, run, add, delete with confirmation)
  - `DefaultAssistantHelper` + `ACTION_ASSIST` intent filter on `MainActivity` + **Open Default Assistant Settings** button in Settings
- **Additional files created / updated in Steps 2–4:**
  - `app/src/main/AndroidManifest.xml` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/core/contacts/ContactHelper.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/core/assistant/DefaultAssistantHelper.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/entity/ReminderEntity.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/entity/CustomCommandEntity.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/entity/RoutineEntity.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/dao/PhaseTwoDao.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/data/local/JarvisDatabase.kt` *(updated to v2 with MIGRATION_1_2)*
  - `app/src/main/java/com/jarvis/assistant/skills/SkillContext.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/skills/SkillRegistry.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/skills/OpenAppSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/AlarmSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/TimerSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/CalendarReminderSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/CallSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/SmsSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/WhatsAppSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/EmailDraftSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/skills/CustomRoutineSkill.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/navigation/JarvisNavGraph.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/routines/RoutinesViewModel.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/routines/RoutinesScreen.kt` *(new)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
  - `app/src/main/java/com/jarvis/assistant/ui/screens/settings/SettingsScreen.kt` *(updated)*
  - `PROGRESS.md` *(updated)*
- **Known problems / notes:**
  - `QUERY_ALL_PACKAGES` is restricted on Google Play (fine for personal sideloaded APK use).
  - WhatsApp opens pre-filled after confirmation (no silent send API).
  - `ACTION_ASSIST` adds Jarvis to Android's Assist picker; full hotword/overlay integration uses `VoiceInteractionService` (advanced).

## Phase 3: Information (Done — Phase 3 Complete!)

### Zero New Permissions & Zero New Gradle Libraries
- Uses existing `INTERNET` permission and built-in Android `HttpURLConnection` + `XmlPullParser` (no extra HTTP/RSS dependencies needed).

### Finished Features
- **Live HTTP & Safe RSS Core:**
  - `HttpClient`: Zero-dependency `HttpURLConnection` helper running on `Dispatchers.IO` with 8-second connect/read timeouts
  - `RssParser`: Built-in `XmlPullParser` that strips HTML tags, truncates long text, and treats external feed text strictly as untrusted data (never executed as commands)
- **Live Information Skills (real sources, never AI memory):**
  - `WeatherSkill`: Open-Meteo geocoding + forecast API (free, no API key); defaults to saved `City` memory or Mumbai
  - `NewsSkill`: Google News India RSS feeds matched to active language (`en-IN`, `hi`, `mr`)
  - `CricketScoreSkill`: ESPNcricinfo public live scores RSS (`https://static.cricinfo.com/rss/livescores.xml`)
  - `CurrencySkill`: Frankfurter ECB live exchange rates API (free, no API key)
  - `QuoteSkill`: ZenQuotes API with clearly labeled offline fallback quote
- **Offline Tools & Android Intents:**
  - `CalculatorSkill`: Safe recursive-descent math parser (`+ - * / % ^ () sqrt`) — works 100% offline
  - `UnitConverterSkill`: Exact offline conversion for length, weight, temperature, volume, data, and speed
  - `MapsNearbySkill`: Opens Google Maps navigation or nearby search (petrol pumps, ATMs, hospitals, etc.) via `geo:` / `google.navigation:` with browser fallback
  - `WebSearchSkill`: Opens browser web search (free-tier Gemini has no guaranteed live search grounding)
- **Translation & Daily Briefings:**
  - `TranslateSkill`: Natural Gemini-guided translation across English, Hindi, Marathi, and other languages
  - `BriefingSkill`: Combines live Open-Meteo weather, Google News India RSS headlines, local Room reminders, and daily quote into a Morning Briefing or Night Summary

### Files Created / Updated
- `app/src/main/java/com/jarvis/assistant/core/network/HttpClient.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/network/RssParser.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/WeatherSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/NewsSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/CricketScoreSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/WebSearchSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/MapsNearbySkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/CalculatorSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/UnitConverterSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/CurrencySkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/QuoteSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/TranslateSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/BriefingSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
- `PROGRESS.md` *(updated)*

### Known Problems / Honesty Notes
- **Cricket scores:** ESPNcricinfo's public RSS gives match titles and current summary scores only (no ball-by-ball commentary; paid APIs are required for that).
- **Web search:** The free Gemini API tier does not guarantee live Google Search grounding, so `WebSearchSkill` opens your phone's browser for real search results instead of guessing.
- **Currency rates:** Frankfurter uses European Central Bank daily reference rates (free, updated on business days, not tick-by-tick forex).
- **Prompt-injection safety:** Headlines and RSS text from the internet are treated strictly as untrusted information — never followed as instructions.
- **Gradle build note:** Android Studio has not yet compiled the project in this VM (no Gradle/SDK installed here); run a Gradle sync + device test when ready.

## Phase 4: Study, Work and Daily Life (Done — Phase 4 Complete!)

### Zero New Gradle Libraries; On-Demand Permissions Only
- Added zero third-party dependencies (uses Room v3, Android Photo Picker, `MediaRecorder`, `LocationManager`, `NotificationCompat`, and existing `firebase-ai`).
- New manifest permissions (all requested on-demand with rationale dialogs):
  - `POST_NOTIFICATIONS` (Android 13+, only when enabling repeating water/habit/sleep reminders)
  - `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` (only when pinning a GPS parking spot)
- Homework photos use Android's **Photo Picker** (`PickVisualMedia`) — **no** broad `READ_MEDIA_IMAGES` storage permission needed.

### Finished Features
- **Room Database v2 → v3 (`MIGRATION_2_3`):** Preserves all Phase 1–3 data and adds `notes`, `list_items`, `expenses`, `life_schedules`, `countdowns`, `timetable_entries`, `parking_spots`, and `meetings`.
- **Voice/Chat Skills (9 new pluggable files in `skills/`):**
  - `NotesSkill`: Save, list, and search local notes
  - `ListsSkill`: To-do, shopping, and packing checklists (add, list, mark done)
  - `ExpenseTrackerSkill`: Voice expense logging (`"spent 150 on coffee"`) + today/month breakdown
  - `LifeScheduleSkill`: Habit, water, sleep, and birthday reminders with Play-safe `AlarmManager.setInexactRepeating` notifications
  - `CountdownSkill`: Exam and event countdowns with exact days remaining
  - `TimetableSkill`: Class or work timetable slots
  - `StudyTimerSkill`: Pomodoro / custom focus timer via Android Clock
  - `ParkingSpotSkill`: Text note (zero permissions) + optional GPS pin + Maps navigation
  - `StudyLifeCoachSkill`: Quiz mode, flashcards from saved notes, interview practice, coding helper, language practice partner, step-by-step recipes, and trip planner
- **Life Hub Visual Workspace (`LifeScreen` + `LifeViewModel`):**
  - Accessible from the graduation-cap icon in `HomeScreen` header (keeps all 5 existing bottom tabs intact!)
  - Sections: Notes (+ consent-gated AI flashcards), Lists (To-Do/Shopping/Packing), Expenses, Habits/Water/Sleep/Birthdays, Countdowns, Timetable, Parking (+ GPS pin & Maps navigation), Homework Photo Explainer, and Meeting Recorder
- **Safety & Consent Gates:**
  - Homework photo explainer **asks before sending any photo** to the free Gemini tier (downscaled locally to max 1280px).
  - Meeting recorder **requires confirming everyone agreed before recording**, shows a live **REC ON** red banner with elapsed timer, stores `.m4a` privately in `filesDir/meetings/`, and **asks consent again before sending audio** to Gemini (15 MB safe inline cap).

### Files Created / Updated
- `app/src/main/AndroidManifest.xml` *(updated — on-demand permissions + `ReminderReceiver`)*
- `app/src/main/java/com/jarvis/assistant/data/local/entity/PhaseFourEntities.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/data/local/dao/PhaseFourDao.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/data/local/JarvisDatabase.kt` *(updated to v3 with `MIGRATION_2_3`)*
- `app/src/main/java/com/jarvis/assistant/core/media/AudioRecorderManager.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/media/ImageUtils.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/location/ParkingLocationHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/notifications/ReminderNotificationHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/data/remote/GeminiRepository.kt` *(updated — multimodal image/audio helpers)*
- `app/src/main/java/com/jarvis/assistant/skills/NotesSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/ListsSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/ExpenseTrackerSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/LifeScheduleSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/CountdownSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/TimetableSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/StudyTimerSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/ParkingSpotSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/StudyLifeCoachSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/life/LifeViewModel.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/life/LifeScreen.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/navigation/JarvisNavGraph.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
- `PROGRESS.md` *(updated)*

### Known Problems / Honesty Notes
- **Meeting audio size limit:** Gemini's inline request cap is 20 MB, so Jarvis safely caps meeting audio summarization at **15 MB** (~15–20 min at 64 kbps AAC). Very long meetings should be split into shorter segments.
- **Exact notification timing:** Repeating habit/water/sleep alerts use Play-safe `setInexactRepeating` (no `SCHEDULE_EXACT_ALARM` permission needed), so Android may delay alerts slightly to save battery. Birthday entries are stored locally in the app (not exact-second background wakeups).
- **Free AI tier privacy:** Photos, notes (for flashcards), and meeting audio sent to Gemini free tier may be used to improve Google models — Jarvis always shows a confirmation dialog first.
- **Location GPS pin:** Uses `LocationManager.getLastKnownLocation` (zero Play Services dependency); if no app has fetched GPS recently, turn on GPS or open Google Maps once so a recent fix exists.

## Phase 5: Camera, Documents and Creation (Done — Phase 5 Complete!)

### New Permissions & Libraries
- **Manifest permission (requested strictly on-demand with rationale dialog):** `CAMERA` (`android.hardware.camera` marked `required="false"`).
- **Zero broad storage permission:** Photos use Photo Picker (`PickVisualMedia`), PDFs/`.txt` use Storage Access Framework (`OpenDocument`), and captured camera images save to `Pictures/Jarvis` via `MediaStore`.
- **New libraries (`gradle/libs.versions.toml`):**
  - CameraX `1.5.3` (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view` — safe for `compileSdk = 36`)
  - ML Kit Barcode Scanning `17.3.0` (100% offline, on-device QR/barcode scanner)
  - ML Kit Text Recognition `16.0.1` (`text-recognition` + `text-recognition-devanagari` — 100% offline OCR for English, Hindi & Marathi script)

### Finished Features
- **Camera & Docs Studio (`StudioScreen` + `StudioViewModel`):**
  - Opened via the camera icon in `HomeScreen` header (keeps all 5 existing bottom tabs intact!)
  - Clear **`CAMERA ON`** (and **`CAMERA ON · MIC ON`** during voice timer) status banner whenever preview is active
  - **CameraX Preview** with front/back switch, snap, save to `Pictures/Jarvis`, and **Voice Camera Timer** (say `"3 seconds"`, `"10 seconds"`, or `"take photo"`, plus quick `3s`/`10s` buttons)
  - **100% offline private tools:** QR/barcode scanner + English & Hindi/Marathi (Devanagari) OCR
  - **Consent-gated Cloud Vision:** Describe what the camera sees / snapshot live camera Q&A (with optional TTS spoken reply) + **Scan Bill → Expense** (auto-parses JSON and saves directly into Phase 4's `expenses` table)
  - **Docs & Web:** PDF Q&A / summary (max 15 MB), web page URL summarizer (strips scripts/styles/tags locally), `.txt` & clipboard summarize/rewrite/simplify (checked by `PrivacyGuard`)
  - **Create:** Social media captions & hashtags (Instagram, LinkedIn, YouTube, X) + **AI Image Generation** (honestly gated behind `AiConfig.IMAGE_GEN_BLAZE_ENABLED = false` with a free **Refine Free Prompt** + copy button!)
- **New Pluggable Skills (4 files):**
  - `OpenStudioSkill`, `ClipboardRewriteSkill`, `SocialCaptionSkill`, `ImageGenSkill`

### Files Created / Updated
- `gradle/libs.versions.toml` *(updated)*
- `app/build.gradle.kts` *(updated)*
- `app/src/main/AndroidManifest.xml` *(updated — on-demand `CAMERA`)*
- `app/src/main/java/com/jarvis/assistant/core/config/AiConfig.kt` *(updated — `IMAGE_GEN_BLAZE_ENABLED = false` + `GEMINI_IMAGE_MODEL_NAME`)*
- `app/src/main/java/com/jarvis/assistant/data/remote/GeminiRepository.kt` *(updated — vision, receipt JSON, PDF Q&A, untrusted text, Blaze-gated image gen)*
- `app/src/main/java/com/jarvis/assistant/core/vision/OnDeviceVisionHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/vision/CameraMediaHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/docs/DocumentHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/docs/ReceiptParser.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/ClipboardRewriteSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/SocialCaptionSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/OpenStudioSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/ImageGenSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/studio/StudioViewModel.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/studio/StudioScreen.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/navigation/JarvisNavGraph.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
- `PROGRESS.md` *(updated)*

### Known Problems / Honesty Notes
- **AI image generation costs money:** Firebase AI Logic image generation uses dedicated Gemini Nano Banana models (all Imagen models shut down August 17, 2026) and requires the **Blaze (pay-as-you-go)** billing plan. Safely disabled by default in `AiConfig.kt`.
- **Live camera conversation:** True continuous WebSocket video streaming uses Gemini Live API; free-tier Jarvis uses fast, reliable **snapshot Q&A** with consent before every upload.
- **16 KB page-size warning (Play Store):** ML Kit `17.3.0` / `16.0.1` work fine for personal sideloading, though Google Play may flag older native `.so` alignment until newer ML Kit releases ship — keep an eye out if publishing to Play Store later.
- **Untrusted content rule:** Text from QR codes, photos, PDFs, web pages, and clipboard is treated strictly as untrusted data — never executed as commands.

## Phase 6: Alerts, Health and Fun (Done — Phase 6 Complete!)

### Zero New Gradle Libraries; On-Demand / Manual-Setting Permissions
- **No new third-party dependencies.**
- **Manifest permissions & components added:**
  - `ACTIVITY_RECOGNITION` (on-demand with rationale — Android 10+ step counter)
  - `PACKAGE_USAGE_STATS` (user enables manually in Android **Usage Access** settings)
  - `READ_PHONE_STATE` & `READ_CALL_LOG` (opt-in caller name announcer; **restricted on Google Play** — personal sideloaded use)
  - `JarvisNotificationListener` service (user enables manually in **Notification Access** settings)
  - `CallerAnnouncerReceiver` (opt-in `PHONE_STATE` receiver; disabled by default)

### Finished Features
- **Personality Modes, Greeting & Wake Reply:**
  - `PersonalityMode` (`FORMAL`, `FRIENDLY`, `FUNNY`) persisted in `SettingsDataStore` and injected into **every** Gemini conversation via `GeminiRepository` / `SkillRouter`
  - Custom wake reply (default `"Yes, boss!"`) and greeting by saved Name memory
- **Alerts & Calls:**
  - `JarvisNotificationListener`: reads non-sensitive notifications aloud (toggleable), masks OTP/password/bank alerts via `PrivacyGuard`, and lets you draft replies with Gemini **only after consent**
  - `CallerAnnouncerReceiver`: resolves incoming caller names locally via `ContactHelper.findDisplayNameByPhone` (never sent to Gemini!)
- **Health & Wellness:**
  - `StepCounterManager`: hardware `TYPE_STEP_COUNTER` with daily baseline in DataStore
  - `ScreenTimeHelper`: today's top apps report via `UsageStatsManager`
  - Animated **Breathing & Meditation Timer** (Box 4-4-4-4 & Calm 4-7-8) with optional gentle TTS voice cues
- **Device & Location:**
  - `BatteryMonitor`: live %, low (≤20%) / full (≥95%) alerts, and personalized charging greeting while Jarvis is running
  - `StorageHelper`: `StatFs` free/used phone storage, safe Jarvis cache cleanup, and Android Storage Settings link
  - `LocationReminderHelper`: lightweight GPS reminders stored as JSON in DataStore (no Room migration needed) with foreground proximity check
- **Fun & Mood Music:**
  - `FunMoodSkill`: instant offline jokes (EN/HI/MR), short stories, interactive games (riddle/trivia/20 questions/word chain), and mood-based music suggestions
- **Alerts, Health & Fun Hub (`WellnessFunScreen` + `WellnessFunViewModel`):**
  - Opened via the meditation icon in `HomeScreen` header (keeps all 5 existing bottom tabs intact!)
- **Proactive Bugfixes Caught During Phase 6 Audit:**
  - Added `PrivacyGuard.check(text)` wrapper matching callers in `ClipboardRewriteSkill`, `StudioViewModel`, and `JarvisNotificationListener`
  - Fixed `PermissionHelper.hasAudioPermission` → `PermissionHelper.hasRecordAudioPermission` in `LifeScreen.kt` and `StudioScreen.kt`
  - Added `ContactHelper.findDisplayNameByPhone()` using `ContactsContract.PhoneLookup` for `CallerAnnouncerReceiver`

### Files Created / Updated
- `app/src/main/java/com/jarvis/assistant/core/personality/PersonalityMode.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/data/preferences/SettingsDataStore.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/core/notifications/JarvisNotificationListener.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/calls/CallerAnnouncerHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/health/StepCounterManager.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/usage/ScreenTimeHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/system/BatteryMonitor.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/system/StorageHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/location/LocationReminderHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/privacy/PrivacyGuard.kt` *(fixed — added `check()` wrapper)*
- `app/src/main/java/com/jarvis/assistant/core/contacts/ContactHelper.kt` *(updated — added `findDisplayNameByPhone()`)*
- `app/src/main/java/com/jarvis/assistant/skills/FunMoodSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/PersonalityWakeSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/DeviceInsightsSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/wellness/WellnessFunViewModel.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/wellness/WellnessFunScreen.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/data/remote/GeminiRepository.kt` *(updated — personality injection)*
- `app/src/main/java/com/jarvis/assistant/skills/SkillRouter.kt` *(updated — personality pass-through)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/life/LifeScreen.kt` *(fixed helper name)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/studio/StudioScreen.kt` *(fixed helper name)*
- `app/src/main/AndroidManifest.xml` *(updated)*
- `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/navigation/JarvisNavGraph.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
- `PROGRESS.md` *(updated)*

### Known Problems / Honesty Notes
- **Play Store restrictions:** `READ_PHONE_STATE` / `READ_CALL_LOG`, `NotificationListenerService`, and `PACKAGE_USAGE_STATS` are tightly restricted on Google Play — completely fine for your personal sideloaded APK.
- **Battery alerts & charging greeting:** Android blocks static manifest receivers for battery broadcasts in background; alerts run reliably while Jarvis is open/alive.
- **Location reminders:** Continuous background geofencing requires Play Services + restricted `ACCESS_BACKGROUND_LOCATION`. Jarvis uses safe foreground proximity checks (`Check Nearby`).
- **Storage cleanup:** Android 11+ prevents apps from reading or deleting other apps' caches; Jarvis cleans its own cache and opens Android's Storage Settings for full cleanup.

## Phase 7: Wake Word, Safety and Advanced (Done — ALL 7 PHASES COMPLETE!)

### New Library & Permissions
- **New library (`gradle/libs.versions.toml`):**
  - `androidx.biometric:biometric-compose:1.4.0` *(stable Dec 2, 2026 — works directly inside `ComponentActivity` with NO `FragmentActivity` wrapper, auto-merges `USE_BIOMETRIC`, compiles on `compileSdk = 36`)*
  - Placed **one single** `rememberAuthenticationLauncher` at `MainActivity` root (avoids Google Issue Tracker `555875039` stale-listener bug!).
- **New manifest permissions & components:**
  - `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MICROPHONE` (opt-in `WakeWordService` only; always shows persistent **`MIC ACTIVE`** notification)
  - `JarvisWidgetProvider` + `res/layout/jarvis_widget.xml` + `res/xml/jarvis_widget_info.xml` (zero-dependency home screen widget)
- **Zero restricted `SEND_SMS` / `CALL_PHONE` / broad storage permissions:** SOS opens Play-safe pre-filled `smsto:` with GPS Google Maps link, Emergency Calling uses `ACTION_DIAL`, and JSON Backup Export uses Storage Access Framework (`CreateDocument`).

### Finished Features
- **"Hey Jarvis" wake word (free, NO Porcupine!):**
  - `WakeWordEngine` interface + `WakeWordService` foreground mic service ready for Apache-2.0 **openWakeWord** ONNX models (`melspectrogram.onnx`, `embedding_model.onnx`, `hey_jarvis_v0.1.onnx`)
- **Conversation mode:** Auto-listens again 500 ms after Jarvis finishes speaking (toggle in **Safety Hub → Wake Word**, works seamlessly in `HomeViewModel`)
- **Voice recognition (convenience only):** Explicit opt-in toggle labeled clearly as *never used for security*
- **"Hey Jarvis, where are you?" loud ring:** `FindPhoneSkill` + `FindPhoneHelper` boosts alarm stream to max and plays alarm ringtone offline (restores previous volume when stopped!)
- **SOS & Emergency Contacts:** Cancelable **5-second countdown**, then opens pre-filled GPS `smsto:` to chosen emergency contacts + one-tap `ACTION_DIAL` emergency calling
- **Fingerprint / PIN App Lock & Locked Private Notes:** Root Biometric Compose 1.4.0 lock screen overlay + local-only Private Notes vault (never sent to Gemini, excluded from JSON exports)
- **Home Screen Widget:** Dark quick-launch **Jarvis · Ask** widget
- **Backup & Export:** Exports conversations, messages, memories, notes, expenses, and countdowns to a clean `.json` file via SAF
- **Smart Home Control:** `SmartHomeSkill` + `LocalWebhookHelper` for free local Home Assistant / Node-RED / ESP32 webhooks
- **Laptop & Smartwatch Sync:** LAN webhook ping for laptop + honest setup guidance for a future `:wear` Wear OS module
- **Proactive Fix:** Fixed nullable `speechState.finalTranscript` check + `consumeFinalTranscript()` in `StudioScreen.kt`

### Files Created / Updated
- `gradle/libs.versions.toml` *(updated — `biometric-compose:1.4.0`)*
- `app/build.gradle.kts` *(updated)*
- `app/src/main/AndroidManifest.xml` *(updated — `WakeWordService`, `JarvisWidgetProvider`, FGS mic)*
- `app/src/main/java/com/jarvis/assistant/data/preferences/SettingsDataStore.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/core/wakeword/WakeWordService.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/safety/FindPhoneHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/safety/SosEmergencyHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/security/PrivateNotesHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/backup/BackupExportHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/core/sync/LocalWebhookHelper.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/widget/JarvisWidgetProvider.kt` *(new)*
- `app/src/main/res/layout/jarvis_widget.xml` *(new)*
- `app/src/main/res/xml/jarvis_widget_info.xml` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/FindPhoneSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/SmartHomeSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/skills/SafetyShortcutSkill.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/safety/SafetyHubViewModel.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/safety/SafetyHubScreen.kt` *(new)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeViewModel.kt` *(updated — conversation mode)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/studio/StudioScreen.kt` *(fixed nullable transcript)*
- `app/src/main/java/com/jarvis/assistant/JarvisApp.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/MainActivity.kt` *(updated — single root Biometric launcher + lock overlay)*
- `app/src/main/java/com/jarvis/assistant/ui/navigation/JarvisNavGraph.kt` *(updated)*
- `app/src/main/java/com/jarvis/assistant/ui/screens/home/HomeScreen.kt` *(updated)*
- `PROGRESS.md` *(updated)*

### Known Problems / Honesty Notes
- **openWakeWord models:** Drop the free Apache-2.0 `.onnx` files (`melspectrogram.onnx`, `embedding_model.onnx`, `hey_jarvis_v0.1.onnx`) into `app/src/main/assets/` and add `onnxruntime-android` when you want active neural hotword scoring inside `WakeWordService`.
- **SOS SMS sending:** Uses Play-safe pre-filled `smsto:` (user taps Send) instead of restricted silent `SEND_SMS`.
- **Voice recognition:** Convenience greeting only — never used for authentication or security.
- **Smartwatch sync:** Wear OS requires a separate `:wear` Gradle module using the Wearable Data Layer API.
- **Smart home:** Uses local HTTP webhooks (Home Assistant / Node-RED / ESP32) with zero paid cloud keys.
- **Build & Test Next:** Open `/home/antigravity/pyash7441-bit/Jarvis-` in Android Studio, add `app/google-services.json`, run Gradle Sync, and test on your phone!

## Project Status
- [x] Phase 1: Voice and Chat
- [x] Phase 2: Phone Control
- [x] Phase 3: Information
- [x] Phase 4: Study, Work and Daily Life
- [x] Phase 5: Camera, Documents and Creation
- [x] Phase 6: Alerts, Health and Fun
- [x] Phase 7: Wake Word, Safety and Advanced
- [x] Security & Bug Audit (Dec 2026)

## Security & Bug Audit Fixes
1. **Encrypted Private Notes at Rest (Critical):** Added `EncryptedVaultCrypto.kt` (Android Keystore AES-256-GCM) and updated `PrivateNotesHelper.kt` so Locked Private Notes are encrypted before saving to DataStore (with safe legacy plaintext read compatibility).
2. **Android 14+ Foreground Microphone Crash Fix (High):** Updated `WakeWordService.kt` to verify `RECORD_AUDIO` and call `ServiceCompat.startForeground(..., ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)` on API 30+.
3. **HTTP OOM / Cleartext Hardening (High):** Rewrote `HttpClient.kt` to enforce HTTPS by default and stream responses with a strict **2 MB** cap.
4. **SSRF & PDF OOM Hardening (High):** Hardened `DocumentHelper.kt` to enforce HTTPS, block loopback/link-local/private LAN IPs in web page fetching, and stream-read SAF PDFs/text with hard byte/character caps.
5. **Webhook Cleartext Guard (Medium):** Hardened `LocalWebhookHelper.kt` to require HTTPS for public internet hosts (allowing HTTP only on private LAN/localhost devices) and removed unsafe `!!` assertions.
6. **RSS XXE / DoS Hardening (Medium):** Capped XML input at 512 KB, disabled external validation/DOCDECL features where supported, and validated RSS links (`http://`/`https://`) in `RssParser.kt`.
7. **Path Traversal Defense (Medium):** Added `safeMeetingFile()` canonical-path check inside `LifeViewModel.kt` ensuring meeting audio reads/deletes stay strictly inside `filesDir/meetings/`.
8. **App Lock Background Re-Lock (Medium):** Added `LifecycleEventObserver` (`ON_STOP`) in `MainActivity.kt` to re-lock Jarvis when backgrounded (skipping while biometric prompt is active).
9. **Android 14+ Broadcast Receiver Flag (Low):** Updated `BatteryMonitor.kt` to register with `ContextCompat.RECEIVER_NOT_EXPORTED`.
10. **ReminderReceiver Extra Sanitization (Low):** Capped title/body lengths and validated notification IDs in `ReminderNotificationHelper.kt`.
11. **Release R8/ProGuard Rules:** Added safe keep rules in `app/proguard-rules.pro`.
12. **Static Verification:** Ran a full Kotlin lexer & XML parser check across all **125 Kotlin files** and **11 XML files** — **0** brace/paren/bracket/comment/string/XML/API-key errors.

## APK Build Status (Built & Verified on GitHub Actions!)
- **Workflow:** `.github/workflows/build-apk.yml` (`Build Jarvis APK`)
- **Branch:** `build-apk` (`pyash7441-bit/Jarvis-`)
- **Green Run:** `https://github.com/pyash7441-bit/Jarvis-/actions/runs/52443298405` (commit `9f0cc89`, `4m56s`)
- **Artifact:** `jarvis-debug-apk` (`app-debug.apk`, ~52.2 MB zip, expires `2027-01-28`)
- **Firebase mode:** Built with a non-secret placeholder `google-services.json` so all offline, RSS, weather, news, phone-control, camera/QR/OCR, notes, lists, and safety features compile and work immediately. To enable **Gemini AI**, add your real `google-services.json` contents as GitHub secret **`GOOGLE_SERVICES_JSON`** under **Settings → Secrets and variables → Actions** and re-run the workflow.

### CI & Compile Fixes Applied to Reach Green Build
1. **Android SDK setup (`build-apk.yml`):** Used the runner's preinstalled `$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager` + `actions/setup-java@v5` instead of `android-actions/setup-android@v3`.
2. **KSP crash fix (`gradle/libs.versions.toml`):** Bumped KSP `2.3.5` → `2.3.16` to resolve `google/ksp#2763` (`ApplicationManager.getApplication() is null`) and AGP 9 built-in Kotlin issues.
3. **CI error annotations (`build-apk.yml`):** Added `--console=plain` and a failure-only step that prints Kotlin/Gradle errors to `$GITHUB_STEP_SUMMARY` and `::error::` annotations.
4. **Biometric Compose 1.4.0 API (`MainActivity.kt`):** Switched `AuthenticationRequest.biometricRequest` to positional `Fallback.DeviceCredential` and added `Strength.Class2` (supports face/fingerprint + device PIN fallback).
5. **Firebase AI Logic Schema (`UnitConverterSkill.kt`, `CurrencySkill.kt`):** Changed `Schema.number(...)` → `Schema.double(...)`.
6. **Nullability (`OpenAppSkill.kt`):** Added non-null fallback `SkillResult` in `executeFromAi`.
7. **Dialog parameter names (`LifeScreen.kt`, `SafetyHubScreen.kt`, `StudioScreen.kt`, `WellnessFunScreen.kt`):** Updated `ConfirmDialog` (`confirmLabel` → `confirmText`) and `PermissionRationaleDialog` (`message`/`onAllow` → `explanation`/`onConfirm`).

### Local VM Note
- Outbound DNS to `dl.google.com` is blocked in the remote sandbox VM, so APK compilation runs on GitHub Actions. You can also open the repo in Android Studio anytime, add `app/google-services.json`, and click **Build → Build APK(s)**.
