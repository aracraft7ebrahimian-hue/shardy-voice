# Shardy Voice (صدای شاردی)

**دکمه شناور تبدیل صدای فارسی (و انگلیسی) به متن، کاملاً آفلاین و اوپن‌سورس برای اندروید**  
**Open-Source Offline Floating Persian & English Speech-to-Text Overlay for Android**

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-00E5C4.svg)](LICENSE)
[![Android API](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-8B5CF6.svg)]()
[![ABI](https://img.shields.io/badge/ABI-arm64--v8a-22D3EE.svg)]()

![Shardy Voice Screen Overview](docs/screenshots/shardy_voice_screens.svg)

---

## معرفی (فارسی)

**صدای شاردی (Shardy Voice)** یک اپلیکیشن اندرویدی سبک، رایگان و اوپن‌سورس (تحت مجوز **Apache 2.0**) است که یک **آیکون شناور** کوچک و زیبا با لوگوی شاردی روی تمام برنامه‌های گوشی نمایش می‌دهد. هرجا در گوشی باشید (تلگرام، واتساپ، یادداشت، مرورگر یا هر برنامه دیگر):

1. روی آیکون شناور ضربه بزنید.
2. صحبت کنید؛ موج صدای زنده و متن صحبت شما هم‌زمان و بدون اینترنت داخل حباب کنار آیکون تایپ می‌شود.
3. دوباره ضربه بزنید یا چند ثانیه سکوت کنید؛ ضبط تمام می‌شود، متن نهایی **خودکار در کلیپ‌بورد کپی** شده و پیام **«کپی شد، بچسبان و بفرست»** نمایش داده می‌شود.

### ویژگی‌های کلیدی
- **۱۰۰٪ آفلاین و امن:** هیچ صدا، متن یا آمار استفاده‌ای از گوشی خارج نمی‌شود؛ در حالت هواپیما کامل کار می‌کند. تنها ارتباط اینترنتی، دانلود اولیه و اختیاری فایل مدل از منبع رسمی Hugging Face با نمایش حجم و منبع قبل از دانلود است.
- **آیکون شناور هوشمند:** قابل کشیدن به هر جای صفحه با چسبیدن نرم به لبه، پنهان کردن موقت با کشیدن به علامت `×` پایین صفحه (قابل بازگشت از اعلان)، منوی نگه داشتن طولانی (تاریخچه، تنظیمات، بستن آیکون) و اعلان دائمی کوچک با دکمه توقف سرویس.
- **مصرف باتری صفر در حالت عادی:** وقتی در حال ضبط نیستید، میکروفون بسته است و هیچ پردازشی اجرا نمی‌شود؛ مدل پس از پایان ضبط آزاد می‌شود تا روی گوشی‌های **۴ گیگابایت رم** کاملاً روان باشد.
- **تاریخچه محلی با تاریخ شمسی:** جستجو، کپی دوباره با یک کلیک، اشتراک‌گذاری، حذف تکی و حذف کلی واقعی از دیتابیس Room.
- **تنظیمات کامل:** اندازه آیکون، شفافیت، انتخاب زبان (**فارسی** یا **انگلیسی**)، مدت سکوت برای پایان خودکار (`۲` تا `۶` ثانیه)، روشن/خاموش کردن کپی خودکار و اندازه فونت حباب متن.
- **راه‌اندازی سه‌مرحله‌ای فارسی در اولین اجرا:** دانلود مدل قابل ادامه + راهنمای اجازه‌ها با دکمه مستقیم تنظیمات + تست کوتاه ضبط زنده.

### مدل‌ها، حجم، منبع و حداقل رم
هیچ مدلی داخل APK نیست (حجم دقیق APK بدون مدل: **۳٫۵۹ مگابایت (`3,762,337` بایت)**). مدل‌ها در اولین اجرا با **دانلودر قابل ادامه (HTTP Range Resume)** از منبع رسمی دریافت می‌شوند:

| فایل مدل | منبع رسمی | حجم دانلود | مجوز |
| --- | --- | --- | --- |
| صدای فارسی (`fa.tzf.gz`) | `huggingface.co/TelegramMessenger/TinyASR` | **۳۴٫۲ مگابایت** (`35,815,690` بایت) | Apache 2.0 |
| تشخیص گفتار (`silero_vad.onnx.gz`) | `huggingface.co/TelegramMessenger/TinyASR` | **۱٫۸ مگابایت** (`1,936,861` بایت) | MIT |
| صدای انگلیسی اختیاری (`en-es-it-pt.tzf.gz`) | `huggingface.co/TelegramMessenger/TinyASR` | **۳۰٫۷ مگابایت** (`32,201,841` بایت) | Apache 2.0 |

- **حداقل رم پیشنهادی:** ۲ تا ۴ گیگابایت رم (مصرف رم هنگام ضبط حدود ۱۰۰ مگابایت؛ هنگام بیکاری نزدیک به صفر)
- **اندروید مورد نیاز:** اندروید ۸٫۰ (`API 26`) به بالا با پردازنده ۶۴ بیتی (`arm64-v8a`)

### اجازه‌های لازم
- **`SYSTEM_ALERT_WINDOW` (نمایش روی برنامه‌های دیگر):** فقط برای نمایش دکمه شناور روی سایر برنامه‌ها؛ هنگام روشن کردن آیکون درخواست می‌شود.
- **`RECORD_AUDIO` (میکروفون):** فقط هنگام ضبط صدا استفاده می‌شود و هیچ صدایی به بیرون ارسال نمی‌شود.
- **`FOREGROUND_SERVICE` / `POST_NOTIFICATIONS`:** برای اعلان کوچک کنترل سرویس شناور و دکمه توقف سریع.
- **`INTERNET`:** صرفاً برای دانلود اولیه فایل‌های مدل از Hugging Face با تأیید کاربر.

### روش نصب
1. فایل امضاشده [`releases/ShardyVoice-v1.0-arm64.apk`](releases/ShardyVoice-v1.0-arm64.apk) را از صفحه [Releases](https://github.com/aracraft7ebrahimian-hue/shardy-voice/releases) دانلود و نصب کنید.
2. در اولین اجرا، راهنمای ۳ مرحله‌ای را دنبال کنید (دانلود مدل ۳۶ مگابایتی، فعال‌سازی دو اجازه و تست کوتاه ضبط).

---

## English Overview

**Shardy Voice** is a lightweight, privacy-first, open-source (**Apache 2.0**) Android floating speech-to-text overlay app powered by **TinyASR** and **Silero VAD**, running **100% offline on-device** (`arm64-v8a`, optimized for 4 GB RAM phones).

- **Tap anywhere over any app:** Tap the floating Shardy button → speak in **Persian** (or optional **English**) → watch real-time waveform & live transcription bubble → tap again or pause briefly → text is automatically copied to your clipboard and saved to local Room history with Jalali timestamps.
- **Zero idle battery drain:** Audio capture and ASR models are completely closed and unloaded when not actively recording.
- **Zero telemetry / Airplane-mode ready:** No audio, text, or analytics ever leave the phone. Internet is only used once when the user downloads models from `huggingface.co/TelegramMessenger/TinyASR` with resumable HTTP Range support.
- **No models bundled inside APK:** Release APK size without models is **3.59 MiB (`3,762,337` bytes)**.

### Project Structure (Contributor-Friendly)
```text
shardy-voice/
├── native/jni/tinyasr_jni.c               # JNI bridge to Rust TinyASR library
├── scripts/build-native.sh                # arm64-v8a NDK + Rust build script
├── app/src/main/
│   ├── jniLibs/arm64-v8a/libtinyasr_jni.so
│   └── java/com/shardy/voice/
│       ├── core/                          # Config, PersianFormat, JalaliCalendar, DataStore, Room DB
│       ├── model/                         # Resumable HTTP Range downloader for fa / en / VAD packs
│       ├── engine/                        # 16 kHz mono AudioRecord + TinyASR offline engine
│       ├── floating/                      # WindowManager overlay Service, waveform View, silence detector, clipboard
│       └── ui/                            # Dark navy RTL Compose UI (Onboarding, Home, History, Settings, About)
└── app/src/test/java/com/shardy/voice/    # JUnit tests (silence auto-stop, clipboard, history search)
```

### Build from Source
**Prerequisites:** JDK 17, Android SDK 35 (and Rust + Android NDK r28 only if rebuilding `libtinyasr_jni.so`).

```bash
git clone https://github.com/aracraft7ebrahimian-hue/shardy-voice.git
cd shardy-voice

# Optional: rebuild arm64-v8a native TinyASR library
# ./scripts/build-native.sh

# Run unit tests, lint, and R8-minified Release APK build
./gradlew testDebugUnitTest lintVitalRelease assembleRelease
```

The built APK will be located at `app/build/outputs/apk/release/app-release.apk`.

### License
Released under the [Apache License 2.0](LICENSE).
