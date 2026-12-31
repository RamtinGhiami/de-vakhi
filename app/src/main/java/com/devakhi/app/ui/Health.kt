package com.devakhi.app.ui

import com.devakhi.app.core.localText

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.devakhi.app.engine.AlarmScheduler
import com.devakhi.app.engine.Notifications

/** One thing the phone has to allow. It is fixed with a [permission] dialog or else in the [action] screen. */
data class HealthItem(
    val id: String,
    val title: String,
    val why: String,
    val fixed: Boolean,
    /** Without it the alarm may stay silent or invisible. */
    val critical: Boolean,
    val action: Intent? = null,
    val permission: String? = null,
)

/** A setting of the phone's maker. An app cannot read these, so they are never counted as problems. */
data class HealthGuide(val title: String, val steps: String, val screens: List<Intent>)

object Health {
    fun items(context: Context): List<HealthItem> = listOfNotNull(
        notifications(context), doNotDisturb(context), fullScreen(context), exactAlarms(context), battery(context),
        overlay(context),
    )

    fun problems(context: Context): List<HealthItem> = items(context).filter { it.critical && !it.fixed }

    /** Opens the first of [screens] that exists on this phone, else the app's page in the settings. */
    fun open(context: Context, screens: List<Intent>) {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))
        for (intent in screens + details) {
            try {
                context.startActivity(intent)
                return
            } catch (e: RuntimeException) {
                // Not found, or not open to other apps: both are common for the makers' own screens.
                Log.w("Health", "cannot open $intent", e)
            }
        }
    }

    private fun notifications(context: Context): HealthItem {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(Notifications.CHANNEL_RING)
        val granted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        val enabled = manager.areNotificationsEnabled()
        val loud = channel == null || channel.importance >= NotificationManager.IMPORTANCE_HIGH
        val screen = if (enabled && !loud) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_CHANNEL_ID, Notifications.CHANNEL_RING)
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        }
        return HealthItem(
            id = "notifications",
            title = localText("اعلان‌ها", "Notifications"),
            why = if (enabled && !loud) {
                localText("اعلان «زنگ» کم‌اهمیت شده. اهمیتش رو بالا ببر تا صفحهٔ زنگ باز بشه.", "Raise alarm notification importance to show the alarm screen.")
            } else {
                localText("صفحهٔ زنگ از راه اعلان باز می‌شه. بدونش ممکنه فقط صدا بشنوی.", "Allow notifications to show the alarm screen.")
            },
            fixed = granted && enabled && loud,
            critical = true,
            action = screen.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
            permission = if (granted) null else Manifest.permission.POST_NOTIFICATIONS,
        )
    }

    /** Only what is on right now; a schedule that starts later cannot be read. */
    private fun doNotDisturb(context: Context): HealthItem {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Reading the policy may need an access that the app does not ask for.
        val categories = runCatching {
            if (Build.VERSION.SDK_INT >= 30) {
                manager.consolidatedNotificationPolicy?.priorityCategories
            } else {
                manager.notificationPolicy?.priorityCategories
            }
        }.getOrNull()?.takeIf { Build.VERSION.SDK_INT >= 28 }
        return HealthItem(
            id = "dnd",
            title = localText("مزاحم نشوید", "Do Not Disturb"),
            why = localText("الان «مزاحم نشوید» صدای زنگ رو قطع می‌کنه. خاموشش کن یا توش به زنگ‌ها اجازه بده.", "Allow alarms through Do Not Disturb."),
            fixed = !mutesAlarms(manager.currentInterruptionFilter, categories),
            critical = true,
            action = Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS),
        )
    }

    /** [priorityCategories] is null where it cannot be read. */
    internal fun mutesAlarms(filter: Int, priorityCategories: Int?): Boolean = when (filter) {
        NotificationManager.INTERRUPTION_FILTER_NONE -> true
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> priorityCategories != null &&
            priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS == 0
        else -> false
    }

    private fun fullScreen(context: Context): HealthItem? {
        if (Build.VERSION.SDK_INT < 34) return null
        return HealthItem(
            id = "fullscreen",
            title = localText("نمایش تمام‌صفحه", "Full screen"),
            why = localText("تا زنگ روی صفحهٔ قفل باز بشه، نه فقط یه اعلان کوچیک.", "Show alarms over the lock screen."),
            fixed = context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
            critical = true,
            action = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri(context)),
        )
    }

    /** Newer versions give this to alarm apps by themselves, older ones do not have it. */
    private fun exactAlarms(context: Context): HealthItem? {
        if (Build.VERSION.SDK_INT < 31 || Build.VERSION.SDK_INT > 32) return null
        return HealthItem(
            id = "exact",
            title = localText("زنگ سر وقت", "Exact alarms"),
            why = localText("بدون این اجازه، اندروید زنگ رو دیرتر می‌زنه.", "Without this permission alarms may be late."),
            fixed = AlarmScheduler.canSchedule(context),
            critical = true,
            action = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context)),
        )
    }

    @SuppressLint("BatteryLife")
    private fun battery(context: Context) = HealthItem(
        id = "battery",
        title = localText("معاف از صرفه‌جویی باتری", "Battery optimization"),
        why = localText("تا گوشی نصف شب برنامه رو برای صرفه‌جویی نبنده.", "Keep the app running overnight."),
        fixed = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName),
        // Plain Android lets alarms through anyway; these makers' battery savers are known to close apps.
        critical = maker() != null,
        action = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context)),
    )

    private fun overlay(context: Context) = HealthItem(
        id = "overlay",
        title = localText("نمایش روی برنامه‌های دیگه", "Display over other apps"),
        why = localText("تا وقتی گوشی دستته هم صفحهٔ زنگ باز بشه و اگه ازش بیرون رفتی، برگرده.", "Bring the alarm to the front even while using another app."),
        fixed = Settings.canDrawOverlays(context),
        critical = false,
        action = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri(context)),
    )

    private fun packageUri(context: Context): Uri = Uri.fromParts("package", context.packageName, null)

    private enum class Maker { XIAOMI, HUAWEI, SAMSUNG, OPPO, VIVO }

    private fun maker(): Maker? {
        val names = listOf(Build.MANUFACTURER, Build.BRAND).map { it.orEmpty().lowercase() }
        return when {
            names.any { it in setOf("xiaomi", "redmi", "poco") } -> Maker.XIAOMI
            names.any { it in setOf("huawei", "honor") } -> Maker.HUAWEI
            names.any { it == "samsung" } -> Maker.SAMSUNG
            names.any { it in setOf("oppo", "realme", "oneplus") } -> Maker.OPPO
            names.any { it in setOf("vivo", "iqoo") } -> Maker.VIVO
            else -> null
        }
    }

    /** What to set by hand on this maker's phones; empty for the others. */
    fun guides(context: Context): List<HealthGuide> = when (maker()) {
        Maker.XIAOMI -> listOf(
            HealthGuide(
                localText("اجرای خودکار (Autostart)", "Autostart"),
                localText("«د وخی!» رو توی فهرست پیدا کن و روشنش کن.", "Enable De Vakhi in the list."),
                listOf(
                    screen("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                ),
            ),
            HealthGuide(
                localText("نمایش روی صفحهٔ قفل", "Lock screen"),
                localText("این دو تا رو روشن کن: «نمایش روی صفحهٔ قفل» و «باز کردن پنجرهٔ جدید هنگام اجرا در پس‌زمینه».", "Allow lock-screen display and opening windows in the background."),
                listOf(
                    screen("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                        .putExtra("extra_pkgname", context.packageName),
                ),
            ),
        )
        Maker.HUAWEI -> listOf(
            HealthGuide(
                localText("راه‌اندازی برنامه (App launch)", "App launch"),
                localText("«د وخی!» رو از حالت خودکار دربیار و هر سه گزینهٔ دستی رو روشن کن.", "Disable automatic management and enable all three manual options."),
                listOf(
                    screen("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                    screen("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                    screen("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
                ),
            ),
        )
        Maker.SAMSUNG -> listOf(
            HealthGuide(
                localText("برنامه‌های در حال خواب", "Sleeping apps"),
                localText("توی بخش باتری، «محدودیت‌های استفاده در پس‌زمینه» رو باز کن و «د وخی!» رو به «برنامه‌هایی که هرگز نمی‌خوابند» اضافه کن.", "In Battery settings add De Vakhi to Never sleeping apps."),
                listOf(
                    screen("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
                    screen("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
                ),
            ),
        )
        Maker.OPPO -> listOf(
            HealthGuide(
                localText("اجرای خودکار (Auto launch)", "Auto launch"),
                localText("اجرای خودکار و فعالیت در پس‌زمینه رو برای «د وخی!» روشن کن.", "Enable auto launch and background activity for De Vakhi."),
                listOf(
                    screen("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                    screen("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                    screen("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                    screen("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
                ),
            ),
        )
        Maker.VIVO -> listOf(
            HealthGuide(
                localText("اجرا در پس‌زمینه (Autostart)", "Background autostart"),
                localText("«د وخی!» رو توی فهرست پیدا کن و روشنش کن.", "Enable De Vakhi in the list."),
                listOf(
                    screen("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                    screen("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                ),
            ),
        )
        null -> emptyList()
    }

    private fun screen(app: String, activity: String) = Intent().setComponent(ComponentName(app, activity))
}
