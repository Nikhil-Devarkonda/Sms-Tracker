---
name: sdd-feature-delivery
description: >-
  Executes a feature end-to-end following Spec-Driven Development for Sms-Tracker:
  reading spec/plan/tasks, writing unit tests, implementing Storage/ViewModel/Receiver/UI
  layers, verifying builds, updating task checkboxes, and committing cleanly.
  Use when implementing or updating any spec under docs/specs/.
---

# Spec-Driven Feature Delivery Workflow

Follow this exact sequence for each spec folder in `docs/specs/<nnn>-<feature>/`:

1. **Load Context First:**
   - Read `spec.md`, `plan.md`, and `tasks.md` for the target feature.
   - Review `.agents/rules/sdd.md`, `.agents/rules/android-java-ui.md`, and `.agents/rules/testing-and-git.md`.
2. **Execute Tasks in Order (`tasks.md`):**
   - Implement `Storage.java` / `ViewModel` (`SoundVibrateModel`, `FindMyPhoneModel`) and pure command-matching logic first, with JVM unit tests in `app/src/test/java/com/nikhidev/smstacker/`.
   - Implement `SmsBroadcastReceiver.java` and UI (`HomeFragment.java`, Activities, XML layouts, `AndroidManifest.xml`), enforcing runtime permission and `Build.VERSION.SDK_INT` guards.
3. **Verify Every Acceptance Criterion:**
   - Activate `android-build-verify` to run `.\gradlew.bat testDebugUnitTest` and `.\gradlew.bat assembleDebug` after final edits.
   - Check every `AC-*` in `spec.md` and mark completed items `[x]` in `tasks.md`.
4. **Commit Cleanly:**
   - Never commit `local.properties`, `build/`, `.gradle/`, or APK binaries.
   - Use conventional commits (`feat(001): ...`, `test(002): ...`).
