package com.measurepulse.ar.domain.floorplan

import com.measurepulse.ar.domain.math.DimensionFormatter
import com.measurepulse.ar.domain.math.FractionPrecision
import java.util.Locale
import kotlin.math.atan2

/** Writes a floor plan as a spreadsheet (CSV) or a CAD drawing (DXF). Plain text, no Android classes. */
object FloorPlanFiles {

    // ---------- CSV ----------

    fun csv(plan: FloorPlan, title: String): String = buildString {
        fun row(vararg cells: String) { append(cells.joinToString(",") { csvCell(it) }).append("\r\n") }
        fun m(v: Double) = String.format(Locale.US, "%.3f", v)
        fun ft(v: Double) = DimensionFormatter.formatFeetInches(v, FractionPrecision.EIGHTH).replace(DimensionFormatter.NBSP, ' ')

        row("Room", title)
        row("Item", "Metric", "Unit", "Imperial")
        row("Floor area", m(plan.areaSqM), "m2", m(plan.areaSqM * DimensionFormatter.SQ_FT_PER_SQ_M) + " sq ft")
        row("Perimeter", m(plan.perimeterM), "m", ft(plan.perimeterM))
        row("Ceiling height", m(plan.ceilingM), "m", ft(plan.ceilingM))
        row("Volume", m(plan.volumeCuM), "m3", m(plan.volumeCuM * DimensionFormatter.CU_FT_PER_CU_M) + " cu ft")
        row("Net wall area", m(plan.netWallAreaSqM), "m2", m(plan.netWallAreaSqM * DimensionFormatter.SQ_FT_PER_SQ_M) + " sq ft")
        append("\r\n")
        row("Wall", "Length (m)", "Length (ft-in)", "Net area (m2)")
        plan.walls.forEach { w -> row(wallName(plan, w.index), m(w.lengthM), ft(w.lengthM), m(plan.netWallArea(w.index))) }
        if (plan.openings.isNotEmpty()) {
            append("\r\n")
            row("Opening", "Wall", "Width (m)", "Height (m)", "From wall start (m)")
            plan.openings.forEach { o ->
                row(if (o.type == OpeningType.DOOR) "Door" else "Window", wallName(plan, o.wallIndex), m(o.widthM), m(o.heightM), m(o.offsetM))
            }
        }
    }

    /** Quotes when needed, and stops a name like "=1+1" from being run as a formula by the spreadsheet. */
    private fun csvCell(raw: String): String {
        val s = if (raw.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$raw" else raw
        return if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    private fun wallName(plan: FloorPlan, i: Int) =
        FloorPlan.cornerLabel(i) + "-" + FloorPlan.cornerLabel((i + 1) % plan.corners.size)

    // ---------- DXF ----------

    /**
     * AutoCAD R12 ASCII drawing in millimetres: the version every CAD program reads.
     * Layers: WALLS (with gaps at the openings), DOORS, WINDOWS, DIMENSIONS, NOTES.
     */
    fun dxf(plan: FloorPlan, title: String): String {
        val d = Dxf()
        val inwardSign = if (signedArea(plan.corners) >= 0) 1.0 else -1.0
        for (w in plan.walls) {
            if (w.lengthM < 1e-6) continue
            val inward = FloorPlan.leftNormal(w) * inwardSign
            var from = 0.0
            for (o in plan.openingsOn(w.index).sortedBy { it.offsetM }) {
                val start = o.offsetM
                val end = o.offsetM + o.widthM
                if (start > from) d.line("WALLS", FloorPlan.along(w, from), FloorPlan.along(w, start))
                val a = FloorPlan.along(w, start)
                val b = FloorPlan.along(w, end)
                if (o.type == OpeningType.DOOR) {
                    val hinge = if (o.hingeAtStart) a else b
                    val latch = if (o.hingeAtStart) b else a
                    val leaf = hinge + inward * (if (o.swingIn) o.widthM else -o.widthM)
                    d.line("DOORS", hinge, leaf)
                    d.quarterArc("DOORS", hinge, o.widthM, latch, leaf)
                } else {
                    val half = inward * (WINDOW_FRAME_M / 2)
                    d.line("WINDOWS", a + half, b + half)
                    d.line("WINDOWS", a - half, b - half)
                    d.line("WINDOWS", a + half, a - half)
                    d.line("WINDOWS", b + half, b - half)
                }
                from = maxOf(from, end)
            }
            if (from < w.lengthM - 1e-6) d.line("WALLS", FloorPlan.along(w, from), w.b)
            val label = FloorPlan.along(w, w.lengthM / 2) - inward * LABEL_GAP_M
            d.text("DIMENSIONS", label, TEXT_M, String.format(Locale.US, "%.0f", w.lengthM * 1000))
        }
        val left = plan.corners.minOf { it.x }
        val below = plan.corners.maxOf { it.y } + NOTES_GAP_M
        listOf(
            title,
            String.format(Locale.US, "Area %.2f m2  Perimeter %.2f m  Ceiling %.2f m", plan.areaSqM, plan.perimeterM, plan.ceilingM),
            "Units: mm. Phone estimate: check critical sizes with a tape.",
        ).forEachIndexed { i, line -> d.text("NOTES", PlanPoint(left, below + i * TEXT_M * 1.8), TEXT_M, line, centred = false) }
        return d.build()
    }

    private const val WINDOW_FRAME_M = 0.10
    private const val LABEL_GAP_M = 0.25
    private const val NOTES_GAP_M = 0.80
    private const val TEXT_M = 0.15

    private fun signedArea(ps: List<PlanPoint>): Double =
        ps.indices.sumOf { i -> val q = ps[(i + 1) % ps.size]; ps[i].x * q.y - q.x * ps[i].y } / 2

    private class Dxf {
        private val entities = StringBuilder()
        private fun n(v: Double) = String.format(Locale.US, "%.3f", v)
        private fun StringBuilder.pair(code: Int, value: String) { append(code).append("\r\n").append(value).append("\r\n") }

        // The plan's y runs down the screen; CAD y runs up.
        private fun x(p: PlanPoint) = p.x * 1000
        private fun y(p: PlanPoint) = -p.y * 1000

        fun line(layer: String, a: PlanPoint, b: PlanPoint) = with(entities) {
            pair(0, "LINE"); pair(8, layer)
            pair(10, n(x(a))); pair(20, n(y(a))); pair(30, "0.0")
            pair(11, n(x(b))); pair(21, n(y(b))); pair(31, "0.0")
        }

        /** The 90-degree swing between two points around [centre]. DXF arcs always run counter-clockwise. */
        fun quarterArc(layer: String, centre: PlanPoint, radiusM: Double, p: PlanPoint, q: PlanPoint) = with(entities) {
            fun angle(t: PlanPoint) = (Math.toDegrees(atan2(y(t) - y(centre), x(t) - x(centre))) + 360) % 360
            val a = angle(p)
            val b = angle(q)
            val forward = (b - a + 360) % 360 < 180
            pair(0, "ARC"); pair(8, layer)
            pair(10, n(x(centre))); pair(20, n(y(centre))); pair(30, "0.0")
            pair(40, n(radiusM * 1000))
            pair(50, n(if (forward) a else b)); pair(51, n(if (forward) b else a))
        }

        fun text(layer: String, at: PlanPoint, heightM: Double, value: String, centred: Boolean = true) = with(entities) {
            pair(0, "TEXT"); pair(8, layer)
            pair(10, n(x(at))); pair(20, n(y(at))); pair(30, "0.0")
            pair(40, n(heightM * 1000)); pair(1, ascii(value))
            if (centred) { pair(72, "1"); pair(11, n(x(at))); pair(21, n(y(at))); pair(31, "0.0") }
        }

        /** R12 files are ASCII; other letters are written as \U+XXXX, which CAD programs show correctly. */
        private fun ascii(s: String) = buildString {
            for (c in s) when {
                c.code in 32..126 -> append(c)
                c.code < 32 -> append(' ')
                else -> append(String.format(Locale.US, "\\U+%04X", c.code))
            }
        }

        fun build(): String = buildString {
            pair(0, "SECTION"); pair(2, "HEADER")
            pair(9, "\$ACADVER"); pair(1, "AC1009")
            pair(9, "\$INSUNITS"); pair(70, "4")
            pair(0, "ENDSEC")
            pair(0, "SECTION"); pair(2, "TABLES")
            pair(0, "TABLE"); pair(2, "LAYER"); pair(70, LAYERS.size.toString())
            for ((name, colour) in LAYERS) { pair(0, "LAYER"); pair(2, name); pair(70, "0"); pair(62, colour.toString()); pair(6, "CONTINUOUS") }
            pair(0, "ENDTAB"); pair(0, "ENDSEC")
            pair(0, "SECTION"); pair(2, "ENTITIES")
            append(entities)
            pair(0, "ENDSEC"); pair(0, "EOF")
        }

        private companion object {
            val LAYERS = listOf("WALLS" to 7, "DOORS" to 3, "WINDOWS" to 5, "DIMENSIONS" to 1, "NOTES" to 8)
        }
    }
}
