package com.devakhi.app.missions

import com.devakhi.app.core.localText

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.devakhi.app.core.MissionConfig
import com.devakhi.app.core.MissionType

/** What the ring screen gives to a mission. */
class MissionScope(
    /** Different for every mission of every ringing; all random choices derive from it. */
    val seed: Long,
    val evil: Boolean,
    /** Call on every sign of real effort (a key press, a step, a shake); turns the sound down. */
    val onActivity: () -> Unit,
    /** Call once, when the mission is solved. */
    val onDone: () -> Unit,
    /** Call about once a second while motion sensors are being read; it stops the vibration. */
    val onMotion: () -> Unit = {},
)

fun MissionType.title(): String = when (this) {
    MissionType.MATH -> localText("پازل ریاضی", "Math")
    MissionType.MEMORY -> localText("حافظه", "Memory")
    MissionType.ORDER -> localText("ترتیب اعداد", "Number order")
    MissionType.TYPING -> localText("تایپ جمله", "Typing")
    MissionType.STEPS -> localText("راه رفتن", "Walking")
    MissionType.SHAKE -> localText("تکون دادن گوشی", "Shake")
    MissionType.PUSH_UP -> localText("شنا با دوربین", "Camera push-ups")
    MissionType.CAMERA_SQUAT -> localText("اسکات با دوربین", "Camera squats")
    MissionType.SQUAT -> localText("بشین‌پاشو", "Sensor squats")
    MissionType.BARCODE -> localText("اسکن بارکد", "Barcode")
    MissionType.SEQUENCE -> localText("ترتیب رنگ‌ها", "Color sequence")
    MissionType.LIGHT -> localText("روشن کردن چراغ", "Light")
    MissionType.PHOTO -> localText("عکس از جای مشخص", "Photo match")
}
