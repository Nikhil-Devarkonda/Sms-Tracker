# Plan: Feature 006 — Simulator Screen

## Architecture Overview
1. **Pure Domain (`domain/SimulatorSmokeChecker.kt`):**
   - Validates `AppSettings` + `ReadinessSnapshot` and returns per-tab `SmokeTabResult` (`PASS`, `WARN`, `FAIL`, messages).
2. **Shared Real-Action Executors (`broadcast/`):**
   - `SmsActionExecutor.kt`: extracted from `SmsBroadcastReceiver.kt`; supports `simulated: Boolean = false` (appends `"Simulated" to "true"` in `metadataJson`) and `resolveLastKnownLocationPreview(context)`.
   - `SimGuardExecutor.kt`: extracted from `SimStateReceiver.kt`; accepts explicit `SimGuardInput` (`previousStates`, `currentStates`, `activeSubscriptionIds`, `isAirplaneModeOn`, `isDeviceLocked`, `debounceMs`, `updateBaseline`, `recheckProvider`) and `simulated: Boolean = false`.
   - `SimAlarmController.kt`: adds `simulated: Boolean = false` metadata support plus component test helpers (`previewAlarmSoundOnly`, `stopAlarmSoundPreview`, `testFlashlightStrobe`, `testOngoingNotification`, `stopAlarm(..., forceAssumeLocked = false)`).
3. **UI Layer (`ui/simulator/`):**
   - `SimulatorViewModel.kt`: observes `settingsFlow`, `SimAlarmController.isAlarmActive`, and latest 5 SQLite logs; persists `senderPhone` in `SharedPreferences`; manages cancellable countdown jobs; orchestrates SMS confirmation dialog with location preview.
   - `SimulatorScreen.kt`: Material 3 Compose screen matching Guardian theme and `docs/previews/screen7_simulator_preview.html`.
4. **Navigation (`ui/navigation/SmsTrackerNavHost.kt` & `ui/home/HomeScreen.kt`):**
   - Register `Routes.SIMULATOR = "simulator"` and add `simulator_button` to `HomeScreen` TopAppBar.

## Verification Strategy
- JVM unit tests: `SimulatorSmokeCheckerTest.kt` and `SimulatorViewModelTest.kt`.
- Existing receiver/evaluator/viewmodel regression tests via `.\gradlew.bat testDebugUnitTest`.
- Debug APK build via `.\gradlew.bat assembleDebug`.
