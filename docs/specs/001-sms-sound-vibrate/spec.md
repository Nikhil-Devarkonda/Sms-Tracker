# Feature: SMS Sound & Vibrate Mode Control

## 1. Overview
- **Goal:** Allow the device owner to remotely switch a lost phone's ringer mode (Silent, Max-Volume Ring, or Vibrate) via an incoming SMS command.
- **Status:** Implemented

## 2. User Stories
- As a device owner, I want to send an SMS command to set my lost phone to max ring volume, so that I can hear it nearby even if it was on silent/vibrate.
- As a device owner, I want to send an SMS command to switch my phone to silent or vibrate mode remotely, so that I can control ringer behavior without physical access.

## 3. Functional Requirements
- [x] **FR-1:** Match incoming SMS (`length <= 20`) against configured `SILENT` command (default `sms#silent`) when `SOUND_VIBRATE.SILENT.enabled` is `true`, and set `AudioManager.RINGER_MODE_SILENT`.
- [x] **FR-2:** Match incoming SMS (`length <= 20`) against configured `VOLUME` command (default `sms#volume`) when `SOUND_VIBRATE.VOLUME.enabled` is `true`, set `AudioManager.RINGER_MODE_NORMAL`, and set `STREAM_RING` to `getStreamMaxVolume(AudioManager.STREAM_RING)`.
- [x] **FR-3:** Match incoming SMS (`length <= 20`) against configured `VIBRATE` command (default `sms#vibrate`) when `SOUND_VIBRATE.VIBRATE.enabled` is `true`, and set `AudioManager.RINGER_MODE_VIBRATE`.
- [x] **FR-4:** Persist custom commands and enabled states in `storage.json` under `SOUND_VIBRATE`, with non-empty fallbacks (`#`, `@`, `!`) in `HomeFragment`.

## 4. Non-Functional Requirements
- Execution inside `SmsBroadcastReceiver.onReceive` must remain fast and non-blocking.
- Respect Android M+ Do Not Disturb (`ACCESS_NOTIFICATION_POLICY`) restrictions before enabling Silent mode.

## 5. Edge Cases & Constraints
- Messages longer than 20 characters are ignored early in `SmsBroadcastReceiver.onReceive`.
- Command matching is exact and case-sensitive (`String.equals`).
- Empty command edits in `HomeFragment` revert to `#` (Silent), `@` (Volume), or `!` (Vibrate).

## 6. Acceptance Criteria
- [x] **AC-1:** Given `SILENT` is enabled and DND access is granted, when an SMS matching `SILENT.command` arrives, then `AudioManager` switches to `RINGER_MODE_SILENT`.
- [x] **AC-2:** Given `VOLUME` is enabled, when an SMS matching `VOLUME.command` arrives, then `AudioManager` switches to `RINGER_MODE_NORMAL` at max `STREAM_RING` volume.
- [x] **AC-3:** Given `VIBRATE` is enabled, when an SMS matching `VIBRATE.command` arrives, then `AudioManager` switches to `RINGER_MODE_VIBRATE`.
