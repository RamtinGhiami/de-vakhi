package com.devakhi.app.core

enum class Challenge(private val faTitle: String, val goal: Int, private val faSlogan: String) {
    ROUTINE("بیداری منظم", 5, "با د وخی به زندگیت دیسیپلین بده"),
    MOVE("بیداری با حرکت", 3, "با د وخی خودتو فیت کن"),
    PROMPT("بدون تعویق", 4, "با د وخی از همون زنگ اول شروع کن");

    val title get() = localText(faTitle, when (this) {
        ROUTINE -> "Consistency"
        MOVE -> "Movement"
        PROMPT -> "No snooze"
    })
    val slogan get() = localText(faSlogan, when (this) {
        ROUTINE -> "Start your day with discipline"
        MOVE -> "Get fit with De Vakhi"
        PROMPT -> "Wake up on the first ring"
    })

    fun days(history: List<HistoryEntry>, now: Long): Int {
        val week = Xp.week(Xp.day(now))
        return history.asSequence().filter {
            it.outcome == Outcome.AWAKE && it.startedAt <= now &&
                Xp.day(it.startedAt) in week..(week + 6) && when (this) {
                    ROUTINE -> true
                    PROMPT -> it.snoozes == 0
                    MOVE -> it.missions.any { type -> type == MissionType.STEPS || type == MissionType.SQUAT ||
                        type == MissionType.CAMERA_SQUAT || type == MissionType.PUSH_UP }
                }
        }.map { Xp.day(it.startedAt) }.distinct().count().coerceAtMost(goal)
    }
}

internal fun isDayHour(hour: Int, start: Int, end: Int): Boolean =
    if (start < end) hour in start until end else hour >= start || hour < end

internal fun dailyGoal(history: List<HistoryEntry>, now: Long): Pair<String, Boolean> {
    val today = Xp.day(now)
    val wakes = history.filter { it.outcome == Outcome.AWAKE && Xp.day(it.startedAt) == today && it.startedAt <= now }
    return when (Math.floorMod(today, 3L)) {
        0L -> localText("بدون تعویق بیدار شو", "Wake up without snoozing") to wakes.any { it.snoozes == 0 }
        1L -> localText("یک مأموریت را کامل کن", "Complete a mission") to wakes.any { it.missions.isNotEmpty() }
        else -> localText("یک بیداری موفق ثبت کن", "Log a successful wake-up") to wakes.isNotEmpty()
    }
}
