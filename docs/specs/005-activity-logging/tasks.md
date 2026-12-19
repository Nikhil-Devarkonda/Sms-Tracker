# Tasks: Activity Logging Screen

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [x] **T-1:** Add `ActivityLogModels` (`LogCategory`, `LogSeverity`, `ActivityLogEntry`), `ActivityLogRepository` (+ `NoOpActivityLogRepository`), `ActivityLogDbHelper` (`activity_logs.db` with indexes), and `SqliteActivityLogRepository` (process singleton, `Dispatchers.IO`, transactional retention pruning, reactive `Flow`).
- [x] **T-2:** Add pure-Kotlin `ActivityLogRetentionPolicy` (5,000 entries / 90 days) and `ActivityLogFilter` (search, category/severity filtering, KPI summary, `Today`/`Yesterday`/date grouping) with `ActivityLogRetentionPolicyTest` and `ActivityLogFilterTest`.
- [x] **T-3:** Add `SmsCommandProcessor.evaluateDetailed(...)` (keeping `evaluate(...)` backward-compatible) with expanded `SmsCommandProcessorTest` coverage (`TOO_LONG`, `MATCHED`, `DISABLED_SKIP`, `UNMATCHED`, combined `FIND_PHONE`).
- [x] **T-4:** Exclude `activity_logs.db` (and `-wal`/`-shm`/`-journal`) in `backup_rules.xml` and `data_extraction_rules.xml`.
- [x] **T-5:** Instrument `SmsBroadcastReceiver`, `SimStateReceiver`, and `SimAlarmController` (including once-per-session `AlarmVolumeSnapBack`) with defensive `Dispatchers.IO` logging across all `SMS_IN`, `SMS_OUT`, `TRIGGER`, and `SIM_GUARD` events.
- [x] **T-6:** Inject `ActivityLogRepository` into `HomeViewModel` and `WallpaperViewModel` to log all `SETTINGS` changes (`old → new`) and wallpaper render outcomes, plus update `HomeViewModelTest` with `FakeActivityLogRepository`.
- [x] **T-7:** Implement `LogsViewModel` (+ `LogsViewModelTest` with Turbine) and Guardian-styled `LogsScreen` (KPI strip, search bar, category/severity chips, date-grouped expandable timeline, Clear All confirmation dialog, empty/filtered-empty states, and `LogsScreenTest`).
- [x] **T-8:** Wire `Routes.LOGS` in `SmsTrackerNavHost`; update `HomeScreen` with TopAppBar Logs icon button (`Icons.AutoMirrored.Filled.FactCheck`), SIM Guard `"View all in Activity Logs"` link, and explicit **Save** buttons for the 5 text fields (updating `HomeScreenTest`).
- [x] **T-9:** Add persisted Dark/Light app-bar toggle (`AppSettings.darkMode` + DataStore + `HomeScreen` & `LogsScreen` + HTML previews), apply crash/ANR hardening (`runCatching` launchers, off-Main `startAlarm`, guarded `requestLocationUpdates`/`BitmapFactory`, atomic `revision.update`), and add Robolectric headless integration test suite.

## Verification
- [x] All acceptance criteria (`AC-1` through `AC-12`) in `spec.md` verified (unit tests, build, and lint pass; instrumentation tests written under `app/src/androidTest/`).
- [x] Unit/build/lint pass (`.\gradlew.bat testDebugUnitTest assembleDebug lintDebug` — `BUILD SUCCESSFUL`).
- [x] No regressions in existing SMS command or SIM Guard flows.
