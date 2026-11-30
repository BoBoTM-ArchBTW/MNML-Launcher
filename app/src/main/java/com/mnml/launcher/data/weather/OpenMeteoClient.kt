package com.mnml.launcher.data.weather

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Zero-dependency Open-Meteo HTTP client + JSON parsers.
 * No API key required.
 */
object OpenMeteoClient {

    private const val TIMEOUT_MS = 8_000

    fun fetchCurrentWeather(
        latitude: Double,
        longitude: Double,
        locationLabel: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): WeatherSnapshot {
        val urlStr = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,is_day",
            latitude,
            longitude
        )
        val body = httpGet(urlStr)
        return parseForecastJson(body, locationLabel, nowMillis)
    }

    fun searchCities(query: String, count: Int = 5): List<CitySearchResult> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=$count&language=en&format=json"
        val body = httpGet(urlStr)
        return parseGeocodingJson(body)
    }

    internal fun parseForecastJson(
        jsonBody: String,
        locationLabel: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): WeatherSnapshot {
        val root = JSONObject(jsonBody)
        val current = root.getJSONObject("current")
        val tempC = current.getDouble("temperature_2m")
        val code = current.getInt("weather_code")
        val isDay = current.optInt("is_day", 1) == 1
        return WeatherSnapshot(
            temperatureCelsius = tempC,
            weatherCode = code,
            isDay = isDay,
            locationLabel = locationLabel,
            updatedAtMillis = nowMillis
        )
    }

    internal fun parseGeocodingJson(jsonBody: String): List<CitySearchResult> {
        val root = JSONObject(jsonBody)
        val results = root.optJSONArray("results") ?: return emptyList()
        return buildList(results.length()) {
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val name = item.optString("name", "")
                if (name.isBlank()) continue
                add(
                    CitySearchResult(
                        name = name,
                        admin1 = item.optString("admin1", "").ifBlank { null },
                        country = item.optString("country", "").ifBlank { null },
                        latitude = item.getDouble("latitude"),
                        longitude = item.getDouble("longitude")
                    )
                )
            }
        }
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "MNML-Launcher/0.1")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Open-Meteo HTTP $code")
            }
            BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                reader.readText()
            }
        } finally {
            connection.disconnect()
        }
    }
}
