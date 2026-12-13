# Technical Plan: Physical SIM Card Removal Detection

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
Follow Sms-Tracker's clean Kotlin / Jetpack Compose / DataStore architecture:
1. **Pure Domain Layer (`domain/`):** Introduce `SimRemovalEvaluator` (pure Kotlin, zero Android framework imports) that compares previous vs. current per-slot SIM states and checks `isAirplaneModeOn` before emitting a `SimRemovalResult` (detected + affected slot indices).
2. **Data Layer (`data/`):** Extend `AppSettings`, `SettingsRepository`, and `DataStoreSettingsRepository` with `simRemovalEnabled: Boolean` (default `false`) and optional baseline slot state if needed across restarts.
3. **Android Telephony & Broadcast Layer (`broadcast/` / `telephony/`):**
   - Listen for `TelephonyManager.ACTION_SIM_CARD_STATE_CHANGED` (API 29+) and `SubscriptionManager.OnSubscriptionsChangedListener`.
   - Query `TelephonyManager.getSimState()` / `getSimState(slotIndex)` and `Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 0`.
   - Delegate state transition evaluation to `SimRemovalEvaluator`.
4. **UI & ViewModel Layer (`ui/home/`):**
   - Expose `simRemovalEnabled` in `HomeViewModel` (`StateFlow`) and add a toggle card/switch in `HomeScreen.kt` guarded by runtime permission checks.

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/domain/SimRemovalEvaluator.kt` — New pure Kotlin evaluator for SIM state transitions and Airplane Mode filtering.
- `app/src/main/java/com/nikhidev/smstacker/data/AppSettings.kt` — Add `simRemovalEnabled` field.
- `app/src/main/java/com/nikhidev/smstacker/data/SettingsRepository.kt` — Add `setSimRemovalEnabled(enabled: Boolean)`.
- `app/src/main/java/com/nikhidev/smstacker/data/DataStoreSettingsRepository.kt` — Persist `simRemovalEnabled` in DataStore Preferences.
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SimStateReceiver.kt` — `BroadcastReceiver` for `ACTION_SIM_CARD_STATE_CHANGED` (and fallback/subscription listener integration) using `goAsync()` + `Dispatchers.IO`.
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeViewModel.kt` — Manage `simRemovalEnabled` state and updates.
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeScreen.kt` — Add SIM removal detection switch with permission guard.
- `app/src/main/AndroidManifest.xml` — Declare receiver/intent-filter and required permissions.

## 3. Data Models & Storage
- **DataStore Preferences (`DataStoreSettingsRepository`):**
  - `KEY_SIM_REMOVAL_ENABLED = booleanPreferencesKey("sim_removal_enabled")` (default `false`).
- **Domain Model (`SimRemovalEvaluator`):**
  - Input: `previousSlotStates: Map<Int, Int>`, `currentSlotStates: Map<Int, Int>`, `isAirplaneModeOn: Boolean`, `isEnabled: Boolean`.
  - Output: `SimRemovalEvent(removedSlots: List<Int>)` or `null` / `isRemoved: Boolean`.

## 4. Android Permissions & APIs
- **Permissions:**
  - `android.permission.READ_PHONE_STATE` (runtime permission check via `ActivityCompat.checkSelfPermission` before reading subscription/slot state where required).
- **APIs & `Build.VERSION.SDK_INT` Handling:**
  - `TelephonyManager.getSimState()` (API 23+) and `TelephonyManager.getSimState(slotIndex)` (API 26+ / `Build.VERSION_CODES.O`, fallback to `getSimState()` on API 23–25).
  - `TelephonyManager.ACTION_SIM_CARD_STATE_CHANGED` (API 29+ / `Build.VERSION_CODES.Q`).
  - `SubscriptionManager.OnSubscriptionsChangedListener` (API 22+).
  - `Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0)` (API 17+).

## 5. Testing Strategy
- **Unit tests (`app/src/test/`):**
  - `SimRemovalEvaluatorTest`:
    - Transition `SIM_STATE_READY` -> `SIM_STATE_ABSENT` with `isAirplaneModeOn = false` triggers removal.
    - `SIM_STATE_READY` maintained during signal loss (`STATE_OUT_OF_SERVICE`) does not trigger.
    - `SIM_STATE_ABSENT` with `isAirplaneModeOn = true` does not trigger.
    - Dual-SIM per-slot transition identifies the exact removed slot.
    - Disabled feature (`isEnabled = false`) or no prior `SIM_STATE_READY` baseline does not trigger.
  - `HomeViewModelTest`: Verify `simRemovalEnabled` `StateFlow` transitions with `FakeSettingsRepository` and `Turbine`.
- **Instrumentation / UI tests (`app/src/androidTest/`):**
  - Verify SIM removal toggle behavior and permission reset in `HomeScreen` with `createComposeRule()`.
- **Verification commands:**
  - `.\gradlew.bat testDebugUnitTest`
  - `.\gradlew.bat assembleDebug`
  - `.\gradlew.bat lintDebug`
