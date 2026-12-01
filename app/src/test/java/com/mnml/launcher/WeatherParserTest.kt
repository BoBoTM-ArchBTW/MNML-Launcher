package com.mnml.launcher

import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.weather.OpenMeteoClient
import com.mnml.launcher.data.weather.WeatherCodeMapper
import com.mnml.launcher.data.weather.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherParserTest {

    @Test
    fun parseForecastJsonMapsCurrentFieldsAndUnits() {
        val sampleJson = """
            {
              "latitude": 50.08,
              "longitude": 14.43,
              "current": {
                "time": "2026-11-30T11:00",
                "temperature_2m": 10.4,
                "weather_code": 61,
                "is_day": 1
              }
            }
        """.trimIndent()

        val snapshot = OpenMeteoClient.parseForecastJson(
            jsonBody = sampleJson,
            locationLabel = "Prague",
            nowMillis = 123456L
        )

        assertEquals(10.4, snapshot.temperatureCelsius, 0.001)
        assertEquals(WeatherCondition.RAIN, snapshot.condition)
        assertEquals("10°", snapshot.formattedTemperature(TemperatureUnit.CELSIUS))
        assertEquals("51°", snapshot.formattedTemperature(TemperatureUnit.FAHRENHEIT))
        assertEquals("Prague", snapshot.locationLabel)
    }

    @Test
    fun weatherCodeMapperDistinguishesClearDayAndNight() {
        assertEquals(WeatherCondition.CLEAR_DAY, WeatherCodeMapper.toCondition(0, isDay = true))
        assertEquals(WeatherCondition.CLEAR_NIGHT, WeatherCodeMapper.toCondition(0, isDay = false))
        assertEquals(WeatherCondition.SNOW, WeatherCodeMapper.toCondition(73, isDay = true))
        assertEquals(WeatherCondition.STORM, WeatherCodeMapper.toCondition(95, isDay = false))
    }

    @Test
    fun parseGeocodingJsonParsesCitiesAndDisplayName() {
        val geoJson = """
            {
              "results": [
                {
                  "name": "Prague",
                  "admin1": "Prague",
                  "country": "Czechia",
                  "latitude": 50.08804,
                  "longitude": 14.42076
                },
                {
                  "name": "Brno",
                  "admin1": "South Moravian",
                  "country": "Czechia",
                  "latitude": 49.19522,
                  "longitude": 16.60796
                }
              ]
            }
        """.trimIndent()

        val cities = OpenMeteoClient.parseGeocodingJson(geoJson)
        assertEquals(2, cities.size)
        assertEquals("Prague, Czechia", cities[0].displayName)
        assertEquals("Brno, South Moravian, Czechia", cities[1].displayName)
    }

    @Test
    fun parseForecastJsonExtracts12HourlySlotsAndCodecRoundTrips() {
        val baseSec = 1_764_500_400L
        val times = (0 until 14).joinToString(",") { (baseSec + it * 3600L).toString() }
        val temps = (0 until 14).joinToString(",") { (5.0 + it).toString() }
        val codes = (0 until 14).joinToString(",") { if (it % 2 == 0) "0" else "61" }
        val isDays = (0 until 14).joinToString(",") { if (it < 6) "1" else "0" }
        val precips = (0 until 14).joinToString(",") { (it * 5).toString() }

        val json = """
            {
              "current": {
                "temperature_2m": 5.2,
                "apparent_temperature": 2.8,
                "weather_code": 0,
                "is_day": 1
              },
              "hourly": {
                "time": [$times],
                "temperature_2m": [$temps],
                "weather_code": [$codes],
                "is_day": [$isDays],
                "precipitation_probability": [$precips]
              }
            }
        """.trimIndent()

        val snapshot = OpenMeteoClient.parseForecastJson(
            jsonBody = json,
            locationLabel = "Prague",
            nowMillis = baseSec * 1000L
        )

        assertEquals(12, snapshot.hourlyForecast.size)
        assertEquals("3°", snapshot.formattedApparentTemperature(TemperatureUnit.CELSIUS))
        assertEquals(0, snapshot.hourlyForecast[0].precipitationProbability)
        assertEquals(5, snapshot.hourlyForecast[1].precipitationProbability)
        assertEquals(WeatherCondition.RAIN, snapshot.hourlyForecast[1].condition)

        val encoded = com.mnml.launcher.data.weather.HourlyForecastCodec.encode(snapshot.hourlyForecast)
        val decoded = com.mnml.launcher.data.weather.HourlyForecastCodec.decode(encoded)
        assertEquals(snapshot.hourlyForecast, decoded)
    }

    @Test
    fun parseForecastJsonExtracts5DailySlotsAndCodecRoundTrips() {
        val baseSec = 1_764_547_200L
        val times = (0 until 6).joinToString(",") { (baseSec + it * 86_400L).toString() }
        val maxTemps = listOf(8.5, 10.2, 6.0, 4.4, 9.1, 11.0).joinToString(",")
        val minTemps = listOf(1.2, 2.5, -1.0, -2.5, 3.0, 4.0).joinToString(",")
        val codes = listOf(0, 2, 61, 73, 3, 0).joinToString(",")
        val precips = listOf(0, 15, 80, 60, 10, 5).joinToString(",")

        val json = """
            {
              "current": {
                "temperature_2m": 6.0,
                "weather_code": 0,
                "is_day": 1
              },
              "daily": {
                "time": [$times],
                "weather_code": [$codes],
                "temperature_2m_max": [$maxTemps],
                "temperature_2m_min": [$minTemps],
                "precipitation_probability_max": [$precips]
              }
            }
        """.trimIndent()

        val snapshot = OpenMeteoClient.parseForecastJson(
            jsonBody = json,
            locationLabel = "Prague",
            nowMillis = baseSec * 1000L
        )

        assertEquals(5, snapshot.dailyForecast.size)
        assertEquals("9°", snapshot.dailyForecast[0].formattedMax(TemperatureUnit.CELSIUS))
        assertEquals("1°", snapshot.dailyForecast[0].formattedMin(TemperatureUnit.CELSIUS))
        assertEquals(WeatherCondition.RAIN, snapshot.dailyForecast[2].condition)
        assertEquals(80, snapshot.dailyForecast[2].precipitationProbability)
        assertEquals(WeatherCondition.SNOW, snapshot.dailyForecast[3].condition)

        val encoded = com.mnml.launcher.data.weather.DailyForecastCodec.encode(snapshot.dailyForecast)
        val decoded = com.mnml.launcher.data.weather.DailyForecastCodec.decode(encoded)
        assertEquals(snapshot.dailyForecast, decoded)
    }
}
