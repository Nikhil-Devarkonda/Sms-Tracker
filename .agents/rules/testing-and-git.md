# Testing & Git Workflow Rules

## 1. Mandatory Testing Gates
Every feature and bug fix must include automated tests matching its layer before marking tasks complete:

1. **Pure Domain & Command Logic (JVM Unit Tests — `app/src/test/`):**
   - Test SMS command matching, length filtering (`<= 20`), empty-command fallback (`#`, `@`, `!`, `%`), and JSON schema/model behavior without requiring a physical device.
2. **Android Framework & Receiver Integration (`app/src/androidTest/`):**
   - Verify `SmsBroadcastReceiver`, permission checks, `Storage` file persistence, and Activity/Fragment flows on an Android emulator or device when modifying runtime Android behavior.
3. **Verification Before Done:**
   - Run `.\gradlew.bat testDebugUnitTest` and `.\gradlew.bat assembleDebug` after every final edit and report exact pass/fail results (or note explicitly if Android SDK/JDK is unavailable in the environment).

## 2. Git Workflow
- **Branching:** Use descriptive branches per spec when implementing (`feat/001-sound-vibrate`, `feat/002-find-phone-location`, etc.) or clean linear commits on `main`/`master` if working solo.
- **Conventional Commits:** Prefix commits with `feat:`, `fix:`, `test:`, `docs:`, `refactor:`, `chore:` (e.g. `feat(001): ...`, `test(002): ...`).
- **Clean Repo:** Never commit `local.properties`, `.gradle/`, `build/`, APK binaries, or keystore/secrets.
