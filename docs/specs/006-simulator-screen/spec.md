# Feature: Simulator Screen

## 1. Overview
- **Goal:** Provide an in-app Simulator Screen (`Routes.SIMULATOR`) where users can trigger and test every real feature across all three `HomeScreen` tabs (**Sound & Vibrate**, **Find My Phone**, **SIM Guard**) directly on their device using the exact production logic, real device actions, real `AppSettings`, and real SQLite Activity Log database.
- **Status:** Approved

## 2. User Stories
- As a device owner, I want to trigger SMS commands (`Silent`, `Max Volume`, `Vibrate`, `Location`, `Wallpaper`) and SIM Guard scenarios (`SIM Removal`, `Brief Tray Bump`, `SIM Rearmed`, `Untrusted SIM Swap`) from one screen so that I can verify real device behavior without needing a second phone or ejecting my SIM tray.
- As a device owner, I want every simulated event logged to the same Activity Log database with its real `triggerSource` and `"Simulated": "true"` in `metadataJson`, so that I can inspect the exact audit trail in `LogsScreen`.
- As a device owner, I want a Readiness Checklist, Smoke Check, delayed countdowns, individual alarm component tests, and an SMS confirmation preview so that I can test safely and diagnose missing permissions or misconfigurations quickly.

## 3. Functional Requirements
- [ ] **FR-1 (Entry Point & Warning):** `HomeScreen` exposes a TopAppBar icon button (`simulator_button`) navigating to `Routes.SIMULATOR` in all builds. The Simulator displays a `"REAL ACTIONS"` badge and an inline warning banner stating triggers run real device actions and log to the real database.
- [ ] **FR-2 (Exact Real Logging):** All simulated triggers log to `SqliteActivityLogRepository` using the exact real `triggerSource` (`SMS`, `SIM_REMOVAL`, `SIM_SWAP`, `SYSTEM`, `USER_IN_APP`) and append `"Simulated": "true"` to `metadataJson`.
- [ ] **FR-3 (Strict Settings Respect):** The Simulator strictly respects `AppSettings` from DataStore with no override/bypass toggles. Disabled features naturally exercise `DISABLED_SKIP` / `SUPPRESSED_*` paths.
- [ ] **FR-4 (3-Tab Structure):** The Simulator mirrors `HomeScreen` with 3 tabs: **Sound & Vibrate**, **Find My Phone**, and **SIM Guard**.
- [ ] **FR-5 (SMS Composer & Quick Triggers):** Tabs 1 and 2 share a simulated incoming SMS composer (`senderPhone`, `smsBody` with `X / 20` counter) backed by `SmsCommandProcessor.evaluateDetailed(...)`, plus quick-trigger buttons for each feature option and edge-case tests (`Unmatched SMS`, `Too Long >20`).
- [ ] **FR-6 (Switch-App Delay for SMS):** The SMS composer provides delay chips (`Now`, `5s`, `15s`) with a cancellable countdown bar so the user can background the app before the command executes.
- [ ] **FR-7 (Last Phone Number & Trusted Contact Quick-Pick):** Persist the last-used `senderPhone` in `SharedPreferences("simulator_prefs")` and provide a one-tap **Use Trusted** chip to fill from `settings.simGuard.trustedContactNumber`.
- [ ] **FR-8 (Outbound SMS Confirmation & Location Preview):** Before calling `SmsManager.sendTextMessage(...)` for Find My Phone location reply or Untrusted SIM-Swap alert, require a non-blank phone number and display a confirmation dialog. For Find My Phone, preview the last-known GPS/Network coordinates and Google Maps URL when available.
- [ ] **FR-9 (SIM Guard Simulated State):** The SIM Guard tab lets the user configure simulated `slot` (`0` or `1`), `deviceLocked` (`Locked` / `Unlocked`), `airplaneMode` (`On` / `Off`), and `debounce` (`3s Real` / `0s Instant`) without modifying real `simBaselineStates`.
- [ ] **FR-10 (SIM Guard Scenarios):** Support **Trigger SIM Removal** (with optional `Now` / `5s` / `10s` cancellable countdown), **Brief Tray Bump** (`READY -> ABSENT -> READY` inside debounce -> `SUPPRESSED_DEBOUNCE`), **SIM Rearmed (Trusted SIM)**, and **Untrusted SIM Swap (Alert SMS)**.
- [ ] **FR-11 (Individual Alarm Component Tests):** Provide separate buttons to test: **Sound Only**, **Strobe (3s)**, **Notification**, and **Stop While Locked** (`ALARM_STOP_BLOCKED` log path).
- [ ] **FR-12 (Active Alarm Banner):** When `SimAlarmController.isAlarmActive` is true, display an active alarm banner with a real **Stop Alarm** button.
- [ ] **FR-13 (Expandable Readiness Checklist):** Display a collapsible readiness checklist (`X/8 Ready`) covering DND access, `RECEIVE_SMS`/`READ_SMS`, `SEND_SMS`, Location permission, GPS/Network provider, `READ_PHONE_STATE`, `POST_NOTIFICATIONS`, and `lock_wallpaper.jpg` existence, with one-tap fix actions.
- [ ] **FR-14 (Non-Destructive Smoke Check):** Provide a Smoke Check button running `SimulatorSmokeChecker` across all 3 tabs, checking permissions, wallpaper file, command conflicts/duplicates, command length >20, and blank trusted contact when SIM-swap SMS is enabled, displaying Pass/Warn/Fail per tab.
- [ ] **FR-15 (Expandable Mini Live Log Feed):** Provide a persistent bottom result panel showing the latest outcome chip, summary, `triggerSource`, and `View in Logs ->` shortcut. Tapping expands the last 5 SQLite log entries.

## 4. Non-Functional Requirements
- Reuse shared executors (`SmsActionExecutor`, `SimGuardExecutor`) so `SmsBroadcastReceiver` and `SimStateReceiver` have zero behavior regression and zero duplicated logic.
- `SimulatorSmokeChecker` must be pure Kotlin (no Android imports) for fast JVM unit testing.
- Never corrupt real physical `simBaselineStates` during simulated SIM Guard runs (`updateBaseline = false`).
- Cancel active countdown coroutines cleanly when the ViewModel is cleared.

## 5. Edge Cases & Constraints
- Missing permissions (DND, Location, `SEND_SMS`, `READ_PHONE_STATE`, `POST_NOTIFICATIONS`) must log their real failure outcomes instead of crashing.
- Missing `lock_wallpaper.jpg` must log `FAILED_MISSING_FILE`.
- Blank `senderPhone` for Find My Phone blocks the SMS send confirmation and shows a clear error banner.
- Stopping the alarm while locked (or via "Stop While Locked") logs `ALARM_STOP_BLOCKED` and keeps the alarm active.

## 6. Acceptance Criteria
- [ ] **AC-1:** Given `HomeScreen`, when the user taps the Simulator TopAppBar icon, then `SimulatorScreen` opens with the `"REAL ACTIONS"` badge and 3 tabs.
- [ ] **AC-2:** Given a simulated SMS matching an enabled Sound & Vibrate command, when executed, then the real ringer mode updates and SQLite logs `triggerSource = "SMS"` with `"Simulated": "true"` in `metadataJson`.
- [ ] **AC-3:** Given a disabled feature toggle in `HomeScreen`, when its command is sent in the Simulator, then it logs `DISABLED_SKIP` and does not execute the action.
- [ ] **AC-4:** Given Find My Phone with a valid phone number, when triggered, then a confirmation dialog appears showing the recipient and location preview (if available) before calling `SmsManager`.
- [ ] **AC-5:** Given a `5s` or `15s` SMS delay (or `5s`/`10s` SIM removal delay), when started, then a cancellable countdown bar is shown and canceling prevents execution.
- [ ] **AC-6:** Given the Brief Tray Bump scenario on SIM Guard, when triggered, then `SUPPRESSED_DEBOUNCE` is logged to SQLite.
- [ ] **AC-7:** Given "Stop While Locked" on SIM Guard, when tapped, then `ALARM_STOP_BLOCKED` is logged without crashing.
- [ ] **AC-8:** Given duplicate commands or missing `lock_wallpaper.jpg`, when Smoke Check runs, then the affected tab reports `WARN` or `FAIL` with clear reason text.
- [ ] **AC-9:** Given at least one simulated event, when the user expands the bottom Mini Live Log Feed, then the latest 5 SQLite entries are shown.
- [ ] **AC-10:** Given `testDebugUnitTest` and `assembleDebug`, both pass with zero errors.
