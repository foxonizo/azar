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
- App id/applicationId `ir.timeir` / `ir.timeir.debug`, package `ir.timeir.*`, folder `timeir-app`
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

- Project root: `C:\Users\Saba\timeir-app`
- Gradle distribution used here:
  `C:\Users\Saba\AppData\Local\Temp\opencode\gradle-dist\gradle-8.11.1\bin\gradle.bat`
  (if `./gradlew` works in your environment, use that instead).
- Google Maven mirror flag used in this environment:
  `-PgoogleMavenMirror=https://maven.aliyun.com/repository/google`
- ADB: `C:\Users\Saba\Android\Sdk\platform-tools\adb.exe`
- Build tools: `C:\Users\Saba\Android\Sdk\build-tools\35.0.0` (`apksigner.bat`, `aapt2.exe`)
- Device: Xiaomi Redmi 9C (`M2006C3LG`), Android 10 / API 29, MIUI 12, 720×1600, 320 dpi.
  Debug package `ir.timeir.debug`, test runner
  `ir.timeir.debug.test/androidx.test.runner.AndroidJUnitRunner`.
- Debug signing keystore for local sideload copies of release APKs:
  `C:\Users\Saba\.android\debug.keystore` (store/key password `android`, alias
  `androiddebugkey`). There is no real release keystore in the repo.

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
   foreach ($c in "ir.timeir.AppUiTest","ir.timeir.runtime.RuntimeBehaviorTest",
                     "ir.timeir.ScreenshotTest","ir.timeir.NotificationShowcaseTest") {
     & $adb shell am instrument -w -e class $c ir.timeir.debug.test/androidx.test.runner.AndroidJUnitRunner
   }
   ```
4. Pull `/sdcard/Android/data/ir.timeir.debug/files/shots` and **look at** the screenshots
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
