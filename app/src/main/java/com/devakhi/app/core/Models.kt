package com.devakhi.app.core

import kotlinx.serialization.Serializable

enum class MissionType { MATH, MEMORY, ORDER, TYPING, STEPS, SHAKE, SQUAT, BARCODE, SEQUENCE, LIGHT, PHOTO, CAMERA_SQUAT, PUSH_UP }

/** 1 = easy, 2 = medium, 3 = hard (for MATH: "legendary"). */
@Serializable
data class MissionConfig(
    val type: MissionType,
    val difficulty: Int = 2,
    /** Problems to solve, rounds to win, steps to walk, shakes, squats: whatever [type] counts. */
    val count: Int = type.defaultCount,
    /** BARCODE only: the exact text of the registered code. */
    val barcode: String? = null,
    /** PHOTO only: the reference picture, a file name inside [Store.photosDir]. */
    val photo: String? = null,
)

val MissionType.defaultCount: Int
    get() = when (this) {
        MissionType.MATH -> 3
        MissionType.MEMORY -> 2
        MissionType.ORDER -> 2
        MissionType.TYPING -> 1
        MissionType.STEPS -> 25
        MissionType.SHAKE -> 40
        MissionType.SQUAT, MissionType.CAMERA_SQUAT -> 10
        MissionType.PUSH_UP -> 3
        MissionType.BARCODE -> 1
        MissionType.SEQUENCE -> 2
        MissionType.LIGHT -> 5
        MissionType.PHOTO -> 1
    }

val MissionType.countRange: IntRange
    get() = when (this) {
        MissionType.MATH -> 1..10
        MissionType.MEMORY, MissionType.ORDER -> 1..5
        MissionType.TYPING -> 1..3
        MissionType.STEPS -> 5..200
        MissionType.SHAKE -> 10..300
        MissionType.SQUAT -> 3..50
        MissionType.CAMERA_SQUAT, MissionType.PUSH_UP -> 1..30
        MissionType.BARCODE -> 1..1
        MissionType.SEQUENCE -> 1..5
        MissionType.LIGHT -> 3..15
        MissionType.PHOTO -> 1..1
    }

@Serializable
data class SnoozeConfig(
    val enabled: Boolean = true,
    val minutes: Int = 5,
    val maxCount: Int = 3,
    /** Every snooze is one minute shorter than the one before, down to one minute. */
    val shrinking: Boolean = false,
) {
    fun minutesFor(used: Int): Int = if (shrinking) (minutes - used).coerceAtLeast(1) else minutes
}

@Serializable
data class Alarm(
    val id: Int = 0,
    val hour: Int,
    val minute: Int,
    /** ISO day numbers, Monday = 1 … Sunday = 7. Empty means "ring once". */
    val days: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    val label: String = "",
    /** Done in order. Empty means the alarm is turned off with one button. */
    val missions: List<MissionConfig> = listOf(MissionConfig(MissionType.MATH)),
    /** Pick one mission of [missions] at random instead of doing all of them. */
    val randomMission: Boolean = false,
    /** A key of [Sounds.all], or [Sounds.CUSTOM]. */
    val sound: String = Sounds.DEFAULT,
    /** File name inside [Store.soundsDir], for [Sounds.CUSTOM]. */
    val customSoundFile: String? = null,
    val customSoundName: String? = null,
    /** Percent of the device's highest alarm volume. */
    val volume: Int = 80,
    val fadeInSeconds: Int = 30,
    val vibrate: Boolean = true,
    val snooze: SnoozeConfig = SnoozeConfig(),
    /** No snooze, no quieter sound during a mission, and the volume is held at [volume]. */
    val evil: Boolean = false,
    /** Minutes until the "are you still awake?" question. 0 turns it off. */
    val wakeCheckMinutes: Int = 0,
    /** Occurrences up to and including this time are skipped (epoch millis). */
    val skipUntil: Long = 0,
    /** For an alarm without [days]: ring on this day (yyyy-MM-dd) instead of the next possible one. */
    val date: String? = null,
    /** Shown large on the ring screen, for example «امتحان داری!». */
    val message: String = "",
    /** The occurrence that is scheduled right now (epoch millis), 0 if none. Owned by the engine. */
    val armedAt: Long = 0,
)

enum class Phase { RINGING, SNOOZED, CHECK_WAIT, CHECK_ASK }

@Serializable
data class RingSession(
    val alarm: Alarm,
    /** The missions of this session, after the random choice. */
    val missions: List<MissionConfig>,
    val startedAt: Long,
    val phase: Phase = Phase.RINGING,
    /** Start of the current ringing stretch; the automatic stop counts from here. */
    val ringingSince: Long = startedAt,
    val missionIndex: Int = 0,
    val snoozesUsed: Int = 0,
    /** SNOOZED: ring again. CHECK_WAIT: ask. CHECK_ASK: ring again if there is no answer. */
    val nextAt: Long = 0,
    val seed: Long = startedAt,
    val test: Boolean = false,
) {
    val currentMission: MissionConfig? get() = missions.getOrNull(missionIndex)
    val canSnooze: Boolean
        get() = !test && !alarm.evil && alarm.snooze.enabled && snoozesUsed < alarm.snooze.maxCount
}

enum class Outcome { AWAKE, EMERGENCY, MISSED }

@Serializable
data class HistoryEntry(
    val label: String,
    val startedAt: Long,
    val endedAt: Long,
    val outcome: Outcome,
    val snoozes: Int = 0,
    val missions: List<MissionType> = emptyList(),
    /** The difficulty, 1 to 3, of each of [missions]. */
    val levels: List<Int> = emptyList(),
)

enum class ThemeMode { DARK, LIGHT, SYSTEM, SCHEDULE }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.DARK,
    val lightHour: Int = 7,
    val darkHour: Int = 19,
    val motivation: Boolean = true,
    val english: Boolean = false,
    /** 0: ring until the missions are done (see [SessionLogic.NEVER_LIMIT]). */
    val autoStopMinutes: Int = 0,
    val onboarded: Boolean = false,
    /** Offer a way to end a ringing alarm without its missions. */
    val emergencyExit: Boolean = false,
    /** No alarm rings before this time (epoch millis). */
    val pauseUntil: Long = 0,
    val bedtimeReminder: Boolean = false,
    val sleepHours: Int = 8,
    /** Announce the next alarm this many minutes ahead; 0 turns it off. */
    val upcomingMinutes: Int = 0,
    /** Raise the screen brightness slowly while ringing. */
    val brighten: Boolean = true,
    /** A line to start the day with on the good-morning screen. */
    val quotes: Boolean = true,
    val animatedSky: Boolean = true,
    /** Draw the sky after the weather of [city]; needs the internet. */
    val weather: Boolean = false,
    val city: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    /** WMO code of the last fetched weather, -1 if none. */
    val weatherCode: Int = -1,
    val weatherAt: Long = 0,
)

@Serializable
data class AppState(
    val alarms: List<Alarm> = emptyList(),
    val nextId: Int = 1,
    val session: RingSession? = null,
    /** Alarms that fired while another one was ringing. */
    val queue: List<Alarm> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val settings: Settings = Settings(),
    /** The user's own alarm volume, kept so that it can be restored after a process death. */
    val savedVolume: Int? = null,
    val pendingTest: Alarm? = null,
    val pendingTestAt: Long = 0,
    /** The state file was unreadable and the alarms had to be reset. */
    val dataLost: Boolean = false,
    /** Lifetime points. Kept apart because [history] is capped. */
    val xp: Int = 0,
    /** The player on the weekly board, if the user joined it. Never part of a backup. */
    val player: Player? = null,
)

@Serializable
data class Player(val id: Long, val token: String, val nickname: String, val avatar: Int = 0)
