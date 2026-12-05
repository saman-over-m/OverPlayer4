# OverPlayer — GitHub Actions APK Build

این بسته برای آپلود مستقیم محتویات پوشه `OverPlayer` در مخزن جدید GitHub آماده شده است.

## ساخت APK

1. تمام محتویات این پوشه را در ریشه مخزن GitHub آپلود کنید (خود پوشه‌ی والد را داخل مخزن تو در تو نکنید).
2. وارد زبانه **Actions** شوید.
3. گردش‌کار **OverPlayer Android Build** را انتخاب کنید.
4. روی **Run workflow** بزنید.
5. پس از سبز شدن اجرا، از پایین صفحه بخش **Artifacts** فایل `OverPlayer-debug-apk` را دانلود کنید.
6. APK داخل ZIP خروجی قرار دارد.

با هر push به شاخه `main` یا `master` نیز ساخت خودکار اجرا می‌شود.

## اصلاحات ساخت GitHub Actions

- مسیر `sdkmanager` به‌صورت خودکار زیر Android SDK پیدا می‌شود و به `GITHUB_PATH` اضافه می‌شود؛ مسیر قدیمی و ثابت `tools/bin` فرض نشده است.
- بسته‌های `platform-tools`، `platforms;android-35` و `build-tools;35.0.0` به‌صورت مستقیم نصب می‌شوند؛ نصب legacy package به نام `tools` انجام نمی‌شود.
- ساخت با JDK 17 و Gradle 8.9 اجرا می‌شود و `testDebugUnitTest` و `assembleDebug` هر دو اجرا می‌شوند.

## نکته درباره PlaybackService

در سورس مبنای این بسته، هیچ ارجاعی به `MEDIA_TYPE_FOLDER_MIXED` وجود ندارد (در هر دو ZIP موجود جست‌وجو شد). بنابراین اصلاح نام آن enum در این نسخه قابل اعمال نبود و عمداً کد حدسی به PlaybackService اضافه نشده است. اگر این ثابت در سورس دیگری مدنظر بوده، باید همان فایل/نسخه به‌عنوان مبنا ارائه شود.
