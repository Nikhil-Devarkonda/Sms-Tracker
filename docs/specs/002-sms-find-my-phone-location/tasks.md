# Tasks: SMS Find My Phone — Location Reply

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [x] **T-1:** Define `FIND_PHONE.LOCATION` schema in `Storage.java`
- [x] **T-2:** Implement `FindMyPhoneModel.java` location & command methods
- [x] **T-3:** Implement `getLocationPermission()` and switch/input bindings in `HomeFragment.java`
- [x] **T-4:** Implement `checkForLocation` and `sendSMS` in `SmsBroadcastReceiver.java`

## Verification
- [x] Implemented in existing codebase
- [ ] Automated unit tests added for `FindMyPhoneModel`
- [ ] Verified with `.\gradlew.bat testDebugUnitTest` & `.\gradlew.bat assembleDebug`
