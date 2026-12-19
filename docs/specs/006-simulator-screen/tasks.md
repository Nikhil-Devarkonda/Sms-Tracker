# Tasks: Feature 006 — Simulator Screen

- [x] Create `spec.md`, `plan.md`, `tasks.md` under `docs/specs/006-simulator-screen/`
- [x] Create/update HTML previews (`screen2_home_preview.html`, `screen6_logs_preview.html`, `screen7_simulator_preview.html`)
- [x] Implement `domain/SimulatorSmokeChecker.kt`
- [x] Extract `broadcast/SmsActionExecutor.kt` and delegate from `SmsBroadcastReceiver.kt`
- [x] Extract `broadcast/SimGuardExecutor.kt` and delegate from `SimStateReceiver.kt`
- [x] Add `simulated` metadata flag & component test helpers to `SimAlarmController.kt`
- [x] Implement `ui/simulator/SimulatorViewModel.kt`
- [x] Implement `ui/simulator/SimulatorScreen.kt`
- [x] Wire `Routes.SIMULATOR` in `SmsTrackerNavHost.kt` and add `simulator_button` in `HomeScreen.kt`
- [x] Write unit tests (`SimulatorSmokeCheckerTest.kt`, `SimulatorViewModelTest.kt`)
- [x] Run `testDebugUnitTest` and `assembleDebug` and verify all `AC-*` pass
