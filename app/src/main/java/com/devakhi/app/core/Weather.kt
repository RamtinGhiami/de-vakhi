package com.devakhi.app.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class Sky { CLEAR, CLOUDY, FOG, RAIN, SNOW, STORM }

data class City(val name: String, val region: String, val latitude: Double, val longitude: Double)

/**
 * Current weather from open-meteo.com (free, no key). The only thing that leaves the phone is the
 * name being searched for and the coordinates of the chosen city. Call it off the main thread.
 */
object Weather {
    const val FRESH_MILLIS = 30 * 60_000L

    /** [code] is a WMO weather code; -1 for unknown. */
    fun sky(code: Int): Sky = when (code) {
        2, 3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        else -> Sky.CLEAR
    }

    fun parseCode(text: String): Int? = runCatching {
        Json.parseToJsonElement(text).jsonObject.getValue("current").jsonObject
            .getValue("weather_code").jsonPrimitive.int
    }.getOrNull()

    fun parseCities(text: String): List<City> = runCatching {
        val results = Json.parseToJsonElement(text).jsonObject["results"] ?: return emptyList()
        results.jsonArray.map { element ->
            val o: JsonObject = element.jsonObject
            fun string(key: String) = o[key]?.jsonPrimitive?.content.orEmpty()
            City(
                name = string("name"),
                region = listOf(string("admin1"), string("country")).filter { it.isNotEmpty() }.joinToString("، "),
                latitude = o.getValue("latitude").jsonPrimitive.double,
                longitude = o.getValue("longitude").jsonPrimitive.double,
            )
        }
    }.getOrDefault(emptyList())

    fun fetchCode(latitude: Double, longitude: Double): Int? =
        get("https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=weather_code")
            ?.let(::parseCode)

    fun search(name: String): List<City> = get(
        "https://geocoding-api.open-meteo.com/v1/search?count=8&language=fa&name=" +
            URLEncoder.encode(name.trim(), "UTF-8"),
    )?.let(::parseCities).orEmpty()

    private fun get(address: String): String? = runCatching {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        try {
            if (connection.responseCode != 200) null
            else connection.readSmallResponse()
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
