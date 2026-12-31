# مشارکت در د وخی!

برای گزارش خطا، مدل گوشی، نسخهٔ اندروید، نسخهٔ برنامه و مراحل بازتولید را در [Issues](https://github.com/RamtinGhiami/de-vakhi/issues) بنویسید. پیش از ارسال تصویر، اطلاعات شخصی را بپوشانید. کلید امضا، توکن، عکس مرجع یا فایل پشتیبان را ارسال نکنید.

برای تغییر کد، پروژه را Fork کنید و در یک شاخهٔ تازه تغییر بدهید. با JDK 17 و Android SDK 36 دستور زیر را اجرا کنید.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

برای بررسی مسیرهای مخصوص کافه‌بازار، همین دستور را با گزینهٔ `-Pbazaar=true` اجرا کنید. برای مشارکت به کلید امضای انتشار نیاز ندارید.

تغییرها را با توضیح رفتار قبلی، رفتار جدید و تست‌های انجام‌شده در Pull Request به شاخهٔ main بفرستید. تغییرهای سایت در شاخهٔ gh-pages هستند. اجرای تست‌های خودکار روی درخواست‌های خارجی نیازمند تأیید مالک است. بررسی نهایی و ادغام با مالک پروژه است.

# Contributing

Fork the repository, create a branch, run the checks above and open a pull request. Include reproduction steps and tests. Use main for Android and server changes, gh-pages for the website. Do not share secrets, backups or personal photos. The owner approves external workflow runs and decides what to merge.
