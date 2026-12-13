---
name: android-build-verify
description: >-
  Builds, unit-tests, and verifies the Sms-Tracker Android project on Windows
  using Gradle 7.3.3 (AGP 7.2.1, compileSdk 32, Java 8). Use whenever compiling
  the app, running Gradle tests, checking lint/build errors, or installing onto
  an emulator/device.
---

# Android Build & Verification Runbook

## Verification Gates (Windows PowerShell)

1. **Run JVM Unit Tests:**
   ```powershell
   .\gradlew.bat testDebugUnitTest
   ```
2. **Build Debug APK:**
   ```powershell
   .\gradlew.bat assembleDebug
   ```
3. **Run Android Lint (before finalizing a spec):**
   ```powershell
   .\gradlew.bat lintDebug
   ```
4. **Install on Connected Device/Emulator (if `adb devices` shows one):**
   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

## Failure Checks
- Never report tests or builds as passing without running them **after** the final code edit.
- If `local.properties` is missing (`sdk.dir=...`), note the missing Android SDK path or configure it locally without committing `local.properties` to git.
