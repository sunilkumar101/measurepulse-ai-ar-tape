package com.measurepulse.ar.domain.floorplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FloorPlanFilesTest {
    private val plan = FloorPlan.rectangle(4.0, 3.0, 2.6).addOpening(0, OpeningType.DOOR).addOpening(2, OpeningType.WINDOW)

    /** DXF as (code, value) pairs, split into entities. */
    private fun entities(dxf: String): List<Map<Int, String>> {
        val pairs = dxf.trimEnd().split("\r\n").chunked(2).map { it[0].toInt() to it[1] }
        val start = pairs.indexOfFirst { it == 2 to "ENTITIES" } + 1
        val out = mutableListOf<MutableMap<Int, String>>()
        for ((code, value) in pairs.drop(start)) {
            if (code == 0) out += mutableMapOf(0 to value) else out.last()[code] = value
        }
        return out.filter { it[0] !in setOf("ENDSEC", "EOF") }
    }

    @Test fun dxf_isWellFormed() {
        val dxf = FloorPlanFiles.dxf(plan, "Küche")
        val lines = dxf.trimEnd().split("\r\n")
        assertEquals("codes and values come in pairs", 0, lines.size % 2)
        assertEquals("EOF", lines.last())
        assertEquals(lines.count { it == "SECTION" }, lines.count { it == "ENDSEC" })
        assertTrue("only ASCII", dxf.all { it.code < 127 })
        assertTrue(dxf.contains("K\\U+00FCche"))
    }

    @Test fun dxf_wallsAreInMillimetresWithGapsAtOpenings() {
        val e = entities(FloorPlanFiles.dxf(plan, "Room"))
        val walls = e.filter { it[0] == "LINE" && it[8] == "WALLS" }
        // 4 walls, two of them split by an opening.
        assertEquals(6, walls.size)
        val total = walls.sumOf { abs(it[11]!!.toDouble() - it[10]!!.toDouble()) + abs(it[21]!!.toDouble() - it[20]!!.toDouble()) }
        assertEquals(14000.0 - 900.0 - 1200.0, total, 0.01)
        assertEquals(4, e.count { it[8] == "WINDOWS" })
        assertTrue(e.any { it[8] == "DIMENSIONS" && it[1] == "4000" })
    }

    @Test fun dxf_doorSwingsAQuarterTurnIntoTheRoom() {
        for (corners in listOf(plan.corners, plan.corners.reversed())) {
            val p = FloorPlan(corners).addOpening(0, OpeningType.DOOR)
            val e = entities(FloorPlanFiles.dxf(p, "Room"))
            val arc = e.single { it[0] == "ARC" }
            assertEquals(90.0, (arc[51]!!.toDouble() - arc[50]!!.toDouble() + 360) % 360, 0.01)
            val leaf = e.single { it[0] == "LINE" && it[8] == "DOORS" }
            assertTrue("leaf ends inside the room", leaf[11]!!.toDouble() in 0.0..4000.0 && -leaf[21]!!.toDouble() in 1.0..2999.0)
        }
    }

    @Test fun csv_hasEveryWallAndOpening() {
        val csv = FloorPlanFiles.csv(plan, "Kitchen, first floor")
        assertTrue(csv.startsWith("Room,\"Kitchen, first floor\"\r\n"))
        assertTrue(csv.contains("Floor area,12.000,m2,129.167 sq ft"))
        assertTrue(csv.contains("A-B,4.000,"))
        assertTrue(csv.contains("D-A,3.000,"))
        assertTrue(csv.contains("Door,A-B,0.900,2.100,1.550"))
        assertTrue("inches are quoted", csv.contains("\"13' 1 1/2\"\"\""))
    }

    @Test fun csv_neverStartsAFormula() {
        val csv = FloorPlanFiles.csv(plan, "=HYPERLINK(1)")
        assertTrue(csv.startsWith("Room,'=HYPERLINK(1)"))
        assertFalse(csv.contains(",="))
    }
}
