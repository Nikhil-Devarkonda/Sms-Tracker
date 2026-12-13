# Technical Plan: SMS Sound & Vibrate Mode Control

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
Use `HomeViewModel` (`StateFlow<HomeUiState>`) backed by `SettingsRepository` (`DataStoreSettingsRepository` using Jetpack DataStore Preferences) to store per-mode `enabled` flags and `command` strings (`AppSettings.soundVibrate`). `HomeScreen` (Compose Material 3) binds switches and `OutlinedTextField`s and guards activation with `READ_SMS` and `ACCESS_NOTIFICATION_POLICY` checks via `rememberLauncherForActivityResult`. `SmsBroadcastReceiver` uses `goAsync()` + `SmsCommandProcessor` to dispatch `AudioManager` changes on matching `SMS_RECEIVED` broadcasts.

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/domain/SmsCommandProcessor.kt` — Pure command matching
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.kt` — `AudioManager` ringer mode execution
- `app/src/main/java/com/nikhidev/smstacker/data/AppSettings.kt` & `DataStoreSettingsRepository.kt` — DataStore persistence
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeViewModel.kt` & `HomeScreen.kt` — State & Compose UI
- `app/src/main/AndroidManifest.xml` — `RECEIVE_SMS`, `READ_SMS`, `ACCESS_NOTIFICATION_POLICY`

## 3. Data Models & Storage
Jetpack DataStore Preferences (`settings_prefs`): `silent_enabled`, `silent_command`, `volume_enabled`, `volume_command`, `vibrate_enabled`, `vibrate_command`.

## 4. Android Permissions & APIs
- `RECEIVE_SMS`, `READ_SMS`
- `ACCESS_NOTIFICATION_POLICY` (`NotificationManager.isNotificationPolicyAccessGranted()` on `Build.VERSION_CODES.M+`)
- `AudioManager.setRingerMode(...)` & `AudioManager.setStreamVolume(...)`

## 5. Testing Strategy
- Unit tests: `SmsCommandProcessorTest` & `HomeViewModelTest` (command matching, empty fallbacks `#`, `@`, `!`, `StateFlow` transitions with Turbine).
- Compose UI tests: `HomeScreenTest` verifying switches and command inputs.
