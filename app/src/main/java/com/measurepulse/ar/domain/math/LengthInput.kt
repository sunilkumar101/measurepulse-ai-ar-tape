package com.measurepulse.ar.domain.math

import java.util.Locale

/** Reads lengths the way people type them: "5.4", "540 cm", "17' 8 5/8\"", "8 ft", "30 in". */
object LengthInput {
    private val suffixes = listOf(
        "mm" to 0.001, "cm" to 0.01, "m" to 1.0,
        "feet" to DimensionFormatter.METERS_PER_FOOT, "ft" to DimensionFormatter.METERS_PER_FOOT,
        "inches" to DimensionFormatter.METERS_PER_INCH, "inch" to DimensionFormatter.METERS_PER_INCH, "in" to DimensionFormatter.METERS_PER_INCH,
    )

    /** Metres, or null when it isn't a length inside [range]. A bare number means metres or feet, by [system]. */
    fun parse(text: String, system: UnitSystem, range: ClosedFloatingPointRange<Double> = 0.1..50.0): Double? {
        val t = text.trim().lowercase(Locale.US)
        val withUnit = suffixes.firstOrNull { t.endsWith(it.first) }?.let { (unit, factor) -> number(t.removeSuffix(unit))?.times(factor) }
        val value = withUnit
            ?: number(t)?.let { if (system == UnitSystem.METRIC) it else it * DimensionFormatter.METERS_PER_FOOT }
            ?: DimensionFormatter.parseFeetInches(text)
        return value?.takeIf { it in range }
    }

    /** What to show in the text field for a stored length. */
    fun format(meters: Double, system: UnitSystem): String =
        if (system == UnitSystem.METRIC) String.format(Locale.US, "%.2f", meters)
        else DimensionFormatter.formatFeetInches(meters, FractionPrecision.EIGHTH).replace(DimensionFormatter.NBSP, ' ')

    private fun number(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
}
