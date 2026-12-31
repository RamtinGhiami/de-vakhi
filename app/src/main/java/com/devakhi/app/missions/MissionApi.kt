package com.devakhi.app.missions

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
    MissionType.MATH -> "پازل ریاضی"
    MissionType.MEMORY -> "حافظه"
    MissionType.ORDER -> "ترتیب اعداد"
    MissionType.TYPING -> "تایپ جمله"
    MissionType.STEPS -> "راه رفتن"
    MissionType.SHAKE -> "تکون دادن گوشی"
    MissionType.SQUAT -> "بشین‌پاشو"
    MissionType.BARCODE -> "اسکن بارکد"
    MissionType.SEQUENCE -> "ترتیب رنگ‌ها"
    MissionType.LIGHT -> "روشن کردن چراغ"
    MissionType.PHOTO -> "عکس از جای مشخص"
}
