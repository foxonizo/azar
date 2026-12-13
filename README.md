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

پیش‌نیاز: JDK 17+، Android SDK (پلتفرم 35)، و دسترسی به Google Maven.

```bash
# از ریشهٔ پروژه (C:\Users\Saba\timeir-app)
./gradlew assembleDebug          # ساخت APK دیباگ
./gradlew testDebugUnitTest      # تست‌های واحد
./gradlew lintDebug              # lint
./gradlew :domain:test           # تست فقط ماژول دامنه (بدون نیاز به SDK)
```

نصب APK دیباگ:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> در محیط توسعهٔ فعلی، Google Maven (`dl.google.com/android/...`) و Android SDK در
> دسترس نبودند؛ بنابراین **ماژول اندرویدی اینجا ساخته نشده است** و دستورهای بالا باید
> روی سیستم شما اجرا شوند. ماژول `:domain` (تمام منطق تقویم/اذان/فرمت) همین‌جا با
> `./gradlew -PskipAndroid=true :domain:test` ساخته و **۵۲ تست آن با موفقیت اجرا شده است**.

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

## نکته دربارهٔ اذان و زمان‌بندی

- اذان با `setExactAndAllowWhileIdle` برای همهٔ نمازهای فعالِ امروز و فردا زمان‌بندی
  می‌شود و با تغییر شهر/تنظیمات/تاریخ/منطقهٔ زمانی/بوت دوباره زمان‌بندی می‌شود.
- ایران از ۲۰۲۲ بدون DST است؛ همهٔ محاسبات از `Asia/Tehran` استفاده می‌کنند.
