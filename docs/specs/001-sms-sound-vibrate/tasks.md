# Tasks: SMS Sound & Vibrate Mode Control

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [x] **T-1:** Define `SoundVibrateSettings` in `AppSettings.kt` and DataStore keys in `DataStoreSettingsRepository.kt`
- [x] **T-2:** Implement pure command evaluation in `SmsCommandProcessor.kt`
- [x] **T-3:** Implement `HomeViewModel.kt` state, toggles, and empty-command fallbacks (`#`, `@`, `!`)
- [x] **T-4:** Implement Compose `HomeScreen.kt` Sound & Vibrate card with permission launchers
- [x] **T-5:** Implement `SmsBroadcastReceiver.kt` `AudioManager` execution using `goAsync()`

## Verification
- [x] `SmsCommandProcessorTest` & `HomeViewModelTest` pass
- [x] `HomeScreenTest` compiles (`compileDebugAndroidTestKotlin`)
- [x] Verified with `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat lintDebug`
