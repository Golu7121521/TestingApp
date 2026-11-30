package com.advanced.calculator.domain.converter

enum class UnitCategory(val displayName: String) {
    LENGTH("Length"), WEIGHT("Weight"), TEMPERATURE("Temperature"), AREA("Area"),
    VOLUME("Volume"), SPEED("Speed"), TIME("Time"), DATA_STORAGE("Data Storage"),
    ENERGY("Energy"), PRESSURE("Pressure")
}

data class MeasurementUnit(val id: String, val name: String, val symbol: String, val factorToBase: Double)

object UnitConverterEngine {
    private val unitsByCategory: Map<UnitCategory, List<MeasurementUnit>> = mapOf(
        UnitCategory.LENGTH to listOf(
            MeasurementUnit("m", "Meter", "m", 1.0),
            MeasurementUnit("km", "Kilometer", "km", 1000.0),
            MeasurementUnit("cm", "Centimeter", "cm", 0.01),
            MeasurementUnit("mm", "Millimeter", "mm", 0.001),
            MeasurementUnit("mi", "Mile", "mi", 1609.344),
            MeasurementUnit("yd", "Yard", "yd", 0.9144),
            MeasurementUnit("ft", "Foot", "ft", 0.3048),
            MeasurementUnit("in", "Inch", "in", 0.0254)
        ),
        UnitCategory.WEIGHT to listOf(
            MeasurementUnit("kg", "Kilogram", "kg", 1.0),
            MeasurementUnit("g", "Gram", "g", 0.001),
            MeasurementUnit("mg", "Milligram", "mg", 1e-6),
            MeasurementUnit("t", "Metric Ton", "t", 1000.0),
            MeasurementUnit("lb", "Pound", "lb", 0.45359237),
            MeasurementUnit("oz", "Ounce", "oz", 0.028349523125)
        ),
        UnitCategory.TEMPERATURE to listOf(
            MeasurementUnit("c", "Celsius", "°C", 1.0),
            MeasurementUnit("f", "Fahrenheit", "°F", 1.0),
            MeasurementUnit("k", "Kelvin", "K", 1.0)
        ),
        UnitCategory.AREA to listOf(
            MeasurementUnit("sqm", "Square Meter", "m²", 1.0),
            MeasurementUnit("sqkm", "Square Kilometer", "km²", 1e6),
            MeasurementUnit("sqcm", "Square Centimeter", "cm²", 1e-4),
            MeasurementUnit("ha", "Hectare", "ha", 10000.0),
            MeasurementUnit("ac", "Acre", "ac", 4046.8564224),
            MeasurementUnit("sqft", "Square Foot", "ft²", 0.09290304)
        ),
        UnitCategory.VOLUME to listOf(
            MeasurementUnit("l", "Liter", "L", 1.0),
            MeasurementUnit("ml", "Milliliter", "mL", 0.001),
            MeasurementUnit("m3", "Cubic Meter", "m³", 1000.0),
            MeasurementUnit("gal_us", "US Gallon", "gal", 3.785411784),
            MeasurementUnit("floz_us", "US Fluid Ounce", "fl oz", 0.0295735295625),
            MeasurementUnit("ft3", "Cubic Foot", "ft³", 28.316846592)
        ),
        UnitCategory.SPEED to listOf(
            MeasurementUnit("mps", "Meters per second", "m/s", 1.0),
            MeasurementUnit("kmh", "Kilometers per hour", "km/h", 1.0 / 3.6),
            MeasurementUnit("mph", "Miles per hour", "mph", 0.44704),
            MeasurementUnit("kn", "Knot", "kn", 0.5144444444444445),
            MeasurementUnit("fps", "Feet per second", "ft/s", 0.3048)
        ),
        UnitCategory.TIME to listOf(
            MeasurementUnit("s", "Second", "s", 1.0),
            MeasurementUnit("ms", "Millisecond", "ms", 0.001),
            MeasurementUnit("min", "Minute", "min", 60.0),
            MeasurementUnit("hr", "Hour", "h", 3600.0),
            MeasurementUnit("day", "Day", "d", 86400.0),
            MeasurementUnit("wk", "Week", "wk", 604800.0),
            MeasurementUnit("yr", "Year (365 days)", "yr", 31536000.0)
        ),
        UnitCategory.DATA_STORAGE to listOf(
            MeasurementUnit("b", "Byte", "B", 1.0),
            MeasurementUnit("bit", "Bit", "bit", 0.125),
            MeasurementUnit("kb", "Kilobyte (KB)", "KB", 1024.0),
            MeasurementUnit("mb", "Megabyte (MB)", "MB", 1024.0 * 1024.0),
            MeasurementUnit("gb", "Gigabyte (GB)", "GB", 1024.0 * 1024.0 * 1024.0),
            MeasurementUnit("tb", "Terabyte (TB)", "TB", 1024.0 * 1024.0 * 1024.0 * 1024.0)
        ),
        UnitCategory.ENERGY to listOf(
            MeasurementUnit("j", "Joule", "J", 1.0),
            MeasurementUnit("kj", "Kilojoule", "kJ", 1000.0),
            MeasurementUnit("cal", "Calorie", "cal", 4.184),
            MeasurementUnit("kcal", "Kilocalorie", "kcal", 4184.0),
            MeasurementUnit("wh", "Watt-hour", "Wh", 3600.0),
            MeasurementUnit("kwh", "Kilowatt-hour", "kWh", 3600000.0)
        ),
        UnitCategory.PRESSURE to listOf(
            MeasurementUnit("pa", "Pascal", "Pa", 1.0),
            MeasurementUnit("kpa", "Kilopascal", "kPa", 1000.0),
            MeasurementUnit("mpa", "Megapascal", "MPa", 1e6),
            MeasurementUnit("bar", "Bar", "bar", 100000.0),
            MeasurementUnit("atm", "Atmosphere", "atm", 101325.0),
            MeasurementUnit("psi", "PSI", "psi", 6894.75729)
        )
    )

    fun getUnits(category: UnitCategory): List<MeasurementUnit> = unitsByCategory[category].orEmpty()

    fun convert(value: Double, from: MeasurementUnit, to: MeasurementUnit, category: UnitCategory): Double {
        if (from.id == to.id) return value
        if (category == UnitCategory.TEMPERATURE) {
            val c = when (from.id) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> value
            }
            return when (to.id) {
                "c" -> c
                "f" -> (c * 9.0 / 5.0) + 32.0
                "k" -> c + 273.15
                else -> c
            }
        }
        return (value * from.factorToBase) / to.factorToBase
    }
}
