package com.devakhi.app.missions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.devakhi.app.R
import com.devakhi.app.core.Fa
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType
import com.devakhi.app.core.Store
import java.io.File

fun MissionType.iconRes(): Int = when (this) {
    MissionType.MATH -> R.drawable.ic_mission_math
    MissionType.MEMORY -> R.drawable.ic_mission_memory
    MissionType.ORDER -> R.drawable.ic_mission_order
    MissionType.TYPING -> R.drawable.ic_mission_typing
    MissionType.STEPS -> R.drawable.ic_mission_steps
    MissionType.SHAKE -> R.drawable.ic_mission_shake
    MissionType.SQUAT -> R.drawable.ic_mission_squat
    MissionType.BARCODE -> R.drawable.ic_mission_barcode
    MissionType.SEQUENCE -> R.drawable.ic_mission_sequence
    MissionType.LIGHT -> R.drawable.ic_mission_light
    MissionType.PHOTO -> R.drawable.ic_mission_photo
}

fun MissionType.explanation(): String = when (this) {
    MissionType.MATH -> "از جمع و تفریق ساده تا انتگرال و دترمینان"
    MissionType.MEMORY -> "جای خونه‌های روشن رو یادت نگه دار"
    MissionType.ORDER -> "عددهای قاطی‌شده رو از کوچیک به بزرگ بزن"
    MissionType.TYPING -> "یه جملهٔ انگیزشی رو بی‌غلط بنویس"
    MissionType.STEPS -> "از تخت بیا بیرون و چند قدم راه برو"
    MissionType.SHAKE -> "گوشی رو محکم تکون بده تا خواب بپره"
    MissionType.SQUAT -> "گوشی رو بگیر به سینه و بشین‌پاشو برو"
    MissionType.BARCODE -> "پاشو برو یه بارکد مشخص رو اسکن کن، مثلاً خمیردندون"
    MissionType.SEQUENCE -> "رنگ‌ها رو به همون ترتیبی که روشن شدن بزن"
    MissionType.LIGHT -> "چراغ رو روشن کن یا پرده رو بزن کنار"
    MissionType.PHOTO -> "برو از همون جایی که ثبت کردی عکس بگیر"
}

fun MissionConfig.summary(): String {
    val level = when {
        difficulty <= 1 -> "آسون"
        difficulty == 2 -> "متوسط"
        type == MissionType.MATH -> "افسانه‌ای"
        else -> "سخت"
    }
    val n = Fa.num(count)
    return when (type) {
        MissionType.MATH -> "$n مسئلهٔ $level"
        MissionType.MEMORY -> "$n دور $level"
        MissionType.ORDER -> "$n دور ${Fa.num(Boards.side(difficulty) * Boards.side(difficulty))} عددی"
        MissionType.TYPING -> "$n جمله"
        MissionType.STEPS -> "$n قدم"
        MissionType.SHAKE -> "$n تکون $level"
        MissionType.SQUAT -> "$n بشین‌پاشو"
        MissionType.BARCODE -> if (barcode.isNullOrBlank()) "بارکد ثبت نشده" else "بارکد ثبت‌شده"
        MissionType.SEQUENCE -> "$n دور ${Fa.num(Boards.sequenceLength(difficulty))} رنگی"
        MissionType.LIGHT -> "$n ثانیه نور"
        MissionType.PHOTO -> if (photo.isNullOrBlank()) "عکس ثبت نشده" else "عکس ثبت‌شده"
    }
}

object MissionSupport {
    /**
     * The permission to ask for while the alarm is being edited. BARCODE and PHOTO cannot do without it;
     * STEPS falls back to counting with the accelerometer.
     */
    fun permission(type: MissionType): String? = when {
        type == MissionType.BARCODE || type == MissionType.PHOTO -> Manifest.permission.CAMERA
        type == MissionType.STEPS && Build.VERSION.SDK_INT >= 29 -> Manifest.permission.ACTIVITY_RECOGNITION
        else -> null
    }

    fun hasHardware(context: Context, type: MissionType): Boolean = when (type) {
        MissionType.STEPS, MissionType.SHAKE, MissionType.SQUAT ->
            sensor(context, Sensor.TYPE_ACCELEROMETER) != null
        MissionType.BARCODE, MissionType.PHOTO ->
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        MissionType.LIGHT -> sensor(context, Sensor.TYPE_LIGHT) != null
        else -> true
    }

    /** Whether the mission can be done right now, without asking the user for anything. */
    fun isUsable(context: Context, config: MissionConfig): Boolean = hasHardware(context, config.type) &&
        when (config.type) {
            MissionType.BARCODE -> !config.barcode.isNullOrBlank() && isGranted(context, config.type)
            MissionType.PHOTO -> !config.photo.isNullOrBlank() &&
                File(Store.photosDir(), config.photo).isFile && isGranted(context, config.type)
            else -> true
        }

    fun orFallback(context: Context, config: MissionConfig): MissionConfig =
        if (isUsable(context, config)) config else mathInstead(config)

    internal fun mathInstead(config: MissionConfig) =
        MissionConfig(MissionType.MATH, difficulty = config.difficulty.coerceAtMost(2), count = 3)

    /** The phone's own step sensor, if there is one and the app may use it. */
    internal fun stepSensor(context: Context): Sensor? =
        if (isGranted(context, MissionType.STEPS)) sensor(context, Sensor.TYPE_STEP_DETECTOR) else null

    internal fun sensor(context: Context, type: Int): Sensor? =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(type)

    internal fun isGranted(context: Context, type: MissionType): Boolean {
        val permission = permission(type) ?: return true
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
