package com.devakhi.app.missions

import com.devakhi.app.core.localText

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
    MissionType.SQUAT, MissionType.CAMERA_SQUAT -> R.drawable.ic_mission_squat
    MissionType.PUSH_UP -> R.drawable.ic_mission_pushup
    MissionType.BARCODE -> R.drawable.ic_mission_barcode
    MissionType.SEQUENCE -> R.drawable.ic_mission_sequence
    MissionType.LIGHT -> R.drawable.ic_mission_light
    MissionType.PHOTO -> R.drawable.ic_mission_photo
}

fun MissionType.explanation(): String = when (this) {
    MissionType.MATH -> localText("از جمع و تفریق ساده تا انتگرال و دترمینان", "From addition to integrals and determinants")
    MissionType.MEMORY -> localText("جای خونه‌های روشن رو یادت نگه دار", "Remember the highlighted tiles")
    MissionType.ORDER -> localText("عددهای قاطی‌شده رو از کوچیک به بزرگ بزن", "Tap numbers in ascending order")
    MissionType.TYPING -> localText("یه جملهٔ انگیزشی رو بی‌غلط بنویس", "Type a sentence accurately")
    MissionType.STEPS -> localText("از تخت بیا بیرون و چند قدم راه برو", "Get out of bed and walk")
    MissionType.SHAKE -> localText("گوشی رو محکم تکون بده تا خواب بپره", "Hold firmly and shake")
    MissionType.PUSH_UP -> localText("از پهلو مقابل دوربین قرار بگیرید و حرکت شنا انجام دهید", "Do push-ups sideways to the camera")
    MissionType.CAMERA_SQUAT -> localText("از پهلو در کادر دوربین اسکات بزنید", "Do squats sideways to the camera")
    MissionType.SQUAT -> localText("گوشی رو بگیر به سینه و بشین‌پاشو برو", "Hold your phone to your chest and squat")
    MissionType.BARCODE -> localText("پاشو برو یه بارکد مشخص رو اسکن کن، مثلاً خمیردندون", "Scan a saved barcode away from bed")
    MissionType.SEQUENCE -> localText("رنگ‌ها رو به همون ترتیبی که روشن شدن بزن", "Repeat the color sequence")
    MissionType.LIGHT -> localText("چراغ رو روشن کن یا پرده رو بزن کنار", "Switch on a light or open the curtains")
    MissionType.PHOTO -> localText("برو از همون جایی که ثبت کردی عکس بگیر", "Match your reference photo")
}

fun MissionConfig.summary(): String {
    val level = when {
        difficulty <= 1 -> localText("آسون", "Easy")
        difficulty == 2 -> localText("متوسط", "Medium")
        type == MissionType.MATH -> localText("افسانه‌ای", "Legendary")
        else -> localText("سخت", "Hard")
    }
    val n = Fa.num(count)
    return when (type) {
        MissionType.MATH -> localText("$n مسئلهٔ $level", "$n problems · $level")
        MissionType.MEMORY -> localText("$n دور $level", "$n rounds · $level")
        MissionType.ORDER -> localText("$n دور ${Fa.num(Boards.side(difficulty) * Boards.side(difficulty))} عددی", "$n rounds · ${Fa.num(Boards.side(difficulty) * Boards.side(difficulty))} numbers")
        MissionType.TYPING -> localText("$n جمله", "$n sentences")
        MissionType.STEPS -> localText("$n قدم", "$n steps")
        MissionType.SHAKE -> localText("$n تکون $level", "$n shakes · $level")
        MissionType.PUSH_UP -> localText("$n شنا با دوربین", "$n camera push-ups")
        MissionType.CAMERA_SQUAT -> localText("$n اسکات با دوربین", "$n camera squats")
        MissionType.SQUAT -> localText("$n بشین‌پاشو", "$n squats")
        MissionType.BARCODE -> if (barcode.isNullOrBlank()) localText("بارکد ثبت نشده", "No barcode") else localText("بارکد ثبت‌شده", "Saved barcode")
        MissionType.SEQUENCE -> localText("$n دور ${Fa.num(Boards.sequenceLength(difficulty))} رنگی", "$n rounds · ${Fa.num(Boards.sequenceLength(difficulty))} colors")
        MissionType.LIGHT -> localText("$n ثانیه نور", "$n seconds of light")
        MissionType.PHOTO -> if (photo.isNullOrBlank()) localText("عکس ثبت نشده", "No photo") else localText("عکس ثبت‌شده", "Saved photo")
    }
}

object MissionSupport {
    /**
     * The permission to ask for while the alarm is being edited. BARCODE and PHOTO cannot do without it;
     * STEPS falls back to counting with the accelerometer.
     */
    fun permission(type: MissionType): String? = when {
        type in listOf(MissionType.BARCODE, MissionType.PHOTO, MissionType.CAMERA_SQUAT, MissionType.PUSH_UP) -> Manifest.permission.CAMERA
        type == MissionType.STEPS && Build.VERSION.SDK_INT >= 29 -> Manifest.permission.ACTIVITY_RECOGNITION
        else -> null
    }

    fun hasHardware(context: Context, type: MissionType): Boolean = when (type) {
        MissionType.STEPS, MissionType.SHAKE, MissionType.SQUAT ->
            sensor(context, Sensor.TYPE_ACCELEROMETER) != null
        MissionType.BARCODE, MissionType.PHOTO, MissionType.PUSH_UP, MissionType.CAMERA_SQUAT ->
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        MissionType.LIGHT -> sensor(context, Sensor.TYPE_LIGHT) != null
        else -> true
    }

    /** Whether the mission can be done right now, without asking the user for anything. */
    fun isUsable(context: Context, config: MissionConfig): Boolean = hasHardware(context, config.type) &&
        when (config.type) {
            MissionType.PUSH_UP, MissionType.CAMERA_SQUAT -> isGranted(context, config.type)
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
