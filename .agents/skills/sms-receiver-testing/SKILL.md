---
name: sms-receiver-testing
description: >-
  Tests SmsBroadcastReceiver, SMS command parsing, runtime permission guards,
  ringer mode changes, location SMS replies, and wallpaper triggers for
  Sms-Tracker. Use when modifying SmsBroadcastReceiver.java or SMS command flows.
---

# SMS Receiver Testing Runbook

## Scope
Covers `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.java` and its integration with `SoundVibrateModel`, `FindMyPhoneModel`, `AudioManager`, `LocationManager`, `SmsManager`, and `WallpaperManager`.

## Verification Checklist
1. **PDU & Input Safety:**
   - Verify null `intent.getExtras()`, null/empty `pdus`, and messages with `length > 20` are handled without throwing.
2. **Permission Guards:**
   - Verify `checkForLocation` checks `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` via `ActivityCompat.checkSelfPermission` before calling `LocationManager.requestLocationUpdates`.
   - Verify `HomeFragment` checks `READ_SMS`, `SEND_SMS`, `RECEIVE_SMS`, `ACCESS_NOTIFICATION_POLICY` (DND), `ACCESS_BACKGROUND_LOCATION` (API 29+), and `SET_WALLPAPER` before enabling switches.
3. **Emulator / ADB Verification (when device available):**
   - Use Android Emulator Extended Controls (Phone -> SMS) or `adb emu sms send <sender> "<command>"` to verify end-to-end `SMS_RECEIVED` broadcast delivery and `logcat -s SmsBroadcastReceiver`.
