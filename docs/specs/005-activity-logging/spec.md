# Feature: Activity Logging Screen

## 1. Overview
- **Goal:** Record a complete, structured, on-device audit trail of app activity — feature toggles, saved command/contact changes, command-relevant incoming SMS, outgoing SMS replies/alerts, triggered actions, SIM Guard evaluations, and alarm lifecycle events — and present them in a clear, searchable, filterable Guardian-styled **Activity Logs** screen.
- **Status:** Implemented

## 2. User Stories
- As a device owner, I want to see when any protection feature was enabled, disabled, or reconfigured (including `old → new` trigger command and trusted contact values), so that I can verify my phone's security setup history.
- As a device owner, I want to inspect who sent command-relevant SMS messages, exactly what was received, whether a feature triggered or was skipped, and what SMS reply was sent back (e.g., GPS link or SIM-swap alert), so that I have full visibility into remote activity.
- As a device owner, I want to see why a SIM Guard or SMS action fired or was suppressed (e.g., debounce return, Airplane Mode, lock-state mismatch, missing permission, missing wallpaper file), so that I can diagnose issues quickly.
- As a device owner, I want to search, filter by category/severity, expand any entry for full structured details, and clear all logs when needed, without cluttering the database with everyday personal chats.

## 3. Functional Requirements

### Navigation & Entry Points
- [ ] **FR-1:** Add a dedicated `Routes.LOGS` Compose destination (`LogsScreen`) opened from an Activity Logs icon button (`Icons.AutoMirrored.Filled.FactCheck`) in `HomeScreen`'s `TopAppBar` (next to the About icon button). No PIN/biometric gate is required on `LogsScreen`.
- [ ] **FR-1a (Theme Toggle):** Provide a persisted Dark / Light mode toggle button (`Icons.Default.LightMode` / `Icons.Default.DarkMode`) in both `HomeScreen` and `LogsScreen` `TopAppBar`s, backed by `AppSettings.darkMode` in DataStore (`null` follows system theme).
- [ ] **FR-2:** Keep the existing `lastTamperLog` summary card on the **SIM Guard** tab of `HomeScreen` and add a **"View all in Activity Logs"** action link that navigates to `Routes.LOGS`.

### Event Logging Scope
- [ ] **FR-3 (Settings & Config Changes):** Log every persisted configuration change with `oldValue` → `newValue` and `triggerSource = "USER_IN_APP"`:
  - Audio Alert toggles (`silentEnabled`, `volumeEnabled`, `vibrateEnabled`)
  - Recovery toggles (`locationEnabled`, `wallpaperEnabled`)
  - SIM Guard toggles (`simRemovalEnabled`, `simFlashlightEnabled`, `simSwapSmsEnabled`)
  - SIM Guard trigger condition (`LOCKED_ONLY`, `UNLOCKED_ONLY`, `BOTH`)
  - SIM Guard alarm sound selection or reset to System Default (`alarmName`, URI presence)
  - Sound commands (Silent, Max Volume, Vibrate), Find Phone command, and Trusted Contact number — logged **only when saved via an explicit Save button** (not per keystroke)
  - Lock-screen wallpaper message updates and wallpaper image generation success/failure (`WallpaperViewModel`)
- [ ] **FR-4 (Explicit Save Buttons for Text Inputs):** Replace immediate per-keystroke persistence on `HomeScreen` text fields (Silent command, Max Volume command, Vibrate command, Find Phone command, Trusted Contact number) with local draft state and an explicit **Save** button per field:
  - Button is enabled only when the draft differs from the saved value (and valid — command fields must be non-empty; Trusted Contact may be cleared/blank to remove).
  - Pressing **Save** persists the change to DataStore and records a `SETTINGS` log entry with `oldValue → newValue`.
- [ ] **FR-5 (Incoming SMS Scope):** In `SmsBroadcastReceiver`, evaluate every incoming SMS via `SmsCommandProcessor.evaluateDetailed(message, settings)`:
  - **Skip** logging any unmatched SMS (both short and long personal messages) — never store non-command messages.
  - **Log** only incoming SMS that match a configured command (even if the feature toggle is OFF) as `SMS_IN`, capturing sender (`displayOriginatingAddress`), exact message body, character length, PDU timestamp, and match outcome (`MATCHED` or `DISABLED_SKIP`).
- [ ] **FR-6 (Outgoing SMS):** Log every outgoing SMS attempt in `SmsBroadcastReceiver` (Find Phone GPS reply) and `SimStateReceiver` (SIM-Swap trusted contact alert) as `SMS_OUT`, capturing recipient phone number, exact message body sent, `triggerSource`, and outcome (`SENT`, `FAILED_PERMISSION`, or `FAILED_ERROR` with error detail).
- [ ] **FR-7 (Feature Trigger Executions):** Log every executed or failed feature action as `TRIGGER`, including trigger source (`SMS`, `SIM_REMOVAL`, `SIM_SWAP`, `USER_IN_APP`, `NOTIFICATION`), action type, and outcome:
  - `SetRingerSilent` (success or `FAILED_PERMISSION` when DND policy access is missing)
  - `SetRingerMaxVolume` (success)
  - `SetRingerVibrate` (success)
  - `SendLocation` (provider used + coordinates on success, or `FAILED_PERMISSION` / `FAILED_NO_PROVIDER`)
  - `SetLockWallpaper` (success with source trigger, or `FAILED_MISSING_FILE` / `FAILED_ERROR`)
  - `AlarmStarted` (alarm name/URI fallback note, flashlight strobe state, notification posted or `POST_NOTIFICATIONS` missing)
  - `AlarmStopped` (source: `NOTIFICATION` or `IN_APP`)
  - `AlarmStopBlocked` (attempted while phone was locked)
  - `AlarmVolumeSnapBack` (logged **once per alarm session**, even if volume-down is pressed repeatedly)
- [ ] **FR-8 (SIM Guard Evaluations):** Log SIM state transitions in `SimStateReceiver` as `SIM_GUARD`:
  - `SIM_REMOVED_CONFIRMED` (removed slot indices, lock state, Airplane Mode state, location text, wallpaper status)
  - `SIM_REMOVAL_SUPPRESSED` (reason: `DEBOUNCE_RETURNED`, `AIRPLANE_MODE`, `LOCK_STATE_MISMATCH`, `FEATURE_DISABLED`, `NO_BASELINE`)
  - `SIM_SWAP_DETECTED` (active vs. trusted `subscriptionId`s)
  - `SIM_TRUSTED_READY` (slot returned to `SIM_STATE_READY` with trusted SIM — no alert)
  - `SIM_REARMED` (baseline transitioned from absent back to ready)

### Local Persistence & Retention
- [ ] **FR-9 (SQLite Storage):** Persist logs locally in an Android `SQLiteOpenHelper` database (`activity_logs.db`) with **zero new Gradle dependencies**, indexed by `timestamp_ms DESC`, `category`, and `severity`.
- [ ] **FR-10 (Retention Policy):** Automatically prune logs on write using a pure-Kotlin retention policy:
  - Delete entries older than **90 days**.
  - If more than **5,000 entries** remain, delete the oldest entries so at most 5,000 rows are stored.
- [ ] **FR-11 (Reactive Updates):** Expose a reactive `Flow<List<ActivityLogEntry>>` from `ActivityLogRepository` so `LogsScreen` updates automatically whenever a receiver, alarm controller, or ViewModel writes a new log entry.

### Logs Screen UI & Interactions
- [ ] **FR-12 (Header & Actions):** Show a Guardian-styled `TopAppBar` with Back navigation, **"Activity Logs"** title, and a **Clear All** trash icon action (disabled when empty). No export/share or privacy masking toggle.
- [ ] **FR-13 (KPI Summary Strip):** Display a compact 4-stat summary strip showing counts for **Total**, **Triggers**, **SMS**, and **Alerts** (computed over the stored logs).
- [ ] **FR-14 (Search & Filtering):** Provide:
  - A live search bar matching title, summary, phone number, message text, `oldValue`, `newValue`, `triggerSource`, and `outcome`.
  - Horizontal **Category** filter chips: `All`, `Triggers`, `SIM Guard`, `SMS In`, `SMS Out`, `Settings`.
  - Compact **Severity** filter chips: `All`, `Alert`, `Warning`, `Info`.
- [ ] **FR-15 (Date-Grouped Expandable Timeline):** Group entries under date headers (`Today`, `Yesterday`, or `MMM dd, yyyy`) with per-day entry counts. Render each entry as a timeline card with:
  - Category/severity color-coded rail dot and icon.
  - Collapsed view: concise title, severity badge, timestamp, one-line summary, trigger-source pill, and outcome pill.
  - Tap-to-expand detail panel (`AnimatedVisibility`): full phone number (`From`/`To`), full received/sent text in a monospace block, `old → new` diff row (when present), trigger type & outcome reason, device state context, structured metadata rows (e.g., coordinates, slot/sub IDs, provider, alarm sound), and full millisecond timestamp.
- [ ] **FR-16 (Clear All Confirmation & Empty States):**
  - Tapping **Clear All** opens a confirmation dialog stating the exact number of log entries to be permanently deleted, with **Cancel** and destructive **Delete All** actions.
  - Show a dedicated empty state when no logs exist, and a filtered-empty state with a **"Reset Filters"** button when search/filters return no matches.

## 4. Non-Functional Requirements
- **Zero New Runtime Dependencies:** Production uses built-in Android `SQLiteOpenHelper`, Kotlin Coroutines/Flow, and Jetpack Compose Material 3 (no Room/KSP/Gson/Serialization). Test-only **Robolectric** (`testImplementation`) is used for headless JVM integration testing.
- **Crash & ANR Hardening:** Guard external intent launchers (`dndSettingsLauncher`, `ringtonePickerLauncher`, `audioDocumentLauncher`) with `runCatching`, run `SimAlarmController.startAlarm(...)` on `Dispatchers.IO`, guard `locationManager.requestLocationUpdates(...)` with `try/catch` + error logging, guard `BitmapFactory.decodeFile(...)` against `OutOfMemoryError`, and use atomic `revision.update { it + 1L }` in `SqliteActivityLogRepository`.
- **BroadcastReceiver Safety:** All log writes from `SmsBroadcastReceiver` and `SimStateReceiver` run on `Dispatchers.IO` inside the existing `goAsync()` coroutine and must never crash or prevent the primary action (ringer change, alarm, wallpaper, SMS reply) if a DB write fails.
- **Privacy & Backup:** Exclude `activity_logs.db` (and its `-wal`/`-shm`/`-journal` files) from Android Auto Backup in `backup_rules.xml` and `data_extraction_rules.xml` since logs can contain phone numbers, GPS coordinates, and command strings.
- **Performance:** Query/filter efficiently with SQLite indexes; run database reads/writes off the main thread (`Dispatchers.IO`); keep `LazyColumn` items keyed by `entry.id` for smooth scrolling up to 5,000 entries.
- **API-Level Safety:** Maintain `minSdk 23`, `targetSdk 35`, `compileSdk 35`. Guard API 22+/29+ `SmsMessage` / `SubscriptionManager` metadata fields gracefully when unavailable.

## 5. Edge Cases & Constraints
- **Unmatched SMS (short or long personal messages):** Must NOT be written to `activity_logs.db` and must NOT appear on `LogsScreen` — only exact matches to configured commands (`MATCHED` or `DISABLED_SKIP`) are logged.
- **Rapid volume-down presses during ringing alarm:** `SimAlarmController` logs `AlarmVolumeSnapBack` only once per alarm session; the flag resets when the next alarm session starts.
- **Typing in command/contact fields without tapping Save:** No intermediate keystrokes are written to DataStore or logged. Leaving the screen without saving discards the unsaved draft.
- **Missing permissions or wallpaper file:** Failed actions still log with `WARNING` or `ALERT` severity and an explicit `outcome` (`FAILED_PERMISSION`, `FAILED_MISSING_FILE`, `FAILED_NO_PROVIDER`).
- **Database write failure:** Wrap repository `log(...)` calls defensively (`runCatching`) and fall back to Android `Log.e` so core security actions still execute.
- **Empty or corrupt metadata JSON:** UI parser skips malformed metadata cleanly without crashing the Logs screen.
- **No `READ_CONTACTS` permission:** Phone numbers are displayed directly as received/configured without adding a contacts permission.
- **Unmodified existing behavior:** `SmsCommandProcessor.evaluate(message, settings)` keeps its exact existing signature and return value for backward compatibility.

## 6. Acceptance Criteria
- [ ] **AC-1:** Given the user is on `HomeScreen`, tapping the Logs icon button in the `TopAppBar` or the **"View all in Activity Logs"** link on the SIM Guard tab navigates to `LogsScreen` without requiring a lock screen/biometric prompt.
- [ ] **AC-2:** Given the user toggles any protection switch (Silent, Max Volume, Vibrate, Location, Wallpaper, SIM Removal, Flashlight Strobe, SIM-Swap SMS), changes `SimTriggerCondition`, changes/resets Alarm Sound, or saves a wallpaper message, a `SETTINGS` log entry is persisted with `oldValue` and `newValue` and appears immediately on `LogsScreen`.
- [ ] **AC-3:** Given the user types into a command field or trusted contact field on `HomeScreen`, nothing is persisted or logged until the user taps the explicit **Save** button; empty command drafts cannot be saved.
- [ ] **AC-4:** Given an incoming SMS that does not match any configured command arrives (regardless of length, e.g., `"where r u"` or a long chat), no `SMS_IN` log entry is created; given an incoming SMS that matches a configured command arrives, an `SMS_IN` entry is recorded with sender, exact body, length, and match outcome (`MATCHED` or `DISABLED_SKIP`).
- [ ] **AC-5:** Given a matched SMS triggers Silent/Volume/Vibrate/Location/Wallpaper, both the `TRIGGER` execution (including failure outcomes like missing DND, missing location permission, or missing wallpaper file) and any `SMS_OUT` reply (recipient, GPS Maps URL, send status) are logged.
- [ ] **AC-6:** Given a SIM state event occurs, `SimStateReceiver` logs the exact evaluation outcome (`SIM_REMOVED_CONFIRMED`, `SIM_REMOVAL_SUPPRESSED` with reason, `SIM_SWAP_DETECTED`, `SIM_TRUSTED_READY`, or `SIM_REARMED`) plus any `SMS_OUT` SIM-swap alert sent to `trustedContactNumber`.
- [ ] **AC-7:** Given the SIM removal alarm rings and volume-down is pressed multiple times in one session, `AlarmVolumeSnapBack` is logged exactly once for that session; starting a new alarm session allows logging it once again.
- [ ] **AC-8:** Given entries older than 90 days or more than 5,000 entries exist when a new entry is inserted, `ActivityLogRetentionPolicy` prunes stale/excess rows so only entries within 90 days and at most 5,000 rows remain.
- [ ] **AC-9:** Given logs exist across multiple days and categories, `LogsScreen` groups them under `Today` / `Yesterday` / `MMM dd, yyyy` headers, shows accurate KPI counts, filters accurately by search query, Category chip, and Severity chip, and expands/collapses detailed structured metadata on tap.
- [ ] **AC-10:** Given the user taps **Clear All** on `LogsScreen` and confirms in the dialog, all entries are deleted from `activity_logs.db` and the empty state is shown; canceling keeps all logs intact.
- [ ] **AC-11:** `activity_logs.db` (and SQLite sidecar files) are excluded from Android Auto Backup in `backup_rules.xml` and `data_extraction_rules.xml`.
- [ ] **AC-12:** `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat lintDebug` all pass with zero regressions.
