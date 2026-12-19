# Tasks: Physical SIM Card Removal Detection

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [ ] **T-1:** Add `SimTriggerCondition`, `simRemovalEnabled`, `simTriggerCondition`, `simAlarmUri`, `simAlarmName`, `simFlashlightEnabled`, `simSwapSmsEnabled`, `trustedContactNumber`, `trustedSimSubscriptionIds`, `lastTamperLog`, and `simBaselineStates` to `AppSettings`, `SettingsRepository`, `DataStoreSettingsRepository`, and `FakeSettingsRepository`.
- [ ] **T-2:** Implement pure Kotlin `SimRemovalEvaluator` in `domain/` with `SimRemovalEvaluatorTest` covering `SIM_STATE_ABSENT`, signal-loss exclusion, Airplane Mode exclusion, `LOCKED_ONLY`/`UNLOCKED_ONLY`/`BOTH` lock-state filtering, dual-SIM slots, missing baseline, and `evaluateSimSwap` (trusted vs. untrusted `subscriptionId`s).
- [ ] **T-3:** Implement `SimAlarmController` (looping `MediaPlayer` with `AudioAttributes.USAGE_ALARM`, volume-down snap-back to `getStreamMaxVolume` via `VOLUME_CHANGED_ACTION` / `ContentObserver`, `CameraManager.setTorchMode` flashlight strobe, `isAlarmActive: StateFlow<Boolean>`, and persistent `setOngoing(true)` notification with **Stop** button) and `SimStateReceiver` (`goAsync()`, 3s debounce re-check, `AIRPLANE_MODE_ON == 0` guard, `KeyguardManager.isKeyguardLocked` check, `lock_wallpaper.jpg` lock-screen application if present, `lastTamperLog` location capture, `ACTION_STOP_SIM_ALARM` unlock-only stop, `SIM_STATE_ABSENT` baseline persistence, and untrusted-SIM SMS alert to `trustedContactNumber`), and register in `AndroidManifest.xml` with `READ_PHONE_STATE` and `POST_NOTIFICATIONS`.
- [ ] **T-4:** Update `HomeViewModel` and `HomeScreen` to show the top-of-screen **Stop Alarm** banner when `isSimAlarmActive` is `true`, organize `HomeScreen` into 3 tabs (**Audio Alerts**, **Recovery**, **SIM Guard**) with an expandable layman **How it works** section at the end of each tab, expose/toggle `simRemovalEnabled` (with `READ_PHONE_STATE`, `POST_NOTIFICATIONS` on API 33+, and DND policy access guards + baseline & trusted SIM snapshot), **Trigger when** selector, **Alarm sound** picker, **Flashlight Strobe** switch, and **SIM-Swap Trusted Contact SMS** switch + phone input, plus `HomeViewModelTest` and Compose UI tests.

## Verification
- [ ] All acceptance criteria (`AC-1` through `AC-14`) in `spec.md` verified
- [ ] Unit/instrumentation tests pass (`.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, `.\gradlew.bat lintDebug`)
- [ ] No regressions in existing SMS command flows
