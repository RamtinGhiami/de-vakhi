package com.devakhi.app.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Alarms, settings and history as a file the user keeps. Sound and photo files are not included. */
object Backup {
    @Serializable
    private data class Data(
        val app: String,
        val alarms: List<Alarm>,
        val settings: Settings = Settings(),
        val history: List<HistoryEntry> = emptyList(),
        val xp: Int = 0,
    )

    private const val APP = "de-vakhi"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    fun export(state: AppState): String =
        json.encodeToString(Data(app = APP, alarms = state.alarms, settings = state.settings, history = state.history, xp = state.xp))

    /** The state with the backup applied, or null if [text] is not a backup or an alarm is ringing. */
    fun restore(text: String, current: AppState): AppState? {
        if (current.session != null) return null
        val data = runCatching { json.decodeFromString<Data>(text) }.getOrNull() ?: return null
        if (data.app != APP || data.xp !in 0..100_000_000) return null
        if (data.settings.lightHour !in 0..23 || data.settings.darkHour !in 0..23 || data.settings.lightHour == data.settings.darkHour) return null
        if (data.settings.sleepHours !in 4..12 || data.settings.autoStopMinutes !in 0..720) return null
        if (data.history.any { it.snoozes < 0 || it.levels.any { level -> level !in 1..3 } }) return null
        fun invalidFile(name: String?) = name != null &&
            (name == "." || name == ".." || name.any { it == '/' || it.code == 92 || it.code == 0 })
        for (alarm in data.alarms) {
            if (alarm.volume !in 0..100 || alarm.days.any { it !in 1..7 } || invalidFile(alarm.customSoundFile)) return null
            if (alarm.date != null && runCatching { java.time.LocalDate.parse(alarm.date) }.isFailure) return null
            if (alarm.missions.any {
                    it.difficulty !in 1..3 || it.count !in it.type.countRange || invalidFile(it.photo)
                }) return null
        }
        if (data.alarms.any { it.hour !in 0..23 || it.minute !in 0..59 }) return null
        val alarms = data.alarms.mapIndexed { i, a -> a.copy(id = current.nextId + i, armedAt = 0) }
        return current.copy(
            alarms = alarms,
            nextId = current.nextId + alarms.size,
            settings = data.settings.copy(onboarded = true),
            history = data.history,
            xp = data.xp,
            queue = emptyList(),
            pendingTest = null,
            pendingTestAt = 0,
        )
    }
}
