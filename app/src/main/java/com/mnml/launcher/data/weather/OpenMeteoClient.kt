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
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,apparent_temperature,weather_code,is_day" +
                "&hourly=temperature_2m,weather_code,is_day,precipitation_probability" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timeformat=unixtime&timezone=auto&forecast_hours=14&forecast_days=6",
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
        val apparentC = if (current.has("apparent_temperature") && !current.isNull("apparent_temperature")) {
            current.optDouble("apparent_temperature").takeUnless { it.isNaN() }
        } else {
            null
        }
        val code = current.getInt("weather_code")
        val isDay = current.optInt("is_day", 1) == 1

        val parsedHourly = parseHourlyArray(root.optJSONObject("hourly"))
        // Keep the next 12 upcoming hours (filtering out already-elapsed slots when real timestamps are present)
        val upcomingHourly = parsedHourly
            .filter { it.epochMillis >= nowMillis - 30L * 60L * 1000L }
            .take(12)
            .ifEmpty { parsedHourly.take(12) }

        val parsedDaily = parseDailyArray(root.optJSONObject("daily")).take(5)

        return WeatherSnapshot(
            temperatureCelsius = tempC,
            weatherCode = code,
            isDay = isDay,
            locationLabel = locationLabel,
            updatedAtMillis = nowMillis,
            provider = WeatherProvider.OPEN_METEO,
            apparentTemperatureCelsius = apparentC,
            hourlyForecast = upcomingHourly,
            dailyForecast = parsedDaily
        )
    }

    private fun parseHourlyArray(hourly: JSONObject?): List<HourlyForecastPoint> {
        if (hourly == null) return emptyList()
        val times = hourly.optJSONArray("time") ?: return emptyList()
        val temps = hourly.optJSONArray("temperature_2m") ?: return emptyList()
        val codes = hourly.optJSONArray("weather_code") ?: return emptyList()
        val isDays = hourly.optJSONArray("is_day")
        val precips = hourly.optJSONArray("precipitation_probability")
        val count = minOf(times.length(), temps.length(), codes.length())
        if (count <= 0) return emptyList()

        return buildList(count) {
            for (i in 0 until count) {
                val epochSec = times.optLong(i, -1L)
                if (epochSec <= 0L) continue
                val t = temps.optDouble(i, Double.NaN)
                if (t.isNaN()) continue
                val c = codes.optInt(i, 3)
                val day = (isDays?.optInt(i, 1) ?: 1) == 1
                val precip = if (precips != null && !precips.isNull(i)) {
                    precips.optInt(i, -1).takeIf { it in 0..100 }
                } else {
                    null
                }
                add(
                    HourlyForecastPoint(
                        epochMillis = epochSec * 1000L,
                        temperatureCelsius = t,
                        weatherCode = c,
                        isDay = day,
                        precipitationProbability = precip
                    )
                )
            }
        }
    }

    private fun parseDailyArray(daily: JSONObject?): List<DailyForecastPoint> {
        if (daily == null) return emptyList()
        val times = daily.optJSONArray("time") ?: return emptyList()
        val codes = daily.optJSONArray("weather_code") ?: return emptyList()
        val maxTemps = daily.optJSONArray("temperature_2m_max") ?: return emptyList()
        val minTemps = daily.optJSONArray("temperature_2m_min") ?: return emptyList()
        val precips = daily.optJSONArray("precipitation_probability_max")
        val count = minOf(times.length(), codes.length(), maxTemps.length(), minTemps.length())
        if (count <= 0) return emptyList()

        return buildList(count) {
            for (i in 0 until count) {
                val epochSec = times.optLong(i, -1L)
                if (epochSec <= 0L) continue
                val maxT = maxTemps.optDouble(i, Double.NaN)
                val minT = minTemps.optDouble(i, Double.NaN)
                if (maxT.isNaN() || minT.isNaN()) continue
                val c = codes.optInt(i, 3)
                val precip = if (precips != null && !precips.isNull(i)) {
                    precips.optInt(i, -1).takeIf { it in 0..100 }
                } else {
                    null
                }
                add(
                    DailyForecastPoint(
                        epochMillis = epochSec * 1000L,
                        weatherCode = c,
                        tempMaxCelsius = maxT,
                        tempMinCelsius = minT,
                        precipitationProbability = precip
                    )
                )
            }
        }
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
