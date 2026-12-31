package com.devakhi.app.core

import com.devakhi.app.R

data class Sound(val key: String, val title: String, val hint: String, val res: Int)

/** Tones made by tools/make_sounds.py. */
object Sounds {
    const val CUSTOM = "custom"
    const val DEFAULT = "sunrise"

    val all = listOf(
        Sound("sunrise", "طلوع", "ملایم و پله‌پله", R.raw.sunrise),
        Sound("birds", "گنجشک‌ها", "صدای صبح باغ", R.raw.birds),
        Sound("santur", "سنتور", "زخمه‌های ایرانی", R.raw.santur),
        Sound("bell", "زنگ مدرسه", "زنگ فلزی قدیمی", R.raw.bell),
        Sound("digital", "دیجیتال", "بوق ساعت رومیزی", R.raw.digital),
        Sound("rooster", "خروس", "قوقولی قوقو", R.raw.rooster),
        Sound("marimba", "ماریمبا", "شاد و سبک", R.raw.marimba),
        Sound("drums", "دهل", "ضربی و محکم", R.raw.drums),
        Sound("siren", "آژیر", "خیلی بلند، برای خواب‌سنگین‌ها", R.raw.siren),
        Sound("chaos", "د وخی!", "هرج‌ومرج کامل", R.raw.chaos),
    )

    fun byKey(key: String): Sound = all.firstOrNull { it.key == key } ?: all.first()
}
