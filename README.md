# تقویم و اذان (TimeIr)

یک برنامهٔ اندرویدی فارسی برای کاربران ایرانی: تقویم شمسی/میلادی/قمری، اوقات شرعی و
اذان، اعلان دائمی تاریخ امروز و ویجت‌های صفحهٔ اصلی.

## فناوری

- Kotlin + Jetpack Compose (Material 3)، تک‌اکتیویتی، Navigation Compose
- minSdk 26، targetSdk/compileSdk 35
- Jetpack Glance (ویجت‌ها)، DataStore (تنظیمات)
- کتابخانهٔ اذان `com.batoulapps.adhan:adhan:1.2.1`
- Gradle Kotlin DSL + version catalog (`gradle/libs.versions.toml`)

## ساخت و اجرا

پیش‌نیاز: JDK 17+، Android SDK با **platform 35** و **build-tools 35.0.0**، و دسترسی
به Google Maven (یا mirror).

```bash
# از ریشهٔ پروژه (C:\Users\Saba\timeir-app)
./gradlew assembleDebug          # ساخت APK دیباگ
./gradlew testDebugUnitTest      # تست‌های واحد ماژول app
./gradlew lintDebug              # lint
./gradlew :domain:test           # تست فقط ماژول دامنه (بدون نیاز به SDK)
./gradlew test                   # همهٔ تست‌ها (domain + app)
```

نصب APK دیباگ:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### اگر Google Maven در دسترس نبود

`settings.gradle.kts` یک پرچم اختیاری دارد که مخزن Google را با یک mirror جایگزین
می‌کند (پیش‌فرض: استفاده از `dl.google.com`):

```bash
./gradlew assembleDebug -PgoogleMavenMirror=https://maven.aliyun.com/repository/google
```

برای محیط‌هایی که Android SDK ندارند، ماژول `:app` را می‌توان کاملاً حذف کرد:

```bash
./gradlew -PskipAndroid=true :domain:test
```

### وضعیت تأیید در این محیط

| مورد | وضعیت |
| --- | --- |
| `:app:assembleDebug` | ✅ اجرا شده؛ APK ساخته می‌شود (`app/build/outputs/apk/debug/app-debug.apk`) |
| `testDebugUnitTest` + `:domain:test` | ✅ ۸۳ تست یکتا (۵۵ دامنه + ۲۸ اپ)، ۱۱۱ اجرا، بدون شکست (JUnit4 + Robolectric) |
| `lintDebug` | ✅ «No issues found» (۰ خطا، ۰ هشدار) |
| اجرا روی دستگاه/شبیه‌ساز | ❌ **تأیید نشده** — هیچ دستگاه یا emulator در دسترس نبود |

موارد دستگاه‌محور (پخش اذان با صفحهٔ خاموش، ریبوت، اعلان دائمی، ویجت‌ها، مجوزها روی
Android 13/14/15، بهینه‌سازی باتری OEM) در `CHECKLIST.md` فهرست شده و **باید دستی
آزمایش شوند**.

## چه چیزهایی باید دستی فراهم کنید

1. **صدای اذان**: فایل `app/src/main/res/raw/azan.wav` یک placeholder (سکوت) است.
   فایل اذان خود را جایگزین کنید (مثلاً `azan.mp3` را در `res/raw` بگذارید؛ نام منبع
   `R.raw.azan` بر اساس نام فایل بدون پسوند است، پس هر پسوندی کار می‌کند). برنامه در
   نبود/نادرستی فایل کرش نمی‌کند.
2. **فونت**: Vazirmatn (Regular/Bold/Medium) از قبل در `res/font` باندل شده است؛ اگر
   می‌خواهید آن را به‌روز کنید، فایل‌های TTF را جایگزین کنید.
3. **بازبینی رویدادهای قمری**: فهرست کامل در `docs/EVENTS_TO_VERIFY.md`. تاریخ‌های قمری
   را با تقویم رسمی کشور مقابله کنید.

## ساختار پروژه

```
timeir-app/
├── domain/            ← لایهٔ دامنهٔ خالص Kotlin/JVM (بدون اندروید)
│   └── src/main/kotlin/ir/timeir/domain/
│       ├── calendar/     تقویم شمسی/قمری
│       ├── prayer/       محاسبهٔ اوقات شرعی (adhan + روش تهران)
│       ├── event/        مدل و حل‌کنندهٔ رویدادها
│       ├── city/         مدل، جستجو و پارس شهرها
│       └── format/       ارقام فارسی، فرمت تاریخ، نرمال‌سازی متن
├── app/               ← اپلیکیشن اندروید
│   └── src/main/
│       ├── assets/       cities.json و events/events.json
│       ├── res/          strings (فارسی)، فونت، صدا، آیکون، ویجت‌ها
│       └── kotlin/ir/timeir/
│           ├── data/       SettingsRepository، Events/Cities، PrayerTimesProvider
│           ├── ui/         صفحات (تقویم، تبدیل، اوقات، تنظیمات، onboarding)، theme
│           ├── widget/     ویجت‌های Glance
│           ├── alarm/      زمان‌بند AlarmManager، Receiverها، AzanService
│           ├── notification/ کانال‌ها، اعلان تاریخ، آیکون پویا
│           └── di/         AppContainer (تزریق دستی)
├── docs/EVENTS_TO_VERIFY.md
├── DECISIONS.md
└── CHECKLIST.md
```

## معماری

- لایهٔ دامنه خالص است و فقط به Maven Central وابسته است (بدون `android.*`).
- جریان داده یک‌طرفه: ViewModel + StateFlow.
- تزریق وابستگی دستی با `AppContainer` (به Hilt نیاز نیست؛ دلیل در DECISIONS.md).
- رابط کاربری کاملاً فارسی و راست‌به‌چپ، با ارقام فارسی (۰-۹) در همه‌جا.
- روی Android 13+ زبان خود برنامه به فارسی پین می‌شود (`android:localeConfig`) تا
  ویجت‌ها و اعلان‌ها هم حتی روی گوشی با زبان غیرفارسی RTL چیده شوند؛ در Compose جهت
  چیدمان در `TimeIrTheme` مستقل از زبان سیستم اجباری RTL است.


## نکته دربارهٔ اذان و زمان‌بندی

- اذان با `setExactAndAllowWhileIdle` برای همهٔ نمازهای فعالِ امروز و فردا زمان‌بندی
  می‌شود و با تغییر شهر/تنظیمات/تاریخ/منطقهٔ زمانی/بوت دوباره زمان‌بندی می‌شود.
- ایران از ۲۰۲۲ بدون DST است؛ همهٔ محاسبات از `Asia/Tehran` استفاده می‌کنند.
- هر تغییری که اوقات را عوض کند (شهر، روش، مذهب عصر، آفست، صدا، فعال/غیرفعال) از یک
  مسیر مشترک (`AppContainer.refreshDerivedState`) عبور می‌کند: زمان‌بندی اذان، اعلان
  دائمی تاریخ و هر سه ویجت هم‌زمان به‌روز می‌شوند تا هیچ‌جا مقدار کهنه نماند.
- پس از نیمه‌شب، صفحهٔ اوقات شرعی هم بدون بستن برنامه به روز بعد می‌رود (تاریخ مبنای
  محاسبه در `PrayerViewModel` با تغییر روز دوباره محاسبه می‌شود).

