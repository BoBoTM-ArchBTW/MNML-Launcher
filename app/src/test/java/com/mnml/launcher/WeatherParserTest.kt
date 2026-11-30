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
}
