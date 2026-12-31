package com.measurepulse.ar.data.ar

import com.measurepulse.ar.domain.math.FractionPrecision
import com.measurepulse.ar.domain.math.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeightAndReadingTest {
    private val up = Vec3(0.0, 1.0, 0.0)
    private var nextId = 1L
    private fun pt(x: Double, y: Double, z: Double, acc: Double = 0.01) = MeasurePoint(nextId++, Vec3(x, y, z), acc)
    private fun session(mode: MeasureMode, vararg p: MeasurePoint) = p.fold(MeasurementSession().withMode(mode)) { s, x -> s.add(x) }

    // ---------- Height ----------

    @Test fun upright_findsTheTopStraightAboveTheBase() {
        val camera = Vec3(0.0, 1.5, 0.0)
        val top = Vec3(0.0, 2.6, -3.0)
        val hit = SpatialMath.uprightPoint(Vec3(0.0, 0.0, -3.0), up, camera, top - camera)!!
        assertEquals(2.6, hit.y, 1e-9)
        assertEquals(-3.0, hit.z, 1e-9)
    }

    @Test fun upright_aimingToTheSideDoesNotChangeTheHeight() {
        val camera = Vec3(0.0, 1.5, 0.0)
        val hit = SpatialMath.uprightPoint(Vec3(0.0, 0.0, -3.0), up, camera, Vec3(0.4, 2.6, -3.0) - camera)!!
        assertEquals(2.6, hit.y, 1e-9)
        assertEquals(0.0, hit.x, 1e-9)
    }

    @Test fun upright_worksInTheSensorEnginesZUpWorld() {
        val z = SensorFloorMath.UP
        val camera = SensorFloorMath.camera(1.5)
        val hit = SpatialMath.uprightPoint(Vec3(0.0, 2.5, 0.0), z, camera, Vec3(0.0, 2.5, 2.4) - camera)!!
        assertEquals(2.4, hit.z, 1e-9)
    }

    @Test fun upright_refusesImpossibleAims() {
        val camera = Vec3(0.0, 1.5, 0.0)
        val base = Vec3(0.0, 0.0, -3.0)
        assertNull("standing on the base", SpatialMath.uprightPoint(Vec3(0.0, 0.0, -0.1), up, camera, Vec3(0.0, 0.0, -1.0)))
        assertNull("aiming backwards", SpatialMath.uprightPoint(base, up, camera, Vec3(0.0, 0.0, 1.0)))
        assertNull("almost straight up", SpatialMath.uprightPoint(base, up, camera, Vec3(0.0, 1.0, -0.05)))
        assertNull("no direction", SpatialMath.uprightPoint(base, up, camera, Vec3.ZERO))
    }

    @Test fun uprightAccuracy_growsWithDistance() {
        fun at(d: Double) = SpatialMath.uprightAccuracy(pt(0.0, 0.0, -d), Vec3(0.0, 2.5, -d), up, Vec3(0.0, 1.5, 0.0))
        assertTrue(at(6.0) > at(2.0))
        assertTrue("a wall 3 m away is good to a few cm", at(3.0) in 0.005..0.05)
    }

    @Test fun heightSession_takesTwoPoints() {
        val one = session(MeasureMode.HEIGHT, pt(0.0, 0.0, 0.0))
        assertNotNull(one.heightBase)
        assertNull(one.reading())
        val two = one.add(pt(0.0, 2.04, 0.0))
        assertNull(two.heightBase)
        assertEquals(2.04, two.reading()!!.lengthM!!, 1e-9)
        assertEquals(false, two.canAddPoint)
    }

    // ---------- Readings ----------

    @Test fun line_readingIsTheLastFinishedOne() {
        val s = session(MeasureMode.SINGLE_LINE, pt(0.0, 0.0, 0.0))
        assertNull(s.reading())
        val done = s.add(pt(1.0, 0.0, 0.0))
        assertEquals(1.0, done.reading()!!.lengthM!!, 1e-9)
        val third = done.add(pt(5.0, 0.0, 0.0))
        assertEquals("a line in progress keeps the finished one", 1.0, third.reading()!!.lengthM!!, 1e-9)
        assertEquals(2.0, third.add(pt(7.0, 0.0, 0.0)).reading()!!.lengthM!!, 1e-9)
    }

    @Test fun path_addsUpAndFindsTheArea() {
        // An upright 2 x 1 m panel: the area must not depend on which way it faces.
        val s = session(MeasureMode.PATH, pt(0.0, 0.0, 0.0), pt(2.0, 0.0, 0.0), pt(2.0, 1.0, 0.0), pt(0.0, 1.0, 0.0))
        val r = s.reading()!!
        assertEquals(5.0, r.lengthM!!, 1e-9)
        assertEquals(2.0, r.areaSqM, 1e-9)
        assertEquals(3, s.segments(null, 0.0).size)
        assertEquals(4, s.segments(Vec3.ZERO, 0.0).size)
    }

    @Test fun angleAndRoom_readings() {
        val a = session(MeasureMode.ANGLE, pt(1.0, 0.0, 0.0), pt(0.0, 0.0, 0.0), pt(0.0, 0.0, 1.0)).reading()!!
        assertEquals("90.0°", a.primary(UnitSystem.METRIC, FractionPrecision.SIXTEENTH))
        assertNull(session(MeasureMode.ROOM_CHAIN, pt(0.0, 0.0, 0.0), pt(1.0, 0.0, 0.0), pt(1.0, 0.0, 1.0)).reading())
    }

    @Test fun summary_showsBothUnitSystems() {
        val r = ArReading(MeasureMode.SINGLE_LINE, lengthM = 2.42)
        assertEquals("2.42\u00A0m (7'\u00A011 1/4\")", r.summary(UnitSystem.METRIC, FractionPrecision.SIXTEENTH))
        assertEquals("7'\u00A011 1/4\" (2.42\u00A0m)", r.summary(UnitSystem.IMPERIAL, FractionPrecision.SIXTEENTH))
    }

    // ---------- Calibration ----------

    @Test fun calibration_correctsBothEngines() {
        // The tape said 0.95 m for a real metre.
        assertEquals(1.0526, TapeCalibration.arScale(1.0, 0.95, 1.0)!!, 1e-4)
        assertEquals("on top of an earlier correction", 1.05 * 1.0 / 0.98, TapeCalibration.arScale(1.05, 0.98, 1.0)!!, 1e-9)
        assertEquals(1.65, TapeCalibration.cameraHeight(1.5, 1.0, 1.1)!!, 1e-9)
    }

    @Test fun calibration_refusesNonsense() {
        assertNull("typed the wrong length", TapeCalibration.arScale(1.0, 1.0, 2.0))
        assertNull("too short", TapeCalibration.arScale(1.0, 0.05, 0.05))
        assertNull("phone 3 m up", TapeCalibration.cameraHeight(1.5, 1.0, 2.0))
        assertNull(TapeCalibration.arScale(1.0, 0.0, 1.0))
    }

    @Test fun calibration_ofTheCameraHeightReallyFixesFloorDistances() {
        // Phone truly at 1.65 m but set to 1.50 m: every floor distance reads 1.50/1.65 of the truth.
        val measured = 2.0 * 1.50 / 1.65
        assertEquals(1.65, TapeCalibration.cameraHeight(1.50, measured, 2.0)!!, 1e-9)
    }

    // ---------- Hit ranking ----------

    @Test fun hits_planeWinsOnTheSameSurfaceOnly() {
        assertEquals(1, HitRanking.best(listOf(HitSource.DEPTH to 2.00, HitSource.PLANE to 2.02)))
        // A chair stands in front of the wall plane: measure the chair.
        assertEquals(0, HitRanking.best(listOf(HitSource.DEPTH to 1.20, HitSource.PLANE to 2.50)))
        assertEquals(1, HitRanking.best(listOf(HitSource.FEATURE to 1.0, HitSource.PLANE to 3.0)))
        assertEquals("nearest plane first", 1, HitRanking.best(listOf(HitSource.PLANE to 4.0, HitSource.PLANE to 2.0)))
        assertNull(HitRanking.best(emptyList()))
    }
}
