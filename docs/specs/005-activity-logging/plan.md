# Technical Plan: Activity Logging Screen

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
Introduce a lightweight, zero-dependency, SQLite-backed activity logging subsystem that plugs cleanly into the existing SDD / Compose / Coroutines architecture:

- **Domain (`domain/`):** Pure Kotlin types and helpers with no Android dependencies (fully JVM-testable):
  - `ActivityLogRetentionPolicy`: enforces max 5,000 rows / 90-day cutoff.
  - `ActivityLogFilter`: pure search + category + severity filtering, KPI calculation, and date-group bucketing (`Today` / `Yesterday` / `MMM dd, yyyy`).
  - `SmsCommandProcessor.evaluateDetailed(...)`: extends existing evaluation to distinguish `MATCHED`, `DISABLED_SKIP`, `UNMATCHED`, and `TOO_LONG` while keeping `evaluate(...)` backward-compatible. Only `MATCHED` and `DISABLED_SKIP` are logged.
- **Data (`data/`):**
  - `ActivityLogModels.kt`: `LogCategory`, `LogSeverity`, `ActivityLogEntry`.
  - `ActivityLogRepository.kt`: clean interface (`logsFlow`, `log(...)`, `clearAll()`, `count()`).
  - `ActivityLogDbHelper.kt`: built-in `SQLiteOpenHelper` (`activity_logs.db`, schema v1, indexed on `timestamp_ms DESC`, `category`, `severity`).
  - `SqliteActivityLogRepository.kt`: thread-safe process singleton implementing `ActivityLogRepository` on `Dispatchers.IO`, running retention pruning on insert, and emitting reactive updates via a `MutableSharedFlow` / `StateFlow` reload signal.
  - `ActivityLogMetadata.kt`: minimal, zero-dependency helper to serialize/parse flat `Map<String, String>` JSON metadata via `org.json.JSONObject` (built into Android SDK; pure-Kotlin fallback not needed if tests pass raw JSON strings or use a tiny pure helper).
- **Instrumentation:**
  - `HomeViewModel` & `WallpaperViewModel` accept optional `ActivityLogRepository` (defaulting to a no-op stub in tests or explicit `FakeActivityLogRepository` in tests) to log setting toggles, alarm sound changes, trigger condition changes, explicit **Save** command/contact changes, and wallpaper message/render outcomes.
  - `SmsBroadcastReceiver` logs incoming **matched** command SMS (`MATCHED` or `DISABLED_SKIP` only — never unmatched/personal SMS), every action execution/failure, and outgoing GPS SMS.
  - `SimStateReceiver` logs every SIM evaluation outcome, debounce suppression, SIM-swap detection, wallpaper apply result, location capture, and outgoing SIM-swap SMS.
  - `SimAlarmController` logs alarm start, stop (Notification vs. In-App), blocked stop while locked, missing `POST_NOTIFICATIONS`, and **one** `AlarmVolumeSnapBack` per alarm session.
- **UI (`ui/logs/` & `ui/home/`):**
  - `LogsViewModel` + `LogsScreen` following the Guardian dark/light aesthetic (`Color.kt` / `Theme.kt`) with KPI summary strip, search bar, category chips, severity chips, date-grouped timeline, expandable detail cards, Clear All confirmation dialog, and empty/filtered-empty states.
  - `HomeScreen` gains an Activity Logs icon button (`Icons.Default.FactCheck`) in `TopAppBar`, a `"View all in Activity Logs"` link inside the SIM Guard `lastTamperLog` card, and explicit **Save** buttons for the 5 text fields (3 sound commands, Find Phone command, Trusted Contact number).
  - `SmsTrackerNavHost` adds `Routes.LOGS` and shares the singleton `SqliteActivityLogRepository.getInstance(context)`.

## 2. Affected Files & Modules

### New Files
- `app/src/main/java/com/nikhidev/smstacker/data/ActivityLogModels.kt` — `LogCategory`, `LogSeverity`, `ActivityLogEntry`.
- `app/src/main/java/com/nikhidev/smstacker/data/ActivityLogRepository.kt` — Repository interface (+ `NoOpActivityLogRepository`).
- `app/src/main/java/com/nikhidev/smstacker/data/ActivityLogDbHelper.kt` — `SQLiteOpenHelper` schema, columns, and indexes.
- `app/src/main/java/com/nikhidev/smstacker/data/SqliteActivityLogRepository.kt` — Concrete SQLite repository singleton with `Dispatchers.IO`, pruning, and reactive `Flow`.
- `app/src/main/java/com/nikhidev/smstacker/domain/ActivityLogRetentionPolicy.kt` — Pure Kotlin 5,000-entry / 90-day cutoff rules.
- `app/src/main/java/com/nikhidev/smstacker/domain/ActivityLogFilter.kt` — Pure Kotlin search, category/severity filter, KPI summary, and date grouping.
- `app/src/main/java/com/nikhidev/smstacker/ui/logs/LogsViewModel.kt` — `StateFlow<LogsUiState>` combining repository flow with search/category/severity state, plus `clearAllLogs()`.
- `app/src/main/java/com/nikhidev/smstacker/ui/logs/LogsScreen.kt` — Guardian-styled Activity Logs Compose screen + previews.
- `app/src/test/java/com/nikhidev/smstacker/data/FakeActivityLogRepository.kt` — In-memory fake for JVM unit tests.
- `app/src/test/java/com/nikhidev/smstacker/domain/ActivityLogRetentionPolicyTest.kt` — Unit tests for 5,000-row and 90-day pruning logic.
- `app/src/test/java/com/nikhidev/smstacker/domain/ActivityLogFilterTest.kt` — Unit tests for search, category/severity filters, KPI counts, and date grouping.
- `app/src/test/java/com/nikhidev/smstacker/ui/logs/LogsViewModelTest.kt` — Coroutine/Turbine unit tests for `LogsViewModel`.
- `app/src/test/java/com/nikhidev/smstacker/data/SqliteActivityLogRepositoryTest.kt` — Robolectric integration tests for real SQLite CRUD, 90-day cutoff, 5,000-row cap, Clear All, and metadata codec.
- `app/src/test/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiverIntegrationTest.kt` — Robolectric integration tests for DataStore `darkMode`, real SMS PDU parsing, personal-SMS exclusion, `DISABLED_SKIP`, and `ACTION_VOLUME_MAX`.
- `app/src/test/java/com/nikhidev/smstacker/broadcast/SimAlarmControllerIntegrationTest.kt` — Robolectric integration tests for locked-stop blocking and unlocked-stop logging.
- `app/src/androidTest/java/com/nikhidev/smstacker/ui/LogsScreenTest.kt` — Compose UI tests for filtering, search, card expansion, and Clear All dialog.
- `docs/previews/screen6_logs_preview.html` — Interactive HTML preview in Guardian dark/light mode.

### Modified Files
- `app/src/main/java/com/nikhidev/smstacker/domain/SmsCommandProcessor.kt` — Add `evaluateDetailed(...)` returning `SmsEvaluationResult` (keep `evaluate(...)` unchanged).
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.kt` — Record `SMS_IN`, `TRIGGER`, and `SMS_OUT` entries defensively on `Dispatchers.IO`.
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SimStateReceiver.kt` — Record `SIM_GUARD`, `TRIGGER`, and `SMS_OUT` entries defensively.
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SimAlarmController.kt` — Record `ALARM_STARTED`, `ALARM_STOPPED`, `ALARM_STOP_BLOCKED`, missing notification permission, and once-per-session `ALARM_VOLUME_SNAPBACK`.
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeViewModel.kt` — Inject `ActivityLogRepository`; log toggles, condition/alarm changes, Save-only command/contact edits (`old → new`), and alarm stop attempts.
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeScreen.kt` — Add TopAppBar Logs button, SIM Guard `"View all in Activity Logs"` link, and explicit **Save** buttons for the 5 text fields.
- `app/src/main/java/com/nikhidev/smstacker/ui/wallpaper/WallpaperViewModel.kt` — Inject `ActivityLogRepository`; log wallpaper message updates and generation success/failure.
- `app/src/main/java/com/nikhidev/smstacker/ui/navigation/SmsTrackerNavHost.kt` — Add `Routes.LOGS` and pass `SqliteActivityLogRepository.getInstance(context)`.
- `app/src/main/res/xml/backup_rules.xml` & `app/src/main/res/xml/data_extraction_rules.xml` — Exclude `activity_logs.db` (+ `-wal`, `-shm`, `-journal`).
- `app/src/test/java/com/nikhidev/smstacker/domain/SmsCommandProcessorTest.kt` — Add tests for `evaluateDetailed(...)`.
- `app/src/test/java/com/nikhidev/smstacker/ui/home/HomeViewModelTest.kt` — Assert expected `SETTINGS` log entries on toggles & saves.
- `app/src/androidTest/java/com/nikhidev/smstacker/ui/HomeScreenTest.kt` — Update for explicit Save button interaction and Logs button navigation.

## 3. Data Models & Storage

```sql
CREATE TABLE activity_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    timestamp_ms INTEGER NOT NULL,
    category TEXT NOT NULL,          -- SETTINGS | SMS_IN | SMS_OUT | TRIGGER | SIM_GUARD
    severity TEXT NOT NULL,          -- INFO | WARNING | ALERT
    event_type TEXT NOT NULL,        -- e.g. SETTING_TOGGLED, SMS_RECEIVED_MATCHED, SIM_REMOVED_CONFIRMED
    title TEXT NOT NULL,
    summary TEXT NOT NULL,
    trigger_source TEXT,             -- SMS | SIM_REMOVAL | SIM_SWAP | USER_IN_APP | NOTIFICATION | SYSTEM
    phone_number TEXT,               -- Sender (SMS_IN) or Recipient (SMS_OUT)
    message_text TEXT,               -- Received/sent SMS body or wallpaper message
    old_value TEXT,                  -- Previous config value
    new_value TEXT,                  -- New config value
    outcome TEXT,                    -- SUCCESS | SKIPPED_DISABLED | FAILED_PERMISSION | ...
    device_context TEXT,             -- e.g. "Locked · Airplane Off · Slot 0"
    metadata_json TEXT               -- Flat JSON object of extra details
);

CREATE INDEX idx_logs_timestamp ON activity_logs(timestamp_ms DESC);
CREATE INDEX idx_logs_category ON activity_logs(category);
CREATE INDEX idx_logs_severity ON activity_logs(severity);
```

Retention pruning on every insert (inside a SQLite transaction):
1. `DELETE FROM activity_logs WHERE timestamp_ms < ?` (`nowMs - 90 days`).
2. `DELETE FROM activity_logs WHERE id NOT IN (SELECT id FROM activity_logs ORDER BY timestamp_ms DESC, id DESC LIMIT 5000)`.

## 4. Android Permissions & APIs
- **No new permissions required** (reuses existing SMS, Location, Phone State, DND, and Notification permissions).
- Guard `SmsMessage.timestampMillis` / `serviceCenterAddress` safely.
- `backup_rules.xml` (API <= 30) and `data_extraction_rules.xml` (API 31+) exclude `activity_logs.db` and SQLite sidecar files.
- Keep `minSdk 23`, `targetSdk 35`, `compileSdk 35`.

## 5. Testing Strategy
- **Unit tests (`app/src/test/`):**
  - `SmsCommandProcessorTest`: `evaluateDetailed` for `TOO_LONG`, `MATCHED`, `DISABLED_SKIP`, `UNMATCHED`, and combined `FIND_PHONE`.
  - `ActivityLogRetentionPolicyTest`: 90-day cutoff, 5,000-row cap, combined cutoff, boundary conditions.
  - `ActivityLogFilterTest`: search matching across all fields, category filter, severity filter, KPI counts, `Today`/`Yesterday`/older grouping.
  - `HomeViewModelTest`: verifies `SETTINGS` log entries (`old → new`) for toggles, condition, alarm sound, explicit command/contact saves, and stop-alarm attempts.
  - `LogsViewModelTest`: uses `Turbine` + `FakeActivityLogRepository` to verify reactive updates, filter/search combinations, KPI stats, reset filters, and `clearAllLogs()`.
  - **Robolectric headless integration tests (`app/src/test/`):** `SqliteActivityLogRepositoryTest`, `SmsBroadcastReceiverIntegrationTest`, and `SimAlarmControllerIntegrationTest` verify real SQLite, DataStore, SMS PDU receivers, and alarm stop guards without an emulator.
- **Compose UI tests (`app/src/androidTest/`):**
  - `LogsScreenTest`: verifies KPI strip, search input, category/severity chips, tap-to-expand detail panel, Clear All confirmation dialog (cancel vs. confirm), and empty states.
  - `HomeScreenTest`: verifies TopAppBar Logs button callback, SIM Guard `"View all in Activity Logs"` link, and explicit Save buttons on command/contact fields.
- **Manual verification:**
  1. Toggle switches, change alarm sound, edit & save command text, confirm entries appear on `LogsScreen` immediately (and typing without Save logs nothing).
  2. Send a personal SMS (short like `"where r u"` or `> 20` chars — neither logged), a disabled command (logged as `DISABLED_SKIP`), and an enabled `sms#find_phone` (logs `SMS_IN`, `TRIGGER` Location & Wallpaper, and `SMS_OUT` GPS URL).
  3. Trigger SIM removal (confirm `SIM_REMOVED_CONFIRMED`, `ALARM_STARTED`, press volume-down 5x → only 1 `ALARM_VOLUME_SNAPBACK`, tap Stop while locked → `ALARM_STOP_BLOCKED`, unlock & Stop → `ALARM_STOPPED`).
  4. Verify Clear All confirmation deletes all records and shows empty state.
