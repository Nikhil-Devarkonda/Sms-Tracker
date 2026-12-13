---
name: android-build-verify
description: >-
  Builds, unit-tests, and verifies the Sms-Tracker Android project on Windows
  using Gradle 8.9 (AGP 8.7.3, Kotlin 2.0.21, compileSdk 35) and JDK 19. Use
  whenever compiling the app, running Gradle tests, checking lint/build errors,
  or installing onto an emulator/device.
---

# Android Build & Verification Runbook

## Environment Requirements (Windows PowerShell)
Always set `JAVA_HOME` to JDK 19 and verify `ANDROID_HOME` in the same command session:

```powershell
$env:JAVA_HOME = "N:\Java\jdk-19.0.2"
$env:ANDROID_HOME = "N:\AndroidSDK"
```

## Verification Gates

1. **Run JVM Unit Tests:**
   ```powershell
   $env:JAVA_HOME = "N:\Java\jdk-19.0.2"; $env:ANDROID_HOME = "N:\AndroidSDK"; .\gradlew.bat testDebugUnitTest
   ```
2. **Build Debug APK:**
   ```powershell
   $env:JAVA_HOME = "N:\Java\jdk-19.0.2"; $env:ANDROID_HOME = "N:\AndroidSDK"; .\gradlew.bat assembleDebug
   ```
3. **Run Android Lint:**
   ```powershell
   $env:JAVA_HOME = "N:\Java\jdk-19.0.2"; $env:ANDROID_HOME = "N:\AndroidSDK"; .\gradlew.bat lintDebug
   ```
4. **Install on Connected Device/Emulator (if `adb devices` shows one):**
   ```powershell
   & "$env:ANDROID_HOME\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
   ```

## Failure Checks
- Never report tests or builds as passing without running them **after** the final code edit.
- If `local.properties` is missing (`sdk.dir=N:\\AndroidSDK`), generate it locally without committing it to git.
