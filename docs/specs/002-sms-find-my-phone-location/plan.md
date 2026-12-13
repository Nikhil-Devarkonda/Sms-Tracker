# Technical Plan: SMS Find My Phone — Location Reply

**Spec:** [spec.md](./spec.md)

## 1. Architecture & Approach
Use `FindMyPhoneModel` (`ViewModel`) backed by `Storage` (`storage.json` `FIND_PHONE` section). `HomeFragment.initLocationModel()` handles permission checks and UI bindings. `SmsBroadcastReceiver.checkForLocation` verifies permissions, registers a one-shot `LocationListener` on `LocationManager.NETWORK_PROVIDER`, and sends the formatted Maps URL via `SmsBroadcastReceiver.sendSMS`.

## 2. Affected Files & Modules
- `app/src/main/java/com/nikhidev/smstacker/broadcast/SmsBroadcastReceiver.java` — `checkForLocation(...)`, `sendSMS(...)`
- `app/src/main/java/com/nikhidev/smstacker/ui/home/FindMyPhoneModel.java` — `LOCATION` flag & `command` persistence
- `app/src/main/java/com/nikhidev/smstacker/ui/home/HomeFragment.java` — `initLocationModel()`, `getLocationPermission()`
- `app/src/main/java/com/nikhidev/smstacker/utils/Storage.java` — `FIND_PHONE` JSON initialization
- `app/src/main/AndroidManifest.xml` — `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`, `SEND_SMS`, `RECEIVE_SMS`, `READ_SMS`

## 3. Data Models & Storage
`storage.json` (`VERSION = 1`) -> `FIND_PHONE` (`command`, `LOCATION.enabled`, `LOCATION.name`).

## 4. Android Permissions & APIs
- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` (`Build.VERSION_CODES.Q`+)
- `SEND_SMS`, `READ_SMS`, `RECEIVE_SMS`
- `LocationManager.NETWORK_PROVIDER` + `SmsManager.getDefault()`

## 5. Testing Strategy
- Unit tests: `FindMyPhoneModel` command persistence and fallback behavior.
- Emulator/Device verification: Send `sms#find_phone` via emulator SMS controls with mock location enabled and verify SMS reply.
