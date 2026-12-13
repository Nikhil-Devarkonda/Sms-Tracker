---
name: storage-schema-migration
description: >-
  Manages changes to Storage.java and storage.json (VERSION = 1) in Sms-Tracker,
  ensuring backward compatibility for SOUND_VIBRATE and FIND_PHONE keys. Use
  whenever adding, renaming, or migrating keys in Storage.java.
---

# Storage Schema & Migration Runbook

## Current Schema (`Storage.java`, `VERSION = 1`)
- File: `storage.json` (`SOUND_VIBRATE`, `FIND_PHONE`, `VERSION`)
- Wallpaper asset: `lock_wallpaper.jpg` via `Storage.getWallpaperFile()`

## Rules for Schema Changes
1. **Additive Keys (Preferred):**
   - Use `optBoolean` / `optString` with safe defaults when reading new keys from existing `VERSION = 1` files so existing users do not lose their configured commands.
2. **Breaking Schema Changes:**
   - Increment `VERSION` in `Storage.java` and implement an explicit migration step in `Storage.load()` instead of wiping user settings with `initialise(storageFile)` whenever possible.
3. **File Path Safety:**
   - Avoid adding new hardcoded `/data/user/0/com.nikhidev.smstacker/files/` references; pass `Context.getFilesDir()` when refactoring `Storage`.
4. **Verification:**
   - Add unit tests verifying both fresh initialization and loading an existing `VERSION = 1` JSON payload.
