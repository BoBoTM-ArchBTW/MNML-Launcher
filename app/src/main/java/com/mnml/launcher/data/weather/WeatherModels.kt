package com.mnml.launcher.data.weather

import androidx.compose.runtime.Immutable
import com.mnml.launcher.data.prefs.TemperatureUnit
import kotlin.math.roundToInt

enum class WeatherCondition {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    SNOW,
    STORM
}

@Immutable
data class WeatherSnapshot(
    val temperatureCelsius: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val locationLabel: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val condition: WeatherCondition
        get() = WeatherCodeMapper.toCondition(weatherCode, isDay)

    fun formattedTemperature(unit: TemperatureUnit): String {
        val value = when (unit) {
            TemperatureUnit.CELSIUS -> temperatureCelsius
            TemperatureUnit.FAHRENHEIT -> temperatureCelsius * 9.0 / 5.0 + 32.0
        }
        return "${value.roundToInt()}°"
    }
}

@Immutable
data class CitySearchResult(
    val name: String,
    val admin1: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double
) {
    val displayName: String
        get() = listOfNotNull(
            name.takeIf { it.isNotBlank() },
            admin1?.takeIf { it.isNotBlank() && it != name },
            country?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
}

object WeatherCodeMapper {
    fun toCondition(code: Int, isDay: Boolean): WeatherCondition = when (code) {
        0 -> if (isDay) WeatherCondition.CLEAR_DAY else WeatherCondition.CLEAR_NIGHT
        1, 2 -> WeatherCondition.PARTLY_CLOUDY
        3 -> WeatherCondition.CLOUDY
        45, 48 -> WeatherCondition.FOG
        51, 53, 55, 56, 57 -> WeatherCondition.DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
        95, 96, 99 -> WeatherCondition.STORM
        else -> WeatherCondition.CLOUDY
    }

    fun englishDescription(condition: WeatherCondition): String = when (condition) {
        WeatherCondition.CLEAR_DAY, WeatherCondition.CLEAR_NIGHT -> "Clear"
        WeatherCondition.PARTLY_CLOUDY -> "Partly cloudy"
        WeatherCondition.CLOUDY -> "Cloudy"
        WeatherCondition.FOG -> "Fog"
        WeatherCondition.DRIZZLE -> "Drizzle"
        WeatherCondition.RAIN -> "Rain"
        WeatherCondition.SNOW -> "Snow"
        WeatherCondition.STORM -> "Storm"
    }

    fun czechDescription(condition: WeatherCondition): String = when (condition) {
        WeatherCondition.CLEAR_DAY, WeatherCondition.CLEAR_NIGHT -> "Jasno"
        WeatherCondition.PARTLY_CLOUDY -> "Polojasno"
        WeatherCondition.CLOUDY -> "Zataženo"
        WeatherCondition.FOG -> "Mlha"
        WeatherCondition.DRIZZLE -> "Mrholení"
        WeatherCondition.RAIN -> "Déšť"
        WeatherCondition.SNOW -> "Sníh"
        WeatherCondition.STORM -> "Bouřka"
    }
}
