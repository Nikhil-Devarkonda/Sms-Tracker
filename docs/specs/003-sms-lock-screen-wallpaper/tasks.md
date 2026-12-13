# Tasks: SMS Lock Screen Wallpaper Message

**Spec:** [spec.md](./spec.md) | **Plan:** [plan.md](./plan.md)

## Implementation Checklist
- [x] **T-1:** Define `wallpaperEnabled` and `wallpaperMessage` in `AppSettings.kt` and `DataStoreSettingsRepository.kt`
- [x] **T-2:** Implement `WallpaperGenerator.kt` (`Canvas` + `StaticLayout` -> `lock_wallpaper.jpg`)
- [x] **T-3:** Implement `WallpaperViewModel.kt`, `SetWallpaperScreen.kt`, and `WallpaperPreviewScreen.kt`
- [x] **T-4:** Implement `HomeScreen.kt` wallpaper permission and file-existence guards
- [x] **T-5:** Implement `SmsBroadcastReceiver.kt` `WallpaperManager.FLAG_LOCK` trigger

## Verification
- [x] `WallpaperViewModelTest` & `SmsCommandProcessorTest` pass
- [x] `HomeScreenTest` compiles (`compileDebugAndroidTestKotlin`)
- [x] Verified with `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat lintDebug`
