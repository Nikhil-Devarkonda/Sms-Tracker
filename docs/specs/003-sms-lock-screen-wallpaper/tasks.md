# Tasks: SMS Lock Screen Wallpaper Message

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [x] **T-1:** Define `FIND_PHONE.WALLPAPER` schema and `getWallpaperFile()` in `Storage.java`
- [x] **T-2:** Implement `SetWallpaperActivity.java` and `WallpaperPreviewActivity.java`
- [x] **T-3:** Implement `switch_wallpaper` guards in `HomeFragment.java`
- [x] **T-4:** Implement `WallpaperManager.setBitmap` trigger in `SmsBroadcastReceiver.java`

## Verification
- [x] Implemented in existing codebase
- [ ] Automated unit tests added for `FindMyPhoneModel` wallpaper message persistence
- [ ] Verified with `.\gradlew.bat testDebugUnitTest` & `.\gradlew.bat assembleDebug`
