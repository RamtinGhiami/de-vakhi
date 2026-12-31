package com.devakhi.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.devakhi.app.BuildConfig
import com.devakhi.app.core.localText
import com.devakhi.app.ui.design.SecondaryButton

internal const val SITE = "https://ramtinghiami.github.io/de-vakhi/"
internal const val REPO = "https://github.com/RamtinGhiami/de-vakhi"
internal val introduction get() = if (BuildConfig.BAZAAR) SITE + "about/" else SITE
internal val contribution get() = if (BuildConfig.BAZAAR) REPO + "/issues" else REPO

@Composable
internal fun ProjectLinks() {
    val context = LocalContext.current
    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(context, localText("مرورگر در دسترس نیست", "No browser available"), Toast.LENGTH_LONG).show()
        }
    }
    SecondaryButton(localText("معرفی د وخی!", "About De Vakhi"), { open(introduction) }, Modifier.fillMaxWidth())
    SecondaryButton(localText("همکاری در گیت‌هاب", "Contribute on GitHub"), { open(contribution) }, Modifier.fillMaxWidth())
    SupportNote(localText("گزارش‌ها و پیشنهادهای گیت‌هاب عمومی‌اند. اطلاعات شخصی یا فایل پشتیبان را ارسال نکنید.", "GitHub issues are public. Do not post personal data or backups."))
}

@Composable
internal fun PrivacyButton() {
    var visible by remember { mutableStateOf(false) }
    val title = localText("حریم خصوصی و دسترسی‌ها", "Privacy and permissions")
    TextButton(onClick = { visible = true }) { Text(title) }
    if (!visible) return
    AlertDialog(
        onDismissRequest = { visible = false },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(localText(
                    """د وخی! برای زنگ، به حساب نیاز ندارد. زنگ‌ها، تنظیمات، متن، سابقه، امتیاز، بارکد و صدای انتخابی در فضای خصوصی برنامه روی دستگاه ذخیره می‌شوند. داده‌های لازم برای زنگ پس از روشن شدن گوشی، پیش از اولین باز کردن قفل هم در دسترس برنامه‌اند.

زنگ دقیق، اعلان، اجرای پس از راه‌اندازی، سرویس فعال، روشن نگه داشتن دستگاه و لرزش برای اجرای زنگ‌اند. نمایش تمام‌صفحه، نمایش روی برنامه‌های دیگر و معافیت باتری برای نمایان شدن و ادامهٔ زنگ استفاده می‌شوند. با اجازهٔ نمایش روی برنامه‌ها، صفحهٔ زنگ ممکن است در زمان زنگ دوباره روی صفحه برگردد. دسترسی‌ها را در تنظیمات اندروید مدیریت کنید.

مأموریت‌های اختیاری از حرکت، نور، قدم‌شمار یا دوربین استفاده می‌کنند. بارکد و تصویر مرجع روی گوشی پردازش می‌شوند. عکس مرجع ذخیره می‌شود. در شنا و اسکات، فیلم ذخیره یا برای تحلیل ارسال نمی‌شود. Google ML Kit می‌تواند مشخصات فنی دستگاه، نسخهٔ برنامه، شناسهٔ نصب و آمار عملکرد و استفاده را برای عیب‌یابی به Google ارسال کند. برای ضبط صدا، ضبط‌کنندهٔ انتخابی دستگاه باز می‌شود و فایل بازگشتی کپی می‌شود.

آب‌وهوا اختیاری است. جست‌وجو، نام شهر و دریافت پیش‌بینی، مختصات شهر انتخاب‌شده را به Open-Meteo می‌فرستد. موقعیت GPS خوانده نمی‌شود. این قابلیت را در تنظیمات خاموش کنید.

با عضویت اختیاری در رتبه‌بندی، نام مستعار، رنگ نمایه، زمان شروع زنگ‌های موفق این هفته، تعداد تعویق و سطح مأموریت‌ها برای محاسبهٔ امتیاز به سرور د وخی در Cloudflare ارسال می‌شوند. سرویس‌ها نشانی اینترنتی درخواست را می‌بینند. نام مستعار، رنگ، رتبه، تاریخ عضویت و آمار امتیاز و بیداری عمومی است. زمان دقیق و کلید حساب عمومی نیست. کلید دسترسی روی دستگاه نگهداری می‌شود.

اطلاعات رتبه‌بندی تا حذف نمایه روی سرور می‌ماند. پیش از پاک کردن برنامه یا داده‌های آن، در بخش رتبه گزینهٔ خروج و حذف نمایه را بزنید و نتیجه را بررسی کنید. پاک کردن برنامه به‌تنهایی نمایه را حذف نمی‌کند و ممکن است کلید دسترسی از دست برود.

پشتیبان شامل تنظیمات، سابقه و زنگ‌ها از جمله متن و بارکد است. فایل رمزگذاری نشده و در محل انتخابی شماست. آن را خصوصی نگه دارید. کارت پیشرفت و دعوت تنها با انتخاب شما به برنامهٔ مقصد تحویل می‌شوند. پاک کردن داده‌های برنامه، فایل‌های داخل برنامه را حذف می‌کند. نسخه‌های صادرشده و فایل‌های ضبط‌کننده را جداگانه حذف کنید.""",
                    """De Vakhi requires no account for alarms. Alarms, settings, messages, history, scores, barcodes and selected sounds are stored in private app storage. Alarm data can be available before first unlock after restart.

Exact alarms, notifications, boot, foreground service, wake lock and vibration support ringing. Full screen, display over other apps and battery exemptions help show and sustain alarms. The alarm may return over other apps while ringing. Manage access in Android settings.

Optional missions use motion, light, step detection or camera. Barcodes and reference photos are processed locally. Reference photos are saved. Push-ups and squats do not record or upload video. Google ML Kit may send device and app details, installation IDs, performance and usage metrics to Google for diagnostics. Recording opens your chosen recorder and copies the returned audio.

Weather is optional. Open-Meteo receives your search and selected city coordinates, not GPS. Disable weather in Settings.

Joining the leaderboard sends your nickname, avatar color, successful alarm times this week, snooze counts and mission levels to De Vakhi on Cloudflare. Services receive request IPs. Your nickname, avatar, rank, join date and score and wake statistics are public. Exact times and account keys are private. The access key stays on your device.

Leaderboard data remains until profile deletion. Use Rank to leave and delete your profile before uninstalling or clearing data. Confirm success. Uninstalling alone does not delete your profile and may lose your access key.

Unencrypted backups contain settings, history, alarms, messages and barcodes. Keep them private. Sharing sends a card or invitation to your chosen app. Clearing app storage removes local data. Delete exported copies and recorder files separately.""",
                ))
            }
        },
        confirmButton = { TextButton(onClick = { visible = false }) { Text(localText("بستن", "Close")) } },
    )
}
