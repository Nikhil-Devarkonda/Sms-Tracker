# Tasks: SMS Find My Phone — Location Reply

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [x] **T-1:** Define `FindPhoneSettings` location fields in `AppSettings.kt` and `DataStoreSettingsRepository.kt`
- [x] **T-2:** Implement `SendLocation` matching in `SmsCommandProcessor.kt`
- [x] **T-3:** Implement `HomeViewModel.kt` location toggle and `%` command fallback
- [x] **T-4:** Implement Compose `HomeScreen.kt` location permission launchers
- [x] **T-5:** Implement `SmsBroadcastReceiver.kt` `LocationManager` lookup and SMS reply

## Verification
- [x] `SmsCommandProcessorTest` & `HomeViewModelTest` pass
- [x] `HomeScreenTest` compiles (`compileDebugAndroidTestKotlin`)
- [x] Verified with `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat lintDebug`
