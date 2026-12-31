package com.devakhi.app.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Alarms, settings and history as a file the user keeps. Sound and photo files are not included. */
object Backup {
    @Serializable
    private data class Data(
        val app: String = APP,
        val alarms: List<Alarm> = emptyList(),
        val settings: Settings = Settings(),
        val history: List<HistoryEntry> = emptyList(),
        val xp: Int = 0,
    )

    private const val APP = "de-vakhi"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    fun export(state: AppState): String =
        json.encodeToString(Data(alarms = state.alarms, settings = state.settings, history = state.history, xp = state.xp))

    /** The state with the backup applied, or null if [text] is not a backup or an alarm is ringing. */
    fun restore(text: String, current: AppState): AppState? {
        if (current.session != null) return null
        val data = runCatching { json.decodeFromString<Data>(text) }.getOrNull() ?: return null
        if (data.app != APP || !text.contains("\"alarms\"")) return null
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
