package com.measurepulse.ar.data.ar

import com.measurepulse.ar.domain.math.DimensionFormatter
import com.measurepulse.ar.domain.math.FractionPrecision
import com.measurepulse.ar.domain.math.UnitSystem
import java.util.Locale

/** One finished AR measurement, ready to be named, saved and shared. */
data class ArReading(
    val mode: MeasureMode,
    val lengthM: Double? = null,
    val areaSqM: Double = 0.0,
    val angleDeg: Double? = null,
    val accuracyM: Double = 0.0,
) {
    val isHeight: Boolean get() = mode == MeasureMode.HEIGHT

    /** Suggested name before the user types one. */
    val defaultName: String
        get() = when (mode) {
            MeasureMode.HEIGHT -> "Height"
            MeasureMode.PATH -> if (areaSqM >= MIN_AREA_SQM) "Area" else "Path"
            MeasureMode.ANGLE -> "Angle"
            MeasureMode.BOX_FIT -> "Gap"
            else -> "Length"
        }

    /** Main value, e.g. `2.42 m` or `90.0°`. */
    fun primary(system: UnitSystem, precision: FractionPrecision): String =
        angleDeg?.let { String.format(Locale.US, "%.1f°", it) }
            ?: DimensionFormatter.formatLength(lengthM ?: 0.0, system, precision)

    /** Everything on one line: both unit systems, plus the enclosed area of a path. */
    fun summary(system: UnitSystem, precision: FractionPrecision): String {
        if (angleDeg != null) return primary(system, precision)
        val other = if (system == UnitSystem.METRIC) UnitSystem.IMPERIAL else UnitSystem.METRIC
        val length = "${primary(system, precision)} (${DimensionFormatter.formatLength(lengthM ?: 0.0, other, precision)})"
        return if (areaSqM < MIN_AREA_SQM) length else "$length • ${DimensionFormatter.formatArea(areaSqM, system)}"
    }

    companion object {
        /** Below this a path is just a line, not an outline. */
        const val MIN_AREA_SQM = 0.05
    }
}

/** Correcting the tape with one length the user knows for sure (a door, a sheet of paper, a real tape). */
object TapeCalibration {
    val AR_SCALE_RANGE = 0.80..1.25
    val CAMERA_HEIGHT_RANGE = 0.5..2.5
    /** Shorter references make the correction itself too rough. */
    const val MIN_REFERENCE_M = 0.20

    /** New ARCore scale factor, or null when the two lengths differ too much to be a calibration. */
    fun arScale(currentScale: Double, measuredM: Double, knownM: Double): Double? =
        corrected(currentScale, measuredM, knownM)?.takeIf { it in AR_SCALE_RANGE }

    /** Gyro floor distances grow in step with the camera height, so the height itself is what gets corrected. */
    fun cameraHeight(currentHeightM: Double, measuredM: Double, knownM: Double): Double? =
        corrected(currentHeightM, measuredM, knownM)?.takeIf { it in CAMERA_HEIGHT_RANGE }

    private fun corrected(current: Double, measuredM: Double, knownM: Double): Double? =
        if (measuredM < MIN_REFERENCE_M || knownM < MIN_REFERENCE_M) null else current * knownM / measuredM
}

/** Chooses between ARCore's hits under the reticle. */
object HitRanking {
    /** Closer than this, a tracked plane and a depth pixel are the same surface. */
    const val SAME_SURFACE_M = 0.04

    /**
     * Index of the best hit. Depth sees real objects first, but on a surface ARCore has already mapped
     * as a plane the plane is steadier, so it wins when both describe the same surface.
     */
    fun best(hits: List<Pair<HitSource, Double>>): Int? {
        fun nearest(source: HitSource) = hits.indices.filter { hits[it].first == source }.minByOrNull { hits[it].second }
        val depth = nearest(HitSource.DEPTH)
        val plane = nearest(HitSource.PLANE)
        if (depth != null && plane != null) {
            val gap = kotlin.math.abs(hits[depth].second - hits[plane].second)
            return if (gap <= maxOf(SAME_SURFACE_M, hits[plane].second * 0.02)) plane else depth
        }
        return depth ?: plane ?: nearest(HitSource.FEATURE)
    }
}
