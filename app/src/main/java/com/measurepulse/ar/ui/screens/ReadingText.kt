package com.measurepulse.ar.ui.screens

import com.measurepulse.ar.data.ar.ArReading
import com.measurepulse.ar.data.local.RoomScanEntity
import com.measurepulse.ar.data.local.ScanCategory
import com.measurepulse.ar.domain.math.DimensionFormatter
import com.measurepulse.ar.domain.math.FractionPrecision
import com.measurepulse.ar.domain.math.LengthUnit
import com.measurepulse.ar.domain.math.UnitSystem

/** The main number of a saved reading (everything that isn't a room), in the user's current units. */
fun RoomScanEntity.readingValue(system: UnitSystem, precision: FractionPrecision): String = when (category) {
    ScanCategory.CALIPER ->
        // Small parts read better in millimetres or decimal inches.
        DimensionFormatter.formatLength(widthM, if (system == UnitSystem.METRIC) LengthUnit.MILLIMETERS else LengthUnit.INCHES)
    ScanCategory.RANGEFINDER -> "↕ " + DimensionFormatter.formatLength(ceilingM, system, precision)
    ScanCategory.MEASUREMENT -> when {
        ceilingM > 0.0 -> "↕ " + DimensionFormatter.formatLength(ceilingM, system, precision)
        areaSqM >= ArReading.MIN_AREA_SQM -> DimensionFormatter.formatArea(areaSqM, system)
        widthM > 0.0 -> DimensionFormatter.formatLength(widthM, system, precision)
        else -> detail ?: title
    }
    ScanCategory.LEVEL -> detail?.takeIf { it.length <= 14 } ?: "Level"
    else -> DimensionFormatter.formatArea(areaSqM, system)
}

/** Text used when a reading is shared. */
fun RoomScanEntity.shareText(system: UnitSystem, precision: FractionPrecision): String = buildString {
    append(title).append(": ").append(detail ?: readingValue(system, precision))
    if (!isSample) append("\n").append(qualityLabel).append(" (phone estimate)")
    append("\nMeasured with AR Tape Measure: 3D Room Plan")
}
