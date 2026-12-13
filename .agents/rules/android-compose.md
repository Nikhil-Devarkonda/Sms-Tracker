# Android Kotlin & Jetpack Compose Rules

- **Platform Baseline:** Kotlin `2.0.21`, Jetpack Compose BOM `2024.10.01` (Material 3), AGP `8.7.3`, Gradle `8.9`, `minSdk 23`, `targetSdk 35`, `compileSdk 35`, JDK 17/19 bytecode target `17`.
- **Single-Activity Compose:** `MainActivity` (`ComponentActivity`) hosts `SmsTrackerNavHost` with routes `Splash`, `Home`, `SetWallpaper`, `WallpaperPreview`, and `About`. Do not add XML layouts or legacy `Fragment`/`AppCompatActivity` screens.
- **State & Persistence:**
  - Persist settings in Jetpack DataStore Preferences via `SettingsRepository` (`DataStoreSettingsRepository`).
  - Expose UI state via `StateFlow` in `ViewModel`s and collect with `collectAsStateWithLifecycle()`.
  - Store generated wallpaper at `File(context.filesDir, "lock_wallpaper.jpg")` (never hardcode `/data/user/0/...`).
- **Permissions & API-Level Safety:**
  - Always guard `Build.VERSION.SDK_INT` checks for API 23+ (`ACCESS_NOTIFICATION_POLICY`), API 24+ (`WallpaperManager.FLAG_LOCK`), and API 29+ (`ACCESS_BACKGROUND_LOCATION`).
  - Never assume permissions are granted in `SmsBroadcastReceiver`; check `ActivityCompat.checkSelfPermission` / `NotificationManager.isNotificationPolicyAccessGranted()` before invoking protected APIs.
- **BroadcastReceiver Constraints:**
  - Use `goAsync()` with `Dispatchers.IO` when reading DataStore in `SmsBroadcastReceiver.onReceive`, and delegate command evaluation to `SmsCommandProcessor`.
