# Tasks: Physical SIM Card Removal Detection

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [ ] **T-1:** Add `simRemovalEnabled` to `AppSettings`, `SettingsRepository`, and `DataStoreSettingsRepository` (with `FakeSettingsRepository` updated for tests).
- [ ] **T-2:** Implement pure Kotlin `SimRemovalEvaluator` in `domain/` with unit tests (`SimRemovalEvaluatorTest`) covering `SIM_STATE_ABSENT`, signal-loss exclusion, Airplane Mode exclusion (`AIRPLANE_MODE_ON == 0`), dual-SIM slots, and baseline state.
- [ ] **T-3:** Implement `SimStateReceiver` / `SubscriptionManager.OnSubscriptionsChangedListener` integration with `Build.VERSION.SDK_INT` and permission guards.
- [ ] **T-4:** Update `HomeViewModel` and `HomeScreen` to expose and toggle `simRemovalEnabled` with runtime permission checks, plus `HomeViewModelTest` and Compose UI tests.
- [ ] **T-5:** Update `AndroidManifest.xml` with required permissions and receiver registration.

## Verification
- [ ] All acceptance criteria (`AC-1` through `AC-5`) in `spec.md` verified
- [ ] Unit/instrumentation tests pass (`.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, `.\gradlew.bat lintDebug`)
- [ ] No regressions in existing SMS command flows
