# Feature: SMS Find My Phone — Location Reply

## 1. Overview
- **Goal:** Allow the device owner to retrieve the lost phone's approximate coordinates via an SMS reply containing a Google Maps link, without requiring internet-based tracking services.
- **Status:** Implemented

## 2. User Stories
- As a device owner, I want to send a find-phone SMS command to my lost device, so that it replies with its current Google Maps location link via SMS.

## 3. Functional Requirements
- [x] **FR-1:** Guard `switch_location` activation in `HomeFragment` with `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` (API 29+), and `READ_SMS` runtime permissions.
- [x] **FR-2:** When an incoming SMS (`length <= 20`) matches `FIND_PHONE.command` (default `sms#find_phone`) and `FIND_PHONE.LOCATION.enabled` is `true`, request a location update from `LocationManager.NETWORK_PROVIDER`.
- [x] **FR-3:** On `onLocationChanged`, format `https://www.google.com/maps/search/?api=1&query=<lat>,<lng>`, send it via `SmsManager.sendTextMessage` to the sender's phone number, and remove location updates.
- [x] **FR-4:** Persist `FIND_PHONE.command` and `LOCATION.enabled` in `storage.json` with non-empty fallback `%` in `HomeFragment`.

## 4. Non-Functional Requirements
- Remove `LocationListener` updates immediately after sending the first fix to conserve battery.
- Never invoke `LocationManager.requestLocationUpdates` if location permissions are not granted.

## 5. Edge Cases & Constraints
- If location services are disabled or `NETWORK_PROVIDER` yields no fix, no SMS reply is sent.
- `FIND_PHONE.command` is shared with `003-sms-lock-screen-wallpaper` (`WALLPAPER`).
- On Android 10+ (`Build.VERSION_CODES.Q`), `ACCESS_BACKGROUND_LOCATION` must be requested separately after foreground location is granted.

## 6. Acceptance Criteria
- [x] **AC-1:** Given `LOCATION` is enabled and permissions are granted, when an SMS matching `FIND_PHONE.command` arrives, then `LocationManager` requests a network fix and replies via SMS with a Google Maps query URL.
- [x] **AC-2:** Given location or SMS permissions are missing, when the user toggles `switch_location` ON, then the switch resets to OFF and the runtime permission request is shown.
