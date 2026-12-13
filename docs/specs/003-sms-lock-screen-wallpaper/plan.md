# Technical Plan: SMS Lock Screen Wallpaper Message

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
`SetWallpaperScreen` and `WallpaperPreviewScreen` (Compose Material 3 routes in `SmsTrackerNavHost`) bind `WallpaperViewModel` backed by `SettingsRepository`. Saving renders the message into a `Bitmap` via `WallpaperGenerator` (`Canvas` + `StaticLayout`) and writes `lock_wallpaper.jpg` to `context.filesDir`. `SmsBroadcastReceiver` decodes `lock_wallpaper.jpg` when `SetLockWallpaper` is emitted and applies it via `WallpaperManager.setBitmap(..., WallpaperManager.FLAG_LOCK)` on API 24+ (falling back to `setBitmap(bitmap)` on API 23).

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/utils/WallpaperGenerator.kt` — `Canvas` + `StaticLayout` JPEG renderer
- `app/src/main/java/com/nikhidev/smstacker/ui/wallpaper/WallpaperViewModel.kt` — State & save flow
- `app/src/main/java/com/nikhidev/smstacker/ui/wallpaper/SetWallpaperScreen.kt` & `WallpaperPreviewScreen.kt` — Compose UI
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.kt` — `WallpaperManager` lock screen application
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeScreen.kt` — `switch_wallpaper` permission & file-existence guards
- `app/src/main/AndroidManifest.xml` — `SET_WALLPAPER`

## 3. Data Models & Storage
Jetpack DataStore Preferences (`settings_prefs`): `wallpaper_enabled`, `wallpaper_message` + `File(context.filesDir, "lock_wallpaper.jpg")`.

## 4. Android Permissions & APIs
- `SET_WALLPAPER`, `READ_SMS`, `RECEIVE_SMS`
- `WallpaperManager.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)` (`Build.VERSION.SDK_INT >= 24`)

## 5. Testing Strategy
- Unit tests: `WallpaperViewModelTest` (message state, empty validation, repository persistence) & `SmsCommandProcessorTest`.
- Compose UI tests: `HomeScreenTest` verifying wallpaper switch and navigation.
