# Technical Plan: SMS Lock Screen Wallpaper Message

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
`SetWallpaperActivity` binds `FindMyPhoneModel` to load/save the message text and launches `WallpaperPreviewActivity` with extras `message` and `is_set`. When `is_set` is `true`, `WallpaperPreviewActivity` measures/lays out `screen_lay2` to device display metrics, captures a `Bitmap`, compresses it to `Storage.getWallpaperFile()`, and signals completion via `WallpaperPreviewActivity.status`. `SmsBroadcastReceiver` decodes that file when `FIND_PHONE.WALLPAPER.enabled` is `true`.

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/SetWallpaperActivity.java` — Message editor & save/preview triggers
- `app/src/main/java/com/nikhidev/smstacker/WallpaperPreviewActivity.java` — Full-screen preview & JPEG capture
- `app/src/main/java/com/nikhidev/smstacker/PreviewWallpaperActivity.java` — Legacy/alternate preview activity
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.java` — `WallpaperManager.setBitmap(...)`
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeFragment.java` — `switch_wallpaper` permission & file-existence guards
- `app/src/main/java/com/nikhidev/smstacker/utils/Storage.java` — `getWallpaperFile()` (`lock_wallpaper.jpg`)
- `app/src/main/AndroidManifest.xml` — `SET_WALLPAPER`

## 3. Data Models & Storage
`storage.json` (`VERSION = 1`) -> `FIND_PHONE.WALLPAPER` (`enabled`, `name`, `message`) + `lock_wallpaper.jpg`.

## 4. Android Permissions & APIs
- `SET_WALLPAPER`, `READ_SMS`, `RECEIVE_SMS`
- `WallpaperManager.getInstance(context).setBitmap(bitmap)`
- `WindowInsetsController` (`Build.VERSION.SDK_INT >= 30`)

## 5. Testing Strategy
- Unit tests: `FindMyPhoneModel.updateWallpaperMsg` / `getWallpaperMsg`.
- Manual/Emulator verification: Create wallpaper message, enable `switch_wallpaper`, send `sms#find_phone` via emulator, and verify wallpaper updates.
