# Feature: Physical SIM Card Removal Detection

## 1. Overview
- **Goal:** Detect genuine physical SIM card removal independently from cellular signal strength and Airplane Mode, enabling Sms-Tracker to identify physical SIM tampering without false triggers from dead zones or radio power-down.
- **Status:** Draft

## 2. User Stories
- As a device owner, I want the app to detect when my SIM card is physically removed (while ignoring signal loss and Airplane Mode), so that device-tracking safeguards react only to real physical tampering.
- As a device owner, I want to toggle SIM removal detection on or off from the Home screen, so that I can control when SIM-presence monitoring is active.

## 3. Functional Requirements
- [ ] **FR-1:** Add a `simRemovalEnabled` setting persisted in Jetpack DataStore Preferences via `SettingsRepository` (`DataStoreSettingsRepository` / `AppSettings`), exposed on `HomeScreen` via `HomeViewModel`.
- [ ] **FR-2:** Monitor physical SIM presence using event-driven Android telephony APIs: `TelephonyManager.ACTION_SIM_CARD_STATE_CHANGED` (Android 10+ / API 29+) and `SubscriptionManager.OnSubscriptionsChangedListener`, checking `TelephonyManager.getSimState()` (and `getSimState(slotIndex)` on dual-SIM devices) for `TelephonyManager.SIM_STATE_ABSENT`.
- [ ] **FR-3:** Isolate physical SIM detection from cellular network reception. Changes to cellular `ServiceState` (e.g., `STATE_OUT_OF_SERVICE`, zero, low, or fluctuating signal) must never trigger a SIM removal event while SIM state remains `SIM_STATE_READY`.
- [ ] **FR-4:** Guard against Airplane Mode false positives by verifying `Settings.Global.AIRPLANE_MODE_ON == 0` before treating `SIM_STATE_ABSENT` as a physical removal (handling OEM modems that briefly report `SIM_STATE_ABSENT` instead of `SIM_STATE_NOT_READY` during radio shutdown).
- [ ] **FR-5:** Support dual-SIM devices by tracking per-slot SIM state (`getSimState(slotIndex)`) against previously seated slots so removing an active SIM in any slot is detected.
- [ ] **FR-6:** Encapsulate SIM removal evaluation (previous slot states, current slot states, and Airplane Mode flag) in a pure Kotlin domain evaluator with no Android framework dependencies for deterministic JVM unit testing.

## 4. Non-Functional Requirements
- **Battery & Efficiency:** Use event-driven listeners/broadcasts (`ACTION_SIM_CARD_STATE_CHANGED`, `OnSubscriptionsChangedListener`) rather than background polling.
- **API-Level Safety:** Guard API 29+ (`Build.VERSION_CODES.Q`) and multi-SIM APIs with `Build.VERSION.SDK_INT` checks while maintaining `minSdk 23` compatibility.
- **Permission Safety:** Never assume telephony permissions are granted; check `ActivityCompat.checkSelfPermission` before calling protected `TelephonyManager` or `SubscriptionManager` APIs.
- **BroadcastReceiver Limits:** Use `goAsync()` with `Dispatchers.IO` if reading DataStore inside a `BroadcastReceiver`.

## 5. Edge Cases & Constraints
- **Zero, low, or fluctuating network:** Signal loss changes `ServiceState` (`STATE_OUT_OF_SERVICE`) while `SIM_STATE_READY` persists — must NOT trigger SIM removal.
- **Airplane Mode:** Enabling Airplane Mode powers down the cellular radio (`SIM_STATE_NOT_READY`, or transient `SIM_STATE_ABSENT` on some OEM modems). Checking `Settings.Global.AIRPLANE_MODE_ON == 0` prevents false triggers.
- **Toggling a SIM off in Settings:** On dual-SIM or eSIM devices, manually disabling a SIM in Android Settings may drop it from active subscriptions or report `SIM_STATE_ABSENT` depending on the manufacturer.
- **Tray ejection without card removal:** Inserting a SIM ejector tool breaks the tray's physical contact pin and triggers `SIM_STATE_ABSENT` immediately, even if the user pushes the tray back in without removing the card.
- **No SIM seated when enabled:** Enabling detection on a device with no SIM currently inserted must record the baseline state rather than immediately firing a removal event.
- **Denied permissions:** If required runtime permissions are missing or denied, reset the UI toggle to OFF and prompt the user for permission.

## 6. Acceptance Criteria
- [ ] **AC-1:** Given SIM removal detection is enabled, a SIM is seated (`SIM_STATE_READY`), and `Settings.Global.AIRPLANE_MODE_ON == 0`, when the slot state transitions to `SIM_STATE_ABSENT`, then the domain evaluator reports a genuine SIM removal event.
- [ ] **AC-2:** Given SIM removal detection is enabled, when cellular reception drops to zero (`STATE_OUT_OF_SERVICE`) while `getSimState()` remains `SIM_STATE_READY`, then no SIM removal event is triggered.
- [ ] **AC-3:** Given SIM removal detection is enabled, when Airplane Mode is enabled (`AIRPLANE_MODE_ON != 0`) and the modem transiently reports `SIM_STATE_ABSENT`, then no SIM removal event is triggered.
- [ ] **AC-4:** Given SIM removal detection is enabled on a dual-SIM device, when an active slot transitions from `SIM_STATE_READY` to `SIM_STATE_ABSENT` with `AIRPLANE_MODE_ON == 0`, then `getSimState(slotIndex)` identifies the removed slot and triggers a SIM removal event.
- [ ] **AC-5:** Given required runtime permissions are missing, when the user toggles SIM removal detection ON in `HomeScreen`, then the switch resets to OFF and the runtime permission request is shown.
