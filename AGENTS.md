# AGENTS.md — working on Azar (آذر)

This repository is **Azar**, a Persian (RTL) Android calendar/planner built with Kotlin and
Jetpack Compose Material 3. Read this file before changing anything, then follow
[`TESTING.md`](TESTING.md) for the complete verification playbook.

## Project map

- `domain/` — pure Kotlin/JVM module: Jalali/Hijri calendars, event resolver, planner models and
  queries, anniversary/monthly-anniversary (`سالگرد`/`ماهگرد`) date arithmetic, reminder rules,
  prayer-time calculation (uses `adhan`), age calculator, women's-health cycle calculator.
- `app/` — Android app: Compose UI, manual DI (`AppContainer`), Preferences DataStore repositories,
  AlarmManager reminders, ringtone/alarm playback (`AlarmPlayer`, app-level `alarmVolume`)
  separate from notifications, lightweight foreground date notification with enlarged square
  day-number icon (52/60 dp, 20 sp date), Glance widgets, animated startup splash, sectioned
  Settings, cute transparent calendar widget (user-adjustable alpha, events/anniversaries),
  accessibility settings (font scale + high contrast), whole-app ZIP backup/restore, and the
  Samsung-Notes-style journal (library + drawer + search/views/multi-select, rich-text + media
  + vector-ink editor, Nastaliq font option, templates/backgrounds, PIN lock, 30-day trash,
  offline PNG/PDF export). Splash shows «آذر» in Noto Nastaliq Urdu.
- `app/src/main/res/values/strings.xml` — all UI strings are Persian, with Persian digits
  (`PersianDigits`).
- `docs/` — Persian GitHub Pages site (`index.html` + local fonts/screenshots),
  `docs/JOURNAL_SAMSUNG_NOTES.md` (journal UX breakdown + component hierarchy + layered data
  schema + phased roadmap) and `docs/EVENTS_TO_VERIFY.md`.
- `icon/` — the provided launcher SVG source (never packaged in the APK).
- `README.md`, `DECISIONS.md`, `CHECKLIST.md` — keep these current when behavior, tooling,
  test counts, sizes, or verified items change.

## Non-negotiable constraints

- Kotlin + Jetpack Compose Material 3, single activity, Navigation Compose.
- `minSdk = 26`, `targetSdk = compileSdk = 35`, `buildToolsVersion = "35.0.0"`.
- DataStore + manual DI; **no** Room/KSP, Hilt, Media3/ExoPlayer, WorkManager or chart libraries.
- `:domain` must remain pure Kotlin (no `android.*`).
- App id/applicationId `ir.azar` / `ir.azar.debug`, package `ir.azar.*`, folder `azar`
  and notification extras/actions are intentionally stable for update/data/ADB compatibility.
  Do not rename them.
- UI is always Persian and RTL; numbers go through `PersianDigits`.
- Keep the app light: release APK per ABI ~4.0–4.1 MB (~4.1–4.2 MB debug-signed; must stay far
  under the 50 MB download cap). Bundled fonts include Noto Nastaliq Urdu (SIL OFL, license in
  `docs/licenses/`).
- Launcher label (`app_name`) is English **`Azar`**; in-app Persian text uses «آذر».
- Launcher icon is adaptive (`@color/ic_launcher_background` `#FBF2E1` + foreground/monochrome
  PNGs in `drawable-mdpi..xxxhdpi`, `mipmap-anydpi-v26/ic_launcher*.xml`). Do not put the SVG in
  the APK.
- Family/health features must remain private and the women's-health feature must stay
  **off by default** (`AppSettings.womenHealthEnabled = false`); it is opt-in from Settings.

## Environment (this workspace)

- Project root: `C:\Users\Hamid\azar`
- JDK: Android Studio JBR (Java 21) at
  `C:\Program Files\Android\Android Studio\jbr` (set `JAVA_HOME` to it).
- Gradle: use `.\gradlew.bat` (Gradle 8.11.1 wrapper). No Google Maven mirror is
  needed here; standard `google()` / `mavenCentral()` repositories work.
- Android SDK: `C:\Users\Hamid\AppData\Local\Android\Sdk`
  (`platforms;android-35`, `build-tools;35.0.0`), configured in `local.properties`.
- ADB: `C:\Users\Hamid\AppData\Local\Android\Sdk\platform-tools\adb.exe`
- Build tools: `C:\Users\Hamid\AppData\Local\Android\Sdk\build-tools\35.0.0`
  (`apksigner.bat`, `aapt2.exe`).
- Debug package `ir.azar.debug`, test runner
  `ir.azar.debug.test/androidx.test.runner.AndroidJUnitRunner`. No physical device is
  attached in this workspace, so unit tests, lint and APK/AAB builds are run here;
  the on-device suites below require a connected device.
- Signing: local sideload copies can use the debug keystore
  `C:\Users\Hamid\.android\debug.keystore` (store/key password `android`, alias
  `androiddebugkey`). No release keystore is committed to the repo.

Detailed commands, device quirks, screenshot review and troubleshooting are in
[`TESTING.md`](TESTING.md).

## Required workflow after every change

1. Make the code change, keeping existing patterns and Persian strings via the file tools.
2. Run unit tests + lint + debug build (single command):
   ```powershell
   & $gradle assembleDebug testDebugUnitTest :domain:test lintDebug `
     -PgoogleMavenMirror=https://maven.aliyun.com/repository/google --no-daemon --console=plain
   ```
   Expect `BUILD SUCCESSFUL`, 0 lint errors, and all unit tests green.
3. Install and run **all** on-device test classes individually (always first run
   `adb shell svc power stayon true`):
   ```powershell
   & $gradle :app:installDebug :app:installDebugAndroidTest `
     -PgoogleMavenMirror=https://maven.aliyun.com/repository/google --no-daemon --console=plain
   & $adb shell svc power stayon true
   foreach ($c in "ir.azar.AppUiTest","ir.azar.runtime.RuntimeBehaviorTest",
                     "ir.azar.ScreenshotTest","ir.azar.NotificationShowcaseTest") {
     & $adb shell am instrument -w -e class $c ir.azar.debug.test/androidx.test.runner.AndroidJUnitRunner
   }
   ```
4. Pull `/sdcard/Android/data/ir.azar.debug/files/shots` and **look at** the screenshots
   affected by your change (including dark theme when relevant). See `TESTING.md` for the
   expected 38 files and review checklist. For notification/date-icon changes, check the
   RemoteViews render screenshots `25-notification-collapsed` / `26-notification-expanded`
   (MIUI hides `IMPORTANCE_LOW` date cards from automated shade captures) and, when possible,
   the real shade via `NotificationShowcaseTest` + `cmd statusbar expand-notifications`.
5. If the change touches release-visible behavior, resources or Gradle, run
   `assembleRelease` and `bundleRelease`, refresh the signed copies with `apksigner` and verify
   ABIs/signatures/label with `apksigner verify` / `aapt2 dump badging`.
6. Update `README.md`, `DECISIONS.md` and `CHECKLIST.md` (counts, sizes, new behavior,
   verified vs unverified items) and `docs/index.html` if user-facing features changed.
7. Check for corrupted Persian text (`U+FFFD`) in every edited file, then commit in small
   logical commits (code/resource, build, tests/docs).

## Do not

- Do not edit Persian text with PowerShell redirection / `Set-Content` / `Out-File`; use the
  `read`/`edit`/`write` tools, and verify the file contains no `\uFFFD`.
- Do not claim a device test or screenshot review passed unless it was actually run on the
  connected device.
- Do not leave test/demo settings assumptions in production defaults (for example
  `ScreenshotTest` turns prayer times and women's health on for its demo data only).
- Do not change the stable app id/package names or remove `:domain` purity.
- Do not commit APKs, build outputs, keystores, `local.properties` or temporary files.

## Definition of done

- [ ] Feature/fix implemented with tests covering the new behavior.
- [ ] `assembleDebug testDebugUnitTest :domain:test lintDebug` green.
- [ ] All device test classes green with the counts reported in `TESTING.md`.
- [ ] New/changed screenshots pulled and visually reviewed.
- [ ] Release split APKs built (and debug-signed copies refreshed if deliverables are expected).
- [ ] Docs updated; no `U+FFFD`; clean git working tree after commits.
