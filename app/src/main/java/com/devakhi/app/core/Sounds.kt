package com.devakhi.app.core

import com.devakhi.app.R

data class Sound(val key: String, val title: String, val hint: String, val res: Int)

/** Tones made by tools/make_sounds.py. */
object Sounds {
    const val CUSTOM = "custom"
    const val DEFAULT = "sunrise"

    val all get() = listOf(
        Sound("sunrise", localText("طلوع", "Sunrise"), localText("ملایم و پله‌پله", "Soft and gradual"), R.raw.sunrise),
        Sound("birds", localText("گنجشک‌ها", "Sparrows"), localText("صدای صبح باغ", "Morning garden"), R.raw.birds),
        Sound("santur", localText("سنتور", "Santur"), localText("زخمه‌های ایرانی", "Persian strings"), R.raw.santur),
        Sound("bell", localText("زنگ مدرسه", "School bell"), localText("زنگ فلزی قدیمی", "Classic bell"), R.raw.bell),
        Sound("digital", localText("دیجیتال", "Digital"), localText("بوق ساعت رومیزی", "Clock beeps"), R.raw.digital),
        Sound("rooster", localText("خروس", "Rooster"), localText("قوقولی قوقو", "Morning call"), R.raw.rooster),
        Sound("marimba", localText("ماریمبا", "Marimba"), localText("شاد و سبک", "Light and lively"), R.raw.marimba),
        Sound("drums", localText("دهل", "Drums"), localText("ضربی و محکم", "Strong beat"), R.raw.drums),
        Sound("siren", localText("آژیر", "Siren"), localText("خیلی بلند، برای خواب‌سنگین‌ها", "Loud alarm"), R.raw.siren),
        Sound("chaos", localText("د وخی!", "De Vakhi!"), localText("هرج‌ومرج کامل", "Full chaos"), R.raw.chaos),
    )

    fun byKey(key: String): Sound = all.firstOrNull { it.key == key } ?: all.first()
}
