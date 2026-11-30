package com.mnml.launcher

import com.mnml.launcher.data.prefs.TemperatureUnit
import com.mnml.launcher.data.weather.WeatherCodeMapper
import com.mnml.launcher.data.weather.WeatherCondition
import com.mnml.launcher.data.weather.WeatherProvider
import com.mnml.launcher.data.weather.YrNoClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class YrNoWeatherParserTest {

    @Test
    fun parseCompactJsonExtractsTemperatureAndSymbol() {
        val sampleJson = """
            {
              "properties": {
                "timeseries": [
                  {
                    "time": "2026-11-30T15:00:00Z",
                    "data": {
                      "instant": {
                        "details": {
                          "air_temperature": 6.4
                        }
                      },
                      "next_1_hours": {
                        "summary": {
                          "symbol_code": "partlycloudy_night"
                        }
                      }
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val snapshot = YrNoClient.parseCompactJson(sampleJson, locationLabel = "Prague", nowMillis = 999L)
        assertEquals(6.4, snapshot.temperatureCelsius, 0.001)
        assertEquals("6°", snapshot.formattedTemperature(TemperatureUnit.CELSIUS))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, snapshot.condition)
        assertEquals(WeatherProvider.YR_NO, snapshot.provider)
        assertFalse(snapshot.isDay)
        assertEquals("Prague", snapshot.locationLabel)
    }

    @Test
    fun yrSymbolMapperCoversMainWeatherCategories() {
        assertEquals(WeatherCondition.CLEAR_DAY, WeatherCodeMapper.fromYrSymbol("clearsky_day").first)
        assertEquals(WeatherCondition.CLEAR_NIGHT, WeatherCodeMapper.fromYrSymbol("clearsky_night").first)
        assertEquals(WeatherCondition.RAIN, WeatherCodeMapper.fromYrSymbol("heavyrainshowers_day").first)
        assertEquals(WeatherCondition.DRIZZLE, WeatherCodeMapper.fromYrSymbol("lightrain").first)
        assertEquals(WeatherCondition.SNOW, WeatherCodeMapper.fromYrSymbol("sleetshowers_day").first)
        assertEquals(WeatherCondition.STORM, WeatherCodeMapper.fromYrSymbol("rainandthunder").first)
        assertEquals(WeatherCondition.FOG, WeatherCodeMapper.fromYrSymbol("fog").first)
    }
}
