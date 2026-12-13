# Technical Plan: SMS Sound & Vibrate Mode Control

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
Use `SoundVibrateModel` (`ViewModel`) backed by `Storage` (`storage.json` `SOUND_VIBRATE` object) to store per-mode `enabled` flags and `command` strings. `HomeFragment` binds Material switches and `TextInputEditText` fields and guards activation with `READ_SMS` and `ACCESS_NOTIFICATION_POLICY` checks. `SmsBroadcastReceiver.checkForSoundVibrate` dispatches `AudioManager` changes on matching `SMS_RECEIVED` broadcasts.

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.java` — `checkForSoundVibrate(String, Context)`
- `app/src/main/java/com/nikhidev/smstacker/ui/home/SoundVibrateModel.java` — `SILENT`, `VOLUME`, `VIBRATE` getters/updaters
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeFragment.java` — `initSoundVibrateModel()`, `getSMSReadPermission()`, `getSilentPermission()`
- `app/src/main/java/com/nikhidev/smstacker/utils/Storage.java` — `SOUND_VIBRATE` JSON initialization and persistence
- `app/src/main/AndroidManifest.xml` — `RECEIVE_SMS`, `READ_SMS`, `ACCESS_NOTIFICATION_POLICY`

## 3. Data Models & Storage
`storage.json` (`VERSION = 1`) -> `SOUND_VIBRATE` -> `SILENT` / `VOLUME` / `VIBRATE` (`enabled`, `name`, `command`).

## 4. Android Permissions & APIs
- `RECEIVE_SMS`, `READ_SMS`
- `ACCESS_NOTIFICATION_POLICY` (`NotificationManager.isNotificationPolicyAccessGranted()` on `Build.VERSION_CODES.M+`)
- `AudioManager.setRingerMode(...)` & `AudioManager.setStreamVolume(...)`

## 5. Testing Strategy
- Unit tests: Command matching and `SoundVibrateModel` JSON read/write behavior.
- Manual/Emulator verification: Send SMS via emulator extended controls (`sms#silent`, `sms#volume`, `sms#vibrate`) and verify ringer mode transitions.
