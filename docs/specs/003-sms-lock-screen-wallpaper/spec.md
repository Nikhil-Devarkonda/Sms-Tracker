# Feature: SMS Lock Screen Wallpaper Message

## 1. Overview
- **Goal:** Allow the device owner to pre-configure a "lost phone" contact message rendered as an image (`lock_wallpaper.jpg`) and automatically apply it as the device wallpaper when the `FIND_PHONE.command` SMS is received.
- **Status:** Implemented

## 2. User Stories
- As a device owner, I want to compose a lost-phone contact message and preview it, so that when my phone is lost I can remotely set it as the wallpaper via SMS for anyone who finds the phone.

## 3. Functional Requirements
- [x] **FR-1:** Provide `SetWallpaperActivity` to edit `FIND_PHONE.WALLPAPER.message` and launch `WallpaperPreviewActivity` in preview (`is_set = false`) or save (`is_set = true`) mode.
- [x] **FR-2:** In save mode, `WallpaperPreviewActivity` renders the message at screen dimensions, saves it as JPEG (`100%` quality) to `Storage.getWallpaperFile()` (`lock_wallpaper.jpg`), sets `WallpaperPreviewActivity.status = true`, and `SetWallpaperActivity.onResume` persists the message text.
- [x] **FR-3:** In `HomeFragment`, block enabling `switch_wallpaper` unless `READ_SMS`, `SET_WALLPAPER`, and `Storage.getWallpaperFile().exists()` are all satisfied.
- [x] **FR-4:** In `SmsBroadcastReceiver.checkForLocation`, when `FIND_PHONE.WALLPAPER.enabled` is `true`, decode `Storage.getWallpaperFile()` and apply it via `WallpaperManager.getInstance(context).setBitmap(bitmap)`.

## 4. Non-Functional Requirements
- Full-screen preview must support API 30+ `WindowInsetsController` and pre-API 30 `setSystemUiVisibility` flags.

## 5. Edge Cases & Constraints
- Empty message in `SetWallpaperActivity` shows `"Message cannot be empty"` and prevents saving.
- Toggling `switch_wallpaper` ON before saving a wallpaper shows `"Please set wallpaper first"` and keeps the switch OFF.
- Preview mode (`is_set = false`) must not overwrite `lock_wallpaper.jpg`.

## 6. Acceptance Criteria
- [x] **AC-1:** Given a non-empty message in `SetWallpaperActivity`, when the user taps `set_wall_btn`, then `lock_wallpaper.jpg` is written and `FIND_PHONE.WALLPAPER.message` is updated in `storage.json`.
- [x] **AC-2:** Given `WALLPAPER` is enabled and `lock_wallpaper.jpg` exists, when an SMS matching `FIND_PHONE.command` arrives, then `WallpaperManager.setBitmap` updates the device wallpaper.
