# Technical Plan: Physical SIM Card Removal Detection

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
Follow Sms-Tracker's Kotlin / Jetpack Compose / DataStore architecture:
1. **Pure Domain Layer (`domain/`):**
   - `SimRemovalEvaluator`: pure Kotlin object/class (zero Android framework imports) with `evaluate(...)` for removal transitions and `evaluateSimSwap(trustedSubscriptionIds, activeSubscriptionIds, isSwapAlertEnabled)` for detecting untrusted SIM insertion.
   - Only slots that transitioned from `SIM_STATE_READY` (5) to `SIM_STATE_ABSENT` (1) while `isEnabled == true`, `isAirplaneModeOn == false`, and `triggerCondition` matches `isDeviceLocked` count as genuine removals.
2. **Data Layer (`data/`):**
   - Add `enum class SimTriggerCondition { LOCKED_ONLY, UNLOCKED_ONLY, BOTH }` in `AppSettings.kt`.
   - Extend `AppSettings`, `SettingsRepository`, and `DataStoreSettingsRepository` with `simRemovalEnabled: Boolean = false`, `simTriggerCondition: SimTriggerCondition = SimTriggerCondition.LOCKED_ONLY`, `simAlarmUri: String? = null`, `simAlarmName: String = "System Default"`, `simFlashlightEnabled: Boolean = true`, `simSwapSmsEnabled: Boolean = false`, `trustedContactNumber: String = ""`, `trustedSimSubscriptionIds: Set<Int> = emptySet()`, `lastTamperLog: String = ""`, and `simBaselineStates: Map<Int, Int>` so baseline `SIM_STATE_READY` slots survive process death.
3. **Broadcast & Telephony Layer (`broadcast/`):**
   - `SimStateReceiver : BroadcastReceiver()` registered in `AndroidManifest.xml` for `android.telephony.action.SIM_CARD_STATE_CHANGED` (API 29+) and `android.intent.action.SIM_STATE_CHANGED` (API 23–28).
   - Inside `onReceive`, use `goAsync()` + `CoroutineScope(SupervisorJob() + Dispatchers.IO)`:
     1. Read `settingsFlow.first()`. If `!settings.simRemovalEnabled`, update baseline and finish.
     2. Read current per-slot states, `Settings.Global.AIRPLANE_MODE_ON == 0`, and `KeyguardManager.isKeyguardLocked`.
     3. Evaluate via `SimRemovalEvaluator`. If removal candidate detected, `delay(3000L)` (debounce) and re-read slot states, Airplane Mode flag, and lock state.
     4. If still confirmed: persist updated baseline (`SIM_STATE_ABSENT` so it will not retrigger until a SIM returns to `SIM_STATE_READY`), capture last-known/fresh location + timestamp into `lastTamperLog`, apply `File(context.filesDir, "lock_wallpaper.jpg")` if it exists, set ringer/alarm volume to max (guarding DND policy access for `RINGER_MODE_NORMAL`), and start `SimAlarmController` to play `settings.simAlarmUri` (via `MediaPlayer` with `AudioAttributes.USAGE_ALARM`, falling back to `RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)` or `TYPE_RINGTONE`), enforce max volume on any `VOLUME_CHANGED_ACTION` / `Settings.System` `ContentObserver` drop, blink the rear flashlight via `CameraManager.setTorchMode` (if `simFlashlightEnabled`), and post a persistent notification (`setOngoing(true)`) with a **Stop** action (`ACTION_STOP_SIM_ALARM`).
     5. When `ACTION_STOP_SIM_ALARM` is received: check `KeyguardManager.isKeyguardLocked`. If `true`, ignore stop (optionally toast `"Unlock phone to stop alarm"`). If `false`, stop `SimAlarmController` playback, stop the flashlight strobe, unregister the volume observer, and cancel the notification.
     6. When a slot transitions to `SIM_STATE_READY` and `simSwapSmsEnabled` is `true`: check `SubscriptionManager.activeSubscriptionInfoList` against `trustedSimSubscriptionIds` via `SimRemovalEvaluator.evaluateSimSwap`. If an untrusted `subscriptionId` is present and `trustedContactNumber` is non-blank, send an SMS via `SmsManager` with current/last location.
4. **UI & ViewModel Layer (`ui/home/`):**
   - Expose `simRemovalEnabled`, `simTriggerCondition`, and `simAlarmName` in `HomeViewModel` (`StateFlow`) with `setSimRemovalEnabled`, `setSimTriggerCondition`, and `setSimAlarm`.
   - Add a SIM Removal Detection card in `HomeScreen.kt` containing:
     - Enable/disable `Switch` guarded by `READ_PHONE_STATE` and DND policy access (snapshotting baseline slot states when enabled).
     - **"Trigger when"** segmented/chip selector (`Locked only`, `Unlocked only`, `Both`).
     - **"Alarm sound"** row showing the selected alarm name (`System Default` by default) with actions to pick from **System Alarms** (`RingtoneManager.ACTION_RINGTONE_PICKER`), **Device / Gallery** (`ActivityResultContracts.OpenDocument("audio/*")` + `takePersistableUriPermission`), or **Reset to Default**.
     - **Flashlight Strobe** toggle (`simFlashlightEnabled`).
     - **SIM-Swap Trusted Contact SMS** toggle (`simSwapSmsEnabled`, guarded by `SEND_SMS` + location permissions) and **Trusted Contact Number** input field.
     - Expandable **"How it works"** section with layman bullets + OS lock-screen hardening tip.
     - Expandable **"How it works"** section with plain-English bullets explaining physical tray detection, signal-loss & Airplane Mode exclusions, 3-second debounce, lock-screen wallpaper + alarm action, and OEM Settings/tray caveats.

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/domain/SimRemovalEvaluator.kt` — Pure Kotlin SIM state transition + lock-state evaluator.
- `app/src/main/java/com/nikhidev/smstacker/data/AppSettings.kt` — Add `SimTriggerCondition`, `simRemovalEnabled`, `simTriggerCondition`, and `simBaselineStates`.
- `app/src/main/java/com/nikhidev/smstacker/data/SettingsRepository.kt` — Add `setSimRemovalEnabled`, `setSimTriggerCondition`, and `setSimBaselineStates`.
- `app/src/main/java/com/nikhidev/smstacker/data/DataStoreSettingsRepository.kt` — Persist `sim_removal_enabled`, `sim_trigger_condition`, and `sim_baseline_states` in DataStore Preferences.
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SimStateReceiver.kt` — Manifest-registered receiver with 3s debounce, `KeyguardManager` check, wallpaper application, `SimAlarmController` trigger, and `ACTION_STOP_SIM_ALARM` unlock-guarded handler.
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SimAlarmController.kt` — Manages looping `MediaPlayer` (`AudioAttributes.USAGE_ALARM`) playback, volume-down snap-back (`VOLUME_CHANGED_ACTION` / `Settings.System` `ContentObserver` forcing `STREAM_ALARM` and DND-guarded `STREAM_RING` back to `getStreamMaxVolume`), exposes `isAlarmActive: StateFlow<Boolean>`, and posts/cancels the persistent notification (`setOngoing(true)` with **Stop** `PendingIntent`).
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeViewModel.kt` — Expose and update `simRemovalEnabled`, `simTriggerCondition`, `simAlarmName`, baseline snapshot, and `isSimAlarmActive` + `stopSimAlarm()`.
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeScreen.kt` — Add top-of-screen **"Stop Alarm"** alert banner when `isSimAlarmActive` is `true`, organize Home sections into a 3-tab Material 3 `PrimaryTabRow`/`TabRow` (**Audio Alerts**, **Recovery**, **SIM Guard**) with an expandable layman **How it works** section at the end of each tab, and host the SIM Removal card (switch, **Trigger when** selector, **Alarm sound** picker, **Flashlight Strobe**, and **SIM-Swap Trusted Contact SMS**) in the **SIM Guard** tab.
- `app/src/main/AndroidManifest.xml` — Add `READ_PHONE_STATE` permission and `<receiver android:name=".broadcast.SimStateReceiver">`.

## 3. Data Models & Storage
- **DataStore Preferences (`DataStoreSettingsRepository`):**
  - `KEY_SIM_REMOVAL_ENABLED = booleanPreferencesKey("sim_removal_enabled")` (default `false`).
  - `KEY_SIM_TRIGGER_CONDITION = stringPreferencesKey("sim_trigger_condition")` (default `SimTriggerCondition.LOCKED_ONLY.name`).
  - `KEY_SIM_ALARM_URI = stringPreferencesKey("sim_alarm_uri")` (nullable; absent = System Default).
  - `KEY_SIM_ALARM_NAME = stringPreferencesKey("sim_alarm_name")` (default `"System Default"`).
  - `KEY_SIM_BASELINE_STATES = stringPreferencesKey("sim_baseline_states")` (encoded `"slot:state,..."`, default `""`).
- **Domain Model (`SimRemovalEvaluator`):**
  - Constants matching `TelephonyManager.SIM_STATE_ABSENT` (`1`) and `TelephonyManager.SIM_STATE_READY` (`5`) so unit tests run on JVM without Android framework classes.

## 4. Android Permissions & APIs
- **Permissions (`AndroidManifest.xml`):**
  - `android.permission.READ_PHONE_STATE` (runtime permission).
  - `android.permission.POST_NOTIFICATIONS` (runtime permission on API 33+ `Build.VERSION_CODES.TIRAMISU`).
  - Existing `ACCESS_NOTIFICATION_POLICY` (special DND access) and `SET_WALLPAPER` (normal permission).
- **APIs & `Build.VERSION_CODES` Handling:**
  - `TelephonyManager.getSimState()` (API 23+) / `TelephonyManager.getSimState(slotIndex)` (API 26+ `Build.VERSION_CODES.O`) + `TelephonyManager.activeModemCount` (API 30+) / `phoneCount` (API 23–29).
  - `TelephonyManager.ACTION_SIM_CARD_STATE_CHANGED` (API 29+ `Build.VERSION_CODES.Q`); `"android.intent.action.SIM_STATE_CHANGED"` (API 23–28).
  - `KeyguardManager.isKeyguardLocked` (API 16+).
  - `WallpaperManager.FLAG_LOCK` (API 24+ `Build.VERSION_CODES.N`).
  - `Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0)`.

## 5. Testing Strategy
- **Unit tests (`app/src/test/`):**
  - `SimRemovalEvaluatorTest`:
    - `READY` -> `ABSENT` with `isAirplaneModeOn = false` and matching `triggerCondition` returns `isRemoved = true`.
    - `LOCKED_ONLY`, `UNLOCKED_ONLY`, and `BOTH` combinations against `isDeviceLocked = true/false`.
    - `READY` retained during signal loss returns `isRemoved = false`.
    - `ABSENT` with `isAirplaneModeOn = true` returns `isRemoved = false`.
    - Dual-SIM slot transition identifies the exact removed slot(s).
    - Disabled feature (`isEnabled = false`) or no prior `READY` baseline returns `isRemoved = false`.
  - `HomeViewModelTest`: Verify `simRemovalEnabled` and `simTriggerCondition` `StateFlow` transitions with `FakeSettingsRepository` and `Turbine`.
- **Instrumentation / UI tests (`app/src/androidTest/`):**
  - Verify SIM removal switch, **Trigger when** selector, expandable **How it works** section, and permission reset behavior in `HomeScreen` with `createComposeRule()`.
- **Verification commands:**
  - `.\gradlew.bat testDebugUnitTest`
  - `.\gradlew.bat assembleDebug`
  - `.\gradlew.bat lintDebug`
