package com.mnml.launcher.data.weather

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * MET Norway (Yr.no) Locationforecast 2.0 client.
 * Free, no API key required, high-resolution European/ECMWF weather data.
 */
object YrNoClient {

    private const val TIMEOUT_MS = 9_000
    private const val USER_AGENT =
        "MNML-Launcher/0.4.0 (https://github.com/BoBoTM-ArchBTW/MNML-Launcher)"

    fun fetchCurrentWeather(
        latitude: Double,
        longitude: Double,
        locationLabel: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): WeatherSnapshot {
        // MET Norway requests coordinates rounded to max 4 decimal places
        val urlStr = String.format(
            Locale.US,
            "https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=%.4f&lon=%.4f",
            latitude,
            longitude
        )
        val connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        val body = try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Yr.no HTTP $code")
            }
            BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
        } finally {
            connection.disconnect()
        }
        return parseCompactJson(body, locationLabel, nowMillis)
    }

    internal fun parseCompactJson(
        jsonBody: String,
        locationLabel: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): WeatherSnapshot {
        val root = JSONObject(jsonBody)
        val properties = root.getJSONObject("properties")
        val timeseries = properties.getJSONArray("timeseries")
        if (timeseries.length() == 0) {
            throw IllegalStateException("Empty Yr.no timeseries")
        }

        val first = timeseries.getJSONObject(0)
        val data = first.getJSONObject("data")
        val details = data.getJSONObject("instant").getJSONObject("details")
        val tempC = details.getDouble("air_temperature")

        val symbolCode = data.optJSONObject("next_1_hours")
            ?.optJSONObject("summary")
            ?.optString("symbol_code")
            ?.takeIf { it.isNotBlank() }
            ?: data.optJSONObject("next_6_hours")
                ?.optJSONObject("summary")
                ?.optString("symbol_code")
                ?.takeIf { it.isNotBlank() }
            ?: "cloudy"

        val (condition, wmoCode) = WeatherCodeMapper.fromYrSymbol(symbolCode)
        val isDay = !symbolCode.lowercase().endsWith("_night")

        return WeatherSnapshot(
            temperatureCelsius = tempC,
            weatherCode = wmoCode,
            isDay = isDay,
            locationLabel = locationLabel,
            updatedAtMillis = nowMillis,
            provider = WeatherProvider.YR_NO,
            conditionOverride = condition
        )
    }
}
