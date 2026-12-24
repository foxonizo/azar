# TESTING.md — verification playbook for Azar

This is the detailed, repeatable test procedure used for this project. It is written for agents
or humans working in this workspace on Windows, but the commands are easy to adapt to any
machine with JDK 17, Android SDK 35, and an adb-connected device/emulator.

> Always verify with **real command output**. Compose UI tests are our substitute for manual
> tapping because this workspace's Redmi 9C blocks `adb shell input` / `monkey` touch injection
> (`INJECT_EVENTS`).

## 1. Toolchain shortcuts (this environment)

```powershell
Set-Location "C:\Users\Hamid\azar"
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$gradle = "C:\Users\Hamid\azar\gradlew.bat"
$adb    = "C:\Users\Hamid\AppData\Local\Android\Sdk\platform-tools\adb.exe"
$apksigner = "C:\Users\Hamid\AppData\Local\Android\Sdk\build-tools\35.0.0\apksigner.bat"
$aapt   = "C:\Users\Hamid\AppData\Local\Android\Sdk\build-tools\35.0.0\aapt2.exe"
```

Use `./gradlew` instead of `$gradle` on machines where the Gradle wrapper works. `--no-daemon
--console=plain` is only used to keep the output clean and avoid stale daemons. The optional
`-PgoogleMavenMirror=...` flag is only needed when `dl.google.com` is blocked; it is not
required in this workspace.

## 2. Build, unit tests and lint (mandatory after every code change)

```powershell
& $gradle assembleDebug testDebugUnitTest :domain:test lintDebug $mirror --no-daemon --console=plain
```

Expected:
- `BUILD SUCCESSFUL`
- Unit tests: **156 total** = **100 domain** + **56 app** (JUnit4 + Robolectric)
- `lintDebug`: **0 errors, 30 warnings** (non-blocking: 1 `ObsoleteSdkInt`, 2 `InlinedApi`,
  1 `RtlSymmetry`, 1 `DisableBaselineAlignment`, 2 `SmallSp`, 23 unused resources; report at
  `app/build/reports/lint-results-debug.txt`)
- `assembleDebug` now produces three ABI-split debug APKs in `app/build/outputs/apk/debug/`:
  `app-armeabi-v7a-debug.apk`, `app-arm64-v8a-debug.apk`, `app-universal-debug.apk`.
- The Gradle log sometimes contains a benign line "The Kotlin Gradle plugin was loaded multiple
  times…" — ignore unless the build fails.

Counting tests from XML if needed:

```powershell
$dom = 0; Get-ChildItem domain\build\test-results\test -Filter TEST-*.xml | ForEach-Object {
  [xml]$x = Get-Content $_.FullName; $dom += [int]$x.testsuite.tests }
$app = 0; Get-ChildItem app\build\test-results\testDebugUnitTest -Filter TEST-*.xml | ForEach-Object {
  [xml]$x = Get-Content $_.FullName; $app += [int]$x.testsuite.tests }
"domain=$dom app=$app total=$($dom + $app)"
```

### What unit tests cover (add tests with every logic change)

- `:domain` (`domain/src/test/...`): Jalali/Hijri calendar accuracy, event parsing/resolution,
  planner queries, anniversary & monthly-anniversary (`ماهگرد`) date math, reminder rules
  (including monthly recurrence), prayer times, age calculator, women's-health cycle math.
- `:app` (`app/src/test/...`, Robolectric): repositories/DataStore round-trips (including
  legacy JSON migration), notification channels, day-number icon rendering, reminder scheduling
  and delivery, settings defaults (`AppSettingsTest` asserts `womenHealthEnabled == false`),
  converter view model, widget marker data.

## 3. On-device instrumentation tests

Device used here: Xiaomi M2006C3LG (Redmi 9C), Android 10/API 29, MIUI 12, 720×1600, 320 dpi.

### 3.1 Prepare the device

```powershell
& $adb shell svc power stayon true
& $adb shell dumpsys power | Select-String "mWakefulness="   # must be Awake
```

- **Screen MUST be awake.** If the screen is off, Compose tests fail with
  `No compose hierarchies` / timeouts.
- Install the debug app + test APK:
  ```powershell
  & $gradle :app:installDebug :app:installDebugAndroidTest $mirror --no-daemon --console=plain
  ```
  With ABI splits Gradle installs the matching split automatically (on Redmi 9C:
  `app-armeabi-v7a-debug.apk`).
- Touch injection is blocked on this device (`INJECT_EVENTS`), and `pm clear` is denied. To
  test a fresh-install state, `adb uninstall ir.azar.debug` then install the debug APK again.
  Note: first cold start right after a fresh install can take ~10 s on this old device while it
  runs dexopt; wait for the UI before taking screenshots.

### 3.2 Run each test class separately

```powershell
foreach ($c in @(
  "ir.azar.AppUiTest",
  "ir.azar.runtime.RuntimeBehaviorTest",
  "ir.azar.ScreenshotTest",
  "ir.azar.NotificationShowcaseTest"
)) {
  Write-Host "== $c"
  & $adb shell am instrument -w -e class $c ir.azar.debug.test/androidx.test.runner.AndroidJUnitRunner |
    Select-String -Pattern "Error in|ComposeTimeout|AssertionError|Tests run|OK \(|Time:|at ir.azar"
}
```

Expected (current baseline, **35 device tests, 0 failures**, plus the 850 ms animated splash on
every activity launch; the splash now shows «آذر» in Noto Nastaliq Urdu):
- `ir.azar.AppUiTest` - 21 tests: calendar header/active date/today, fixed calendar height
  with 10 anniversaries on the selected day + scrollable day card, day board section order
  (events first, then anniversaries/monthly anniversaries and hidden when empty, then
  work/personal/journal), adding a task from the day board, free journal document (insert
  sheet -> checklist -> auto-save), journal library FAB -> new note -> autosave -> card in
  library, inline page drawing (pen button -> swipe stroke -> `page.ink` saved -> eraser ->
  cleared -> done), real on-device PNG/PDF export of a note (magic bytes checked), planner
  tabs/empty states, date converter, settings/version + new accessibility/widget/backup
  controls changing `fontScale` to 1.18, cute calendar widget registered in
  `AppWidgetManager`, calendar tab menu behavior (menu only when already on calendar), prayer
  times screen, summary from notification extra, women's health from menu + logging a day +
  settings back navigation, select-then-open calendar interaction (counts, events,
  anniversaries), monthly anniversary in calendar card and day board, and `برو به` jump +
  `امروز` return.
- `ir.azar.runtime.RuntimeBehaviorTest` - 9 tests: notification channel importance (including
  the separate `ALARMS` channel), date notification, task reminder with done action, **alarm
  card labeled زنگ هشدار with stop + done actions**, real exact-alarm firing -> notification ->
  done, anniversary reminder only on its day, test reminder, pending intents, real period
  check-in notification «بله/نه» and «بله» action logging the period.
- `ir.azar.ScreenshotTest` - 4 tests: seeds demo data and captures **38 screenshots** (see §4);
  one test renders the real `contentView`/`bigContentView` RemoteViews of the date
  notification and asserts the icon views are >= 52 dp (collapsed) / >= 60 dp (expanded);
  another renders the cute calendar widget preview (`29-widget-cute-preview.png`).
- `ir.azar.NotificationShowcaseTest` - 1 test: displays the date notification for visual
  inspection.

Memory/screen note: the device screen may time out mid-run; re-run `svc power stayon true`
before the suite.

## 4. Screenshot workflow (visual review is required)

`ScreenshotTest` writes PNGs to the app's external files dir:

```powershell
& $adb shell svc power stayon true
& $adb shell rm -rf /sdcard/Android/data/ir.azar.debug/files/shots
& $adb shell am instrument -w -e class ir.azar.ScreenshotTest ir.azar.debug.test/androidx.test.runner.AndroidJUnitRunner
$pull = "C:\Users\Hamid\AppData\Local\Temp\opencode\shots-review"
Remove-Item -Recurse -Force $pull -ErrorAction SilentlyContinue
& $adb pull /sdcard/Android/data/ir.azar.debug/files/shots $pull
(Get-ChildItem $pull -Filter *.png).Count   # expected: 38
```

Current 38 files:
`01-calendar`, `01b-calendar-selected-day`, `01c-go-to-date-picker`, `02-day-board-top`,
`03-day-board-journal`, `04-day-board-tasks`, `05-planner-work`, `06-planner-personal`,
`07-planner-journal`, `07b-journal-drawer`, `08-planner-anniversaries`, `09-settings`,
`09-settings-widgets`, `09-settings-backup`, `09-settings-prayer`, `09-settings-health`,
`10-converter`, `11-age-calculator`, `12-work-task-editor`, `13-date-picker`,
`14-time-picker`, `15-journal-book`, `16-journal-insert-sheet`, `16a-journal-ink`,
`16b-journal-editor`, `17-anniversary-editor`, `18-calendar-menu`, `19-prayer-times`,
`20-health`, `21-health-calendar`, `22-health-day-dialog`, `23-calendar-dark`,
`24-day-board-dark`, `25-notification-collapsed`, `26-notification-expanded`,
`27-journal-dark`, `28-journal-editor-dark`, `29-widget-cute-preview`.

Review at minimum:
- every screen your change touched,
- `01-calendar` / `01b-calendar-selected-day` (header shows active date's Gregorian/Hijri;
  bottom card: counts line, «مناسبت‌های روز», then «سالگردها و ماهگردها» only when non-empty),
- `02-day-board-top` (order: hero → «مناسبت‌های تقویم» → «سالگردها و ماهگردها» → work →
  personal → journal),
- `12-work-task-editor` / `17-anniversary-editor` (separate «اعلان» and «زنگ هشدار» switches),
- `07-planner-journal` / `07b-journal-drawer` (new library cards, badges, colored folders/tags,
  scrollable right drawer),
- `15-journal-book` / `16-journal-insert-sheet` / `16a-journal-ink` / `16b-journal-editor`
  (template paper, rich text/checklist, free media stage with dedicated caption strips,
  insert sheet, inline page drawing with the bottom pen strip, inline editor),
- `27-journal-dark` / `28-journal-editor-dark` (smart paper/ink inversion in dark theme),
- `09-settings` (appearance + accessibility «اندازهٔ متن برنامه»/«کنتراست بالا» +
  «شفافیت ویجت تقویم»), `09-settings-widgets`, `09-settings-backup` (backup export/import
  buttons), `09-settings-prayer`, `09-settings-health`,
- `09-settings` also shows the sectioned cards, alarm sound picker and volume slider is
  further down in the settings screenshot set; `29-widget-cute-preview` is the static preview
  layout of the new 4×3 «تقویم شفاف» widget,
- `25-notification-collapsed` / `26-notification-expanded` (actual RemoteViews of the ongoing
  date notification; icon 52/60 dp, date 20 sp),
- dark variants `23-calendar-dark` / `24-day-board-dark` when touching calendar/day board.

Notification shade notes:
- `NotificationShowcaseTest` posts the real date notification (id 1001). The date channel is
  the high-priority silent channel `date_priority` (`IMPORTANCE_HIGH`, `PRIORITY_MAX`, no
  sound/vibration, no `setSilent` group). On this dev device MIUI's notification-noise filter
  hides the debug package after hundreds of test posts, so the deterministic visual check is
  the RemoteViews render in `ScreenshotTest` (`25`/`26`, icon 52/60 dp, normal 16/14/13 sp
  text). `RuntimeBehaviorTest` and `dumpsys notification --noredact` verify the real posted
  notification (`channel=date_priority`, `importance=4`, `priority max`, ongoing, silent).

Notes:
- Screenshot demo data deliberately sets `prayerTimesEnabled = true`,
  `womenHealthEnabled = true`, and adds a monthly anniversary «ماهگرد شروع ورزش» on today's
  Jalali day so the screenshots exercise those UI states. This is **test data only**; fresh
  install defaults still have women's health off (`AppSettingsTest`).
- `ScreenshotTest` waits for text that exists on the new day-board layout (e.g. «دفتر روز» rather
  than «برنامه‌های کاری و درسی», which may now be below the fold in a `LazyColumn`).
- To verify the onboarding/permission page on a fresh install: uninstall/reinstall the debug APK,
  launch `am start -n ir.azar.debug/ir.azar.MainActivity`, wait for the ~10 s first dexopt
  start, screenshot twice a few seconds apart and confirm the themed onboarding page stays up
  (it does not auto-dismiss) and has the warm background (not black). Returning users must not
  see it flash; `MainActivity` waits for DataStore before choosing onboarding vs main UI.

## 5. Release builds and APK deliverables

```powershell
& $gradle assembleRelease bundleRelease $mirror --no-daemon --console=plain
```

Outputs:
- `app/build/outputs/apk/release/app-armeabi-v7a-release-unsigned.apk` (~4.01 MB; 4,199,749 B)
- `app/build/outputs/apk/release/app-arm64-v8a-release-unsigned.apk` (~4.01 MB; 4,202,441 B)
- `app/build/outputs/apk/release/app-universal-release-unsigned.apk` (~4.10 MB; 4,300,377 B)
- `app/build/outputs/bundle/release/app-release.aab` (~7.06 MB; 7,398,446 B)

Debug-signed copies (sideload only) for this round are about 4.11–4.21 MB:
`Azar-1.0.0-armeabi-v7a.apk` 4,313,248 B, `Azar-1.0.0-arm64-v8a.apk` 4,313,244 B,
`Azar-1.0.0-universal.apk` 4,412,068 B. Debug ABI APKs are ~22.45–22.56 MB.

Create installable debug-signed copies (there is no real release keystore in the repo; these are
for sideload/testing only):

```powershell
$rel = "app\build\outputs\apk\release"
$ks  = "C:\Users\Hamid\.android\debug.keystore"
& $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --ks-key-alias androiddebugkey --out "$rel\Azar-1.0.0-armeabi-v7a.apk" `
    "$rel\app-armeabi-v7a-release-unsigned.apk"
& $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --ks-key-alias androiddebugkey --out "$rel\Azar-1.0.0-arm64-v8a.apk" `
    "$rel\app-arm64-v8a-release-unsigned.apk"
& $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --ks-key-alias androiddebugkey --out "$rel\Azar-1.0.0-universal.apk" `
    "$rel\app-universal-release-unsigned.apk"
```

Verify each:

```powershell
foreach ($f in "Azar-1.0.0-armeabi-v7a.apk","Azar-1.0.0-arm64-v8a.apk","Azar-1.0.0-universal.apk") {
  & $apksigner verify --verbose "$rel\$f" | Select-String "Verifies|v2 scheme|v3 scheme"
}
& $aapt dump badging "$rel\Azar-1.0.0-universal.apk" |
  Select-String "^package:|application-label:|^application:|native-code:"
# expected label: application-label:'Azar'
```

Also sanity-check that armv7 has only `lib/armeabi-v7a/**` and arm64 only `lib/arm64-v8a/**`
(universal may include x86/x86_64 as well). Sizes may shift by a few hundred bytes after resource
changes; update exact byte counts in `CHECKLIST.md` / `DECISIONS.md` when they do.

## 6. Launcher icon workflow (if `icon/*.svg` changes)

1. Render the SVG with headless Chrome through an HTML wrapper at exactly 512×512:
   ```html
   <!doctype html><html><body style="margin:0;background:#FBF2E1;overflow:hidden">
   <img src="file:///C:/Users/Hamid/azar/icon/<name>.svg" style="width:100vw;height:100vh;display:block">
   </body></html>
   ```
   `chrome.exe --headless=new --disable-gpu --hide-scrollbars --allow-file-access-from-files
   --window-size=512,512 --virtual-time-budget=8000 --screenshot=master.png file:///...html`
2. Scale `master.png` with `System.Drawing` (HighQualityBicubic) to 108/162/216/324/432 px into
   `drawable-mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi/ic_launcher_foreground.png`.
3. Generate `ic_launcher_monochrome.png` from the same scaled image: alpha 0 where pixel is close
   to cream `#FBF2E1` (`diff <= 12`), otherwise `min(255,(diff-12)*3)`, RGB black.
4. Verify the non-cream content stays within the adaptive visible circle radius ≈ 170.7 px on the
   512 canvas and preview the PNG.
5. Keep adaptive background `#FBF2E1`; do **not** package the SVG. Update icon filename in docs and
   refresh `docs/assets/icon.png` if the docs page is affected.
6. Rebuild debug + release APKs, re-sign copies, and re-run tests.

## 7. Encoding / Persian text

- Use the `read`/`edit`/`write` tools for files containing Persian. PowerShell console output
  shows Persian as `?` or garbled glyphs because of console encoding — that is not necessarily file
  corruption. Verify real corruption by reading the file with the read tool or checking for
  `U+FFFD` in UTF-8:
  ```powershell
  $t = [System.IO.File]::ReadAllText("README.md", [System.Text.Encoding]::UTF8)
  $t.Contains([char]0xFFFD)   # must be False
  ```
- Never write Persian content via PowerShell redirection (`>`, `Set-Content`, `Out-File`).

## 8. Docs & deliverables checklist

When behavior/tests/sizes change, update:
- `README.md` — features, build/install commands, verification table, test counts, APK sizes.
- `DECISIONS.md` — new numbered section explaining design choices (e.g. select-then-open,
  yearly vs monthly anniversaries, onboarding loading state, GitHub Pages).
- `CHECKLIST.md` — mark what was actually verified on device/screenshots vs what remains manual,
  update test counts/screenshot list/APK byte sizes.
- `docs/index.html` — Persian GitHub Pages site (served from `/docs` via
  `.github/workflows/pages.yml`; enable Settings → Pages → Source: GitHub Actions to publish).

Current baseline numbers to keep in sync:
- Unit tests: **156** (100 domain + 56 app)
- Device tests: **35** (21 AppUiTest + 9 RuntimeBehaviorTest + 4 ScreenshotTest + 1 NotificationShowcaseTest)
- Screenshots: **38**
- Lint: **0 errors, 30 warnings**
- Release APKs (unsigned): armv7 4,199,749 B, arm64 4,202,441 B, universal 4,300,377 B; AAB 7,398,446 B
- Design/data/roadmap deliverable: `docs/JOURNAL_SAMSUNG_NOTES.md`

## 9. Troubleshooting

| Symptom | Cause / fix |
| --- | --- |
| `No compose hierarchies` or Compose timeout | Screen went to sleep. Run `adb shell svc power stayon true` and retry. |
| `INJECT_EVENTS` from `adb shell input` | MIUI blocks injected touch/key events; rely on Compose UI tests and screenshot review instead. |
| `pm clear` SecurityException | Use `adb uninstall <pkg>` then reinstall the APK to reset app data. |
| First launch black for ~10 s after fresh install | Device is dexopting; wait for the first frame. The theme window background now matches the app background so it shouldn't flash black. |
| `ComposeTimeout` after UI reorder | A `LazyColumn` item moved below the fold; scroll with `performScrollToNode(hasText(...))` before interacting/asserting, and wait for a top-level title such as «دفتر روز». If a bottom sheet got taller, `performScrollTo()` the target button before clicking it. |
| Activity opened with blank screen for a moment | The animated splash (`SplashScreen`) stays for at least 850 ms while DataStore loads; wait for the main UI in tests/screenshots. Do not remove it to speed tests. |
| Gradle daemon unexpected termination warning | Harmless: rerun the command; `--no-daemon` still forks a single-use daemon. |
| Test fails with stale settings/health data | `AppUiTest` resets settings/planner/health in `@Before`; if you add a test relying on fresh defaults, reset explicitly or uninstall/reinstall. |
| `icon/` file name changed | External sync replaced the provided SVG; regenerate PNGs from the current file (see §6) and update docs filename/size. |
| New Persian text broken in source | Restore/re-edit with `edit` tool using UTF-8 and check `U+FFFD`. |
