# Testing & Git Workflow Rules

## 1. Mandatory Testing Gates
Every feature and bug fix must include automated tests matching its layer before marking tasks complete:

1. **Pure Domain & Command Logic (JVM Unit Tests — `app/src/test/`):**
   - `SmsCommandProcessorTest`: `> 20` char filtering, exact case-sensitive command matching, disabled-toggle skipping, and combined `FIND_PHONE` (`LOCATION` + `WALLPAPER`) actions.
2. **ViewModel & State Logic (JVM Unit Tests — `app/src/test/`):**
   - Test `StateFlow` transitions in `HomeViewModelTest` and `WallpaperViewModelTest` with `kotlinx-coroutines-test`, `Turbine`, and `FakeSettingsRepository` (no Android framework dependencies).
3. **Headless JVM Integration Tests (Robolectric — `app/src/test/`):**
   - Test real `SQLiteOpenHelper` (`SqliteActivityLogRepository`), `DataStoreSettingsRepository`, `SmsBroadcastReceiver`, and `SimAlarmController` end-to-end without an emulator (`@RunWith(RobolectricTestRunner::class)`, `@Config(sdk = [33])`).
4. **Compose UI Tests (`app/src/androidTest/`):**
   - Verify switches, command inputs, and navigation with `createComposeRule()`.
5. **Verification Before Done:**
   - Run `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, and `.\gradlew.bat lintDebug` (using JDK 19 at `N:\Java\jdk-19.0.2` and `ANDROID_HOME = N:\AndroidSDK`) after every final edit.

## 2. Git Workflow
- **Approval Before Commit:** Do NOT run `git commit` unless the user explicitly instructs you to commit.
- **Branching:** Use descriptive branches per spec (`feat/kotlin-compose-migration`, `feat/004-...`).
- **Conventional Commits:** Prefix commits with `feat:`, `fix:`, `test:`, `docs:`, `refactor:`, `chore:`.
- **Clean Repo:** Never commit `local.properties`, `.gradle/`, `build/`, APK binaries, or keystore/secrets.
