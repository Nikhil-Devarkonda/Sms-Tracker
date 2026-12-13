# Tasks: SMS Sound & Vibrate Mode Control

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [x] **T-1:** Define `SOUND_VIBRATE` schema and defaults in `Storage.java`
- [x] **T-2:** Implement `SoundVibrateModel.java` getters and updaters
- [x] **T-3:** Bind switches, text watchers, and permission checks in `HomeFragment.java`
- [x] **T-4:** Implement `checkForSoundVibrate` in `SmsBroadcastReceiver.java`

## Verification
- [x] Implemented in existing codebase
- [ ] Automated unit tests added for `SoundVibrateModel` / command matching
- [ ] Verified with `.\gradlew.bat testDebugUnitTest` & `.\gradlew.bat assembleDebug`
