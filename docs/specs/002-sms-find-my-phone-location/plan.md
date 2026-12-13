# Technical Plan: SMS Find My Phone — Location Reply

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
Use `HomeViewModel` backed by `SettingsRepository` (`DataStoreSettingsRepository`). `HomeScreen` handles `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` (API 29+), and `READ_SMS` runtime permissions via `rememberLauncherForActivityResult`. `SmsBroadcastReceiver` evaluates `FIND_PHONE.command` via `SmsCommandProcessor`, checks permissions, registers a one-shot `LocationListener` on `LocationManager.NETWORK_PROVIDER`, and sends the Google Maps URL via `SmsManager`.

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/domain/SmsCommandProcessor.kt` — `SendLocation` action emission
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.kt` — `LocationManager` + `SmsManager` reply
- `app/src/main/java/com/nikhidev/smstacker/data/AppSettings.kt` & `DataStoreSettingsRepository.kt` — `find_phone_command`, `location_enabled`
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeViewModel.kt` & `HomeScreen.kt` — UI & permission flow
- `app/src/main/AndroidManifest.xml` — `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`, `SEND_SMS`, `RECEIVE_SMS`, `READ_SMS`

## 3. Data Models & Storage
Jetpack DataStore Preferences (`settings_prefs`): `find_phone_command` (default `sms#find_phone`), `location_enabled` (default `false`).

## 4. Android Permissions & APIs
- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` (`Build.VERSION_CODES.Q`+)
- `SEND_SMS`, `READ_SMS`, `RECEIVE_SMS`
- `LocationManager.NETWORK_PROVIDER` + `SmsManager`

## 5. Testing Strategy
- Unit tests: `SmsCommandProcessorTest` & `HomeViewModelTest` (`find_phone_command` persistence and `%` fallback).
- Compose UI tests: `HomeScreenTest` verifying Find My Phone switch and command input.
