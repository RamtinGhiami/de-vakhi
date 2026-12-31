package com.devakhi.app.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class Row(val id: Long, val nickname: String, val avatar: Int = 0, val score: Int = 0, val wakes: Int = 0)

@Serializable
data class Mine(val id: Long, val rank: Int, val score: Int, val wakes: Int)

@Serializable
data class Board(val week: Long, val top: List<Row> = emptyList(), val me: Mine? = null)

@Serializable
data class Profile(
    val id: Long,
    val nickname: String,
    val avatar: Int = 0,
    val xp: Int = 0,
    val wakes: Int = 0,
    val weekScore: Int = 0,
    val bestWeek: Int = 0,
)

@Serializable
data class Wake(val startedAt: Long, val snoozes: Int, val levels: List<Int>)

/** The weekly board (server/). Every call blocks, so keep it off the main thread and out of the engine. */
class Community(private val base: String) {
    @Serializable
    private data class Name(val nickname: String, val avatar: Int)

    @Serializable
    private data class Joined(val id: Long, val token: String)

    @Serializable
    private data class Wakes(val wakes: List<Wake>)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun join(nickname: String, avatar: Int): Player? =
        call("POST", "/register", body = json.encodeToString(Name(nickname, avatar)))
            ?.let { decode<Joined>(it) }
            ?.let { Player(it.id, it.token, nickname.trim(), avatar) }

    fun send(token: String, wakes: List<Wake>): Boolean =
        wakes.isEmpty() || call("POST", "/wakes", token, json.encodeToString(Wakes(wakes))) != null

    fun board(token: String?): Board? = call("GET", "/board", token)?.let { decode<Board>(it) }

    fun profile(id: Long): Profile? = call("GET", "/players/$id")?.let { decode<Profile>(it) }

    fun leave(token: String): Boolean = call("DELETE", "/me", token) != null

    private inline fun <reified T> decode(text: String): T? =
        runCatching { json.decodeFromString<T>(text) }.getOrNull()

    private fun call(method: String, path: String, token: String? = null, body: String? = null): String? = runCatching {
        val connection = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.requestMethod = method
        if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
        try {
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            if (connection.responseCode !in 200..299) null
            else connection.readSmallResponse()
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    companion object {
        /** This week's wakes. Sending them again is harmless: the server counts each one once. */
        fun thisWeek(history: List<HistoryEntry>, now: Long): List<Wake> {
            val week = Xp.week(Xp.day(now))
            return history.filter { it.outcome == Outcome.AWAKE && Xp.week(Xp.day(it.startedAt)) == week }
                .takeLast(20)
                .map { Wake(it.startedAt, it.snoozes, it.levels) }
        }
    }
}

internal fun HttpURLConnection.readSmallResponse(): String = inputStream.bufferedReader().use { reader ->
        val buffer = CharArray(4096)
        val result = StringBuilder()
        while (true) {
            val count = reader.read(buffer)
            if (count < 0) break
            require(result.length + count <= 65536)
            result.append(buffer, 0, count)
        }
        result.toString()
    }
