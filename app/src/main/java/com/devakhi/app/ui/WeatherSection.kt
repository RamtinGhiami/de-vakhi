package com.devakhi.app.ui

import com.devakhi.app.core.localText

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.devakhi.app.core.City
import com.devakhi.app.core.Settings
import com.devakhi.app.core.Store
import com.devakhi.app.core.Weather
import com.devakhi.app.ui.design.SecondaryButton
import com.devakhi.app.ui.design.SectionCard
import com.devakhi.app.ui.design.SettingRow
import com.devakhi.app.ui.design.SwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Fetches the weather of the chosen city if what is stored is old. */
internal suspend fun refreshWeather(force: Boolean = false) {
    val settings = Store.state.value.settings
    if (!settings.weather || settings.city.isEmpty()) return
    if (!force && System.currentTimeMillis() - settings.weatherAt < Weather.FRESH_MILLIS) return
    val code = withContext(Dispatchers.IO) { Weather.fetchCode(settings.latitude, settings.longitude) } ?: return
    Store.update { it.copy(settings = it.settings.copy(weatherCode = code, weatherAt = System.currentTimeMillis())) }
}

@Composable
internal fun WeatherSection(settings: Settings, change: ((Settings) -> Settings) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<City>?>(null) }
    var searching by remember { mutableStateOf(false) }
    SectionCard(localText("آسمان زنده", "Live sky")) {
        SwitchRow(
            title = localText("نمایش وضعیت هوای شهر", "Show local weather"),
            summary = localText("برای جست‌وجو، نام شهر و برای دریافت وضعیت هوا، مختصات شهر ارسال می‌شود ", "Search sends your city name. Forecasts use city coordinates ") +
                localText("(سرویس open-meteo).", "via Open-Meteo."),
            checked = settings.weather,
            onCheckedChange = { on -> change { it.copy(weather = on) } },
        )
        if (!settings.weather) return@SectionCard
        if (settings.city.isNotEmpty()) Text(localText("شهر: ${settings.city}", "City: ${settings.city}"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(localText("نام شهر", "City name")) },
        )
        SecondaryButton(
            text = if (searching) localText("در حال جست‌وجو…", "Searching…") else localText("جست‌وجو", "Search"),
            enabled = query.trim().length >= 2 && !searching,
            onClick = {
                searching = true
                scope.launch {
                    found = withContext(Dispatchers.IO) { Weather.search(query) }
                    searching = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        found?.let { cities ->
            if (cities.isEmpty()) Text(localText("نتیجه‌ای یافت نشد. نام شهر و اتصال اینترنت را بررسی کنید.", "No results. Check spelling and connection."))
            cities.forEach { city ->
                SettingRow(title = city.name, summary = city.region, onClick = {
                    change {
                        it.copy(city = city.name, latitude = city.latitude, longitude = city.longitude, weatherAt = 0)
                    }
                    found = null
                    query = ""
                    scope.launch { refreshWeather(force = true) }
                })
            }
        }
    }
}
