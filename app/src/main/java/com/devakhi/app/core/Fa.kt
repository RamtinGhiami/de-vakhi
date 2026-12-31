package com.devakhi.app.core

import android.icu.text.SimpleDateFormat
import android.icu.util.TimeZone
import android.icu.util.ULocale
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** Persian text helpers. */
object Fa {
    /** Saturday first, as ISO day numbers. */
    val week = listOf(6, 7, 1, 2, 3, 4, 5)
    private val names = mapOf(
        6 to "شنبه", 7 to "یکشنبه", 1 to "دوشنبه", 2 to "سه‌شنبه", 3 to "چهارشنبه", 4 to "پنجشنبه", 5 to "جمعه",
    )
    private val shortNames = mapOf(6 to "ش", 7 to "ی", 1 to "د", 2 to "س", 3 to "چ", 4 to "پ", 5 to "ج")

    fun dayName(iso: Int): String = localText(names.getValue(iso), java.time.DayOfWeek.of(iso).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH))
    fun dayShort(iso: Int): String = localText(shortNames.getValue(iso), java.time.DayOfWeek.of(iso).getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH).take(2))

    fun digits(text: String): String = if (Store.state.value.settings.english) text else buildString {
        text.forEach { append(if (it in '0'..'9') '۰' + (it - '0') else it) }
    }

    fun num(n: Int): String = digits(n.toString())

    fun time(hour: Int, minute: Int): String = digits(String.format(Locale.ROOT, "%02d:%02d", hour, minute))

    /** Persian and Arabic digits to Latin ones. */
    fun latin(text: String): String = buildString {
        text.forEach {
            append(
                when (it) {
                    in '۰'..'۹' -> '0' + (it - '۰')
                    in '٠'..'٩' -> '0' + (it - '٠')
                    else -> it
                },
            )
        }
    }

    fun days(days: Set<Int>): String = when {
        days.isEmpty() -> localText("یک‌بار", "Once")
        days.size == 7 -> localText("هر روز", "Every day")
        days == setOf(6, 7, 1, 2, 3) -> localText("شنبه تا چهارشنبه", "Sat–Wed")
        days == setOf(4, 5) -> localText("پنجشنبه و جمعه", "Thu and Fri")
        days.size == 1 -> dayName(days.first())
        else -> week.filter { it in days }.joinToString(localText("، ", ", ")) { dayName(it) }
    }

    /** For example "۷ ساعت و ۲۰ دقیقه"; the minutes are rounded up. */
    fun duration(millis: Long): String {
        val total = ((millis.coerceAtLeast(0) + 59_999) / 60_000).toInt()
        val d = total / 1440
        val h = total % 1440 / 60
        val m = total % 60
        if (Store.state.value.settings.english) return listOfNotNull(
            if (d > 0) "${d}d" else null, if (h > 0) "${h}h" else null,
            if (m > 0 && d == 0) "${m}m" else null,
        ).joinToString(" ").ifEmpty { "under a minute" }
        val parts = listOfNotNull(
            if (d > 0) "${num(d)} روز" else null,
            if (h > 0) "${num(h)} ساعت" else null,
            if (m > 0 && d == 0) "${num(m)} دقیقه" else null,
        )
        return parts.joinToString(" و ").ifEmpty { "کمتر از یک دقیقه" }
    }

    /** A date in the Persian calendar. [pattern] is an ICU pattern such as "EEEE d MMMM". */
    fun date(epochMillis: Long, pattern: String = "EEEE d MMMM"): String {
        val format = SimpleDateFormat(pattern, ULocale(localText("fa_IR@calendar=persian", "en@calendar=persian")))
        format.timeZone = TimeZone.getTimeZone(ZoneId.systemDefault().id)
        return digits(format.format(Date(epochMillis)))
    }
}
