package com.mnml.launcher.data.weather

import androidx.compose.runtime.Immutable
import com.mnml.launcher.data.prefs.TemperatureUnit
import kotlin.math.roundToInt

enum class WeatherProvider {
    YR_NO,
    OPEN_METEO
}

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
data class HourlyForecastPoint(
    val epochMillis: Long,
    val temperatureCelsius: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val precipitationProbability: Int? = null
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
data class DailyForecastPoint(
    val epochMillis: Long,
    val weatherCode: Int,
    val tempMaxCelsius: Double,
    val tempMinCelsius: Double,
    val precipitationProbability: Int? = null
) {
    val condition: WeatherCondition
        get() = WeatherCodeMapper.toCondition(weatherCode, isDay = true)

    fun formattedMax(unit: TemperatureUnit): String = formatTemp(tempMaxCelsius, unit)

    fun formattedMin(unit: TemperatureUnit): String = formatTemp(tempMinCelsius, unit)

    private fun formatTemp(celsius: Double, unit: TemperatureUnit): String {
        val value = when (unit) {
            TemperatureUnit.CELSIUS -> celsius
            TemperatureUnit.FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0
        }
        return "${value.roundToInt()}°"
    }
}

@Immutable
data class WeatherSnapshot(
    val temperatureCelsius: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val locationLabel: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val provider: WeatherProvider = WeatherProvider.OPEN_METEO,
    val conditionOverride: WeatherCondition? = null,
    val apparentTemperatureCelsius: Double? = null,
    val hourlyForecast: List<HourlyForecastPoint> = emptyList(),
    val dailyForecast: List<DailyForecastPoint> = emptyList()
) {
    val condition: WeatherCondition
        get() = conditionOverride ?: WeatherCodeMapper.toCondition(weatherCode, isDay)

    fun formattedTemperature(unit: TemperatureUnit): String {
        val value = when (unit) {
            TemperatureUnit.CELSIUS -> temperatureCelsius
            TemperatureUnit.FAHRENHEIT -> temperatureCelsius * 9.0 / 5.0 + 32.0
        }
        return "${value.roundToInt()}°"
    }

    fun formattedApparentTemperature(unit: TemperatureUnit): String? {
        val apparent = apparentTemperatureCelsius ?: return null
        val value = when (unit) {
            TemperatureUnit.CELSIUS -> apparent
            TemperatureUnit.FAHRENHEIT -> apparent * 9.0 / 5.0 + 32.0
        }
        return "${value.roundToInt()}°"
    }
}

object HourlyForecastCodec {
    fun encode(items: List<HourlyForecastPoint>): String =
        items.joinToString(";") { p ->
            "${p.epochMillis},${p.temperatureCelsius},${p.weatherCode},${if (p.isDay) 1 else 0},${p.precipitationProbability ?: -1}"
        }

    fun decode(raw: String?): List<HourlyForecastPoint> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(",")
            if (parts.size < 4) return@mapNotNull null
            val epoch = parts[0].toLongOrNull() ?: return@mapNotNull null
            val temp = parts[1].toDoubleOrNull() ?: return@mapNotNull null
            val code = parts[2].toIntOrNull() ?: return@mapNotNull null
            val isDay = parts[3] != "0"
            val precip = parts.getOrNull(4)?.toIntOrNull()?.takeIf { it >= 0 }
            HourlyForecastPoint(
                epochMillis = epoch,
                temperatureCelsius = temp,
                weatherCode = code,
                isDay = isDay,
                precipitationProbability = precip
            )
        }
    }
}

object DailyForecastCodec {
    fun encode(items: List<DailyForecastPoint>): String =
        items.joinToString(";") { p ->
            "${p.epochMillis},${p.weatherCode},${p.tempMaxCelsius},${p.tempMinCelsius},${p.precipitationProbability ?: -1}"
        }

    fun decode(raw: String?): List<DailyForecastPoint> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(",")
            if (parts.size < 4) return@mapNotNull null
            val epoch = parts[0].toLongOrNull() ?: return@mapNotNull null
            val code = parts[1].toIntOrNull() ?: return@mapNotNull null
            val maxC = parts[2].toDoubleOrNull() ?: return@mapNotNull null
            val minC = parts[3].toDoubleOrNull() ?: return@mapNotNull null
            val precip = parts.getOrNull(4)?.toIntOrNull()?.takeIf { it >= 0 }
            DailyForecastPoint(
                epochMillis = epoch,
                weatherCode = code,
                tempMaxCelsius = maxC,
                tempMinCelsius = minC,
                precipitationProbability = precip
            )
        }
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

    /**
     * Maps MET Norway (Yr.no) symbol_code (e.g. "clearsky_day", "partlycloudy_night",
     * "lightrainshowers_day", "heavyrainandthunder") to [WeatherCondition] + WMO code equivalent.
     */
    fun fromYrSymbol(symbolCode: String): Pair<WeatherCondition, Int> {
        val s = symbolCode.lowercase()
        val isNight = s.endsWith("_night")
        return when {
            "thunder" in s -> WeatherCondition.STORM to 95
            "snow" in s || "sleet" in s -> WeatherCondition.SNOW to 73
            "fog" in s -> WeatherCondition.FOG to 45
            "lightrain" in s -> WeatherCondition.DRIZZLE to 51
            "rain" in s -> WeatherCondition.RAIN to 61
            "clearsky" in s -> (if (isNight) WeatherCondition.CLEAR_NIGHT else WeatherCondition.CLEAR_DAY) to 0
            "fair" in s || "partlycloudy" in s -> WeatherCondition.PARTLY_CLOUDY to 2
            "cloudy" in s -> WeatherCondition.CLOUDY to 3
            else -> WeatherCondition.CLOUDY to 3
        }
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
