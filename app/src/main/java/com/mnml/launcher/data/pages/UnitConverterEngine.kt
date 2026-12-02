package com.mnml.launcher.data.pages

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

enum class ConverterCategory(
    val labelEn: String,
    val labelCs: String
) {
    LENGTH("Length", "Délka"),
    MASS("Mass", "Hmotnost"),
    TEMPERATURE("Temp", "Teplota"),
    SPEED("Speed", "Rychlost"),
    VOLUME("Volume", "Objem");

    fun label(isCzech: Boolean): String = if (isCzech) labelCs else labelEn
}

data class ConverterUnit(
    val id: String,
    val symbol: String,
    val nameEn: String,
    val nameCs: String,
    val category: ConverterCategory,
    val toBaseFactor: Double = 1.0
) {
    fun name(isCzech: Boolean): String = if (isCzech) nameCs else nameEn
}

/**
 * Fully offline, zero-permission unit conversion engine for Length, Mass, Temperature, Speed, and Volume.
 */
object UnitConverterEngine {

    val allUnits: List<ConverterUnit> = listOf(
        // Length (base: meter)
        ConverterUnit("mm", "mm", "Millimeter", "Milimetr", ConverterCategory.LENGTH, 0.001),
        ConverterUnit("cm", "cm", "Centimeter", "Centimetr", ConverterCategory.LENGTH, 0.01),
        ConverterUnit("m", "m", "Meter", "Metr", ConverterCategory.LENGTH, 1.0),
        ConverterUnit("km", "km", "Kilometer", "Kilometr", ConverterCategory.LENGTH, 1_000.0),
        ConverterUnit("in", "in", "Inch", "Palec", ConverterCategory.LENGTH, 0.0254),
        ConverterUnit("ft", "ft", "Foot", "Stopa", ConverterCategory.LENGTH, 0.3048),
        ConverterUnit("mi", "mi", "Mile", "Míle", ConverterCategory.LENGTH, 1_609.344),

        // Mass (base: kilogram)
        ConverterUnit("g", "g", "Gram", "Gram", ConverterCategory.MASS, 0.001),
        ConverterUnit("kg", "kg", "Kilogram", "Kilogram", ConverterCategory.MASS, 1.0),
        ConverterUnit("t", "t", "Metric Ton", "Tuna", ConverterCategory.MASS, 1_000.0),
        ConverterUnit("oz", "oz", "Ounce", "Unce", ConverterCategory.MASS, 0.028349523125),
        ConverterUnit("lb", "lb", "Pound", "Libra", ConverterCategory.MASS, 0.45359237),

        // Temperature (custom formulas)
        ConverterUnit("c", "°C", "Celsius", "Celsia", ConverterCategory.TEMPERATURE),
        ConverterUnit("f", "°F", "Fahrenheit", "Fahrenheit", ConverterCategory.TEMPERATURE),
        ConverterUnit("k", "K", "Kelvin", "Kelvin", ConverterCategory.TEMPERATURE),

        // Speed (base: m/s)
        ConverterUnit("kmh", "km/h", "km/h", "km/h", ConverterCategory.SPEED, 1.0 / 3.6),
        ConverterUnit("ms", "m/s", "m/s", "m/s", ConverterCategory.SPEED, 1.0),
        ConverterUnit("mph", "mph", "mph", "mph", ConverterCategory.SPEED, 0.44704),
        ConverterUnit("kn", "kn", "Knots", "Uzly", ConverterCategory.SPEED, 0.5144444444444445),

        // Volume (base: liter)
        ConverterUnit("ml", "ml", "Milliliter", "Mililitr", ConverterCategory.VOLUME, 0.001),
        ConverterUnit("l", "l", "Liter", "Litr", ConverterCategory.VOLUME, 1.0),
        ConverterUnit("cup", "cup", "US Cup", "Šálek (US)", ConverterCategory.VOLUME, 0.2365882365),
        ConverterUnit("floz", "fl oz", "US fl oz", "Tekutá unce", ConverterCategory.VOLUME, 0.0295735295625),
        ConverterUnit("gal", "gal", "US Gallon", "Galon (US)", ConverterCategory.VOLUME, 3.785411784)
    )

    fun unitsFor(category: ConverterCategory): List<ConverterUnit> =
        allUnits.filter { it.category == category }

    fun defaultPair(category: ConverterCategory): Pair<ConverterUnit, ConverterUnit> {
        val list = unitsFor(category)
        return when (category) {
            ConverterCategory.LENGTH -> list.first { it.id == "cm" } to list.first { it.id == "in" }
            ConverterCategory.MASS -> list.first { it.id == "kg" } to list.first { it.id == "lb" }
            ConverterCategory.TEMPERATURE -> list.first { it.id == "c" } to list.first { it.id == "f" }
            ConverterCategory.SPEED -> list.first { it.id == "kmh" } to list.first { it.id == "mph" }
            ConverterCategory.VOLUME -> list.first { it.id == "l" } to list.first { it.id == "gal" }
        }
    }

    fun convert(value: Double, from: ConverterUnit, to: ConverterUnit): Double {
        if (from.id == to.id) return value
        if (from.category == ConverterCategory.TEMPERATURE) {
            val celsius = when (from.id) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> value
            }
            return when (to.id) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                "k" -> celsius + 273.15
                else -> celsius
            }
        }
        val base = value * from.toBaseFactor
        return base / to.toBaseFactor
    }

    fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        val clean = if (abs(value) < 1e-12) 0.0 else value
        if (abs(clean) >= 1e10 || (clean != 0.0 && abs(clean) < 1e-5)) {
            return String.format(java.util.Locale.US, "%.5g", clean)
        }
        return runCatching {
            BigDecimal.valueOf(clean)
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        }.getOrElse { clean.toString() }
    }
}
