# Android Java & UI Rules

- **Platform Baseline:** Java 8 (`JavaVersion.VERSION_1_8`), `minSdk 23`, `targetSdk 32`, `compileSdk 32`, `viewBinding true`, AppCompat `1.4.2`, Material `1.6.1`, ConstraintLayout `2.1.4`, Navigation `2.3.5`, Lifecycle `2.3.1`.
- **Permissions & API-Level Safety:**
  - Always guard `Build.VERSION.SDK_INT` checks for API 23+ (`ACCESS_NOTIFICATION_POLICY`), API 29+ (`ACCESS_BACKGROUND_LOCATION`), and API 30+ (`WindowInsetsController`).
  - Never assume permissions are granted in `SmsBroadcastReceiver`; always check `ActivityCompat.checkSelfPermission` or `NotificationManager.isNotificationPolicyAccessGranted()` before invoking protected APIs.
- **BroadcastReceiver Constraints:**
  - Keep `SmsBroadcastReceiver.onReceive` fast, null-safe, and non-blocking; preserve the SMS command length filter (`length <= 20`) unless a spec explicitly updates it.
- **Storage & File Paths:**
  - `Storage.java` persists `storage.json` (`VERSION = 1`) and `lock_wallpaper.jpg`. Avoid introducing new hardcoded `/data/user/0/com.nikhidev.smstacker/files/` paths; prefer `Context.getFilesDir()` in new or refactored code.
- **UI & Resources:**
  - Use `viewBinding` and Material Components (`SwitchMaterial`, `TextInputEditText`, `MaterialButton`) consistently, and keep user-facing strings in `app/src/main/res/values/strings.xml`.
