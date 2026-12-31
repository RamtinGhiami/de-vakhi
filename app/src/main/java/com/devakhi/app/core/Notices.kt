package com.devakhi.app.core

/** When to show the quiet reminders that come before an alarm. */
object Notices {
    private const val MINUTE = 60_000L
    /** Time to fall asleep, on top of the hours of sleep. */
    const val FALL_ASLEEP_MINUTES = 15

    data class Plan(
        /** The next alarm, 0 if none. */
        val ringAt: Long,
        /** When to say "go to bed"; 0 for never. */
        val bedtimeAt: Long,
        /** When to announce the next alarm; 0 for never. */
        val upcomingAt: Long,
    )

    fun plan(state: AppState, now: Long): Plan {
        val ringAt = state.alarms.map { it.armedAt }.filter { it > now }.minOrNull() ?: 0
        if (ringAt == 0L) return Plan(0, 0, 0)
        val settings = state.settings
        val bedtime = ringAt - (settings.sleepHours * 60 + FALL_ASLEEP_MINUTES) * MINUTE
        val upcoming = ringAt - settings.upcomingMinutes * MINUTE
        return Plan(
            ringAt = ringAt,
            bedtimeAt = bedtime.takeIf { settings.bedtimeReminder && it > now } ?: 0,
            upcomingAt = upcoming.takeIf { settings.upcomingMinutes > 0 && it > now } ?: 0,
        )
    }
}
