package com.devakhi.app.core

/** The alarms a new user starts with. All of them are off, so nothing rings by surprise. */
object Presets {
    val alarms = listOf(
        Alarm(
            hour = 7, minute = 0, label = "روز کاری", days = setOf(6, 7, 1, 2, 3),
            missions = listOf(MissionConfig(MissionType.MATH, 2, 3)), sound = "sunrise",
        ),
        Alarm(
            hour = 6, minute = 30, label = "پاشو راه برو", days = setOf(6, 7, 1, 2, 3),
            missions = listOf(MissionConfig(MissionType.STEPS, 2, 30)), sound = "marimba", wakeCheckMinutes = 5,
        ),
        Alarm(
            hour = 5, minute = 0, label = "سحرخیزی",
            missions = listOf(MissionConfig(MissionType.MEMORY, 1, 1)), days = (1..7).toSet(),
            sound = "birds", volume = 60, fadeInSeconds = 60,
        ),
        Alarm(
            hour = 9, minute = 30, label = "آخر هفته", days = setOf(4, 5),
            missions = listOf(MissionConfig(MissionType.SHAKE, 1, 20)), sound = "santur", volume = 60,
        ),
        Alarm(
            hour = 7, minute = 30, label = "د وخی! (خواب‌سنگین)", days = setOf(6, 7, 1, 2, 3),
            missions = listOf(
                MissionConfig(MissionType.STEPS, 2, 40),
                MissionConfig(MissionType.MATH, 3, 3),
            ),
            sound = "chaos", volume = 100, fadeInSeconds = 0, evil = true, wakeCheckMinutes = 5,
        ),
    )

    fun firstState(): AppState = AppState(
        alarms = alarms.mapIndexed { i, a -> a.copy(id = i + 1, enabled = false) },
        nextId = alarms.size + 1,
    )
}
