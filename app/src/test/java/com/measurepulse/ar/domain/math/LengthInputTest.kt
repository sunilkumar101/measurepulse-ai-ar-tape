package com.measurepulse.ar.domain.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LengthInputTest {
    private fun metric(s: String) = LengthInput.parse(s, UnitSystem.METRIC)
    private fun imperial(s: String) = LengthInput.parse(s, UnitSystem.IMPERIAL)

    @Test fun metricForms() {
        assertEquals(5.4, metric("5.4")!!, 1e-9)
        assertEquals(5.4, metric("5,4")!!, 1e-9)
        assertEquals(5.4, metric("540 cm")!!, 1e-9)
        assertEquals(5.4, metric("5400mm")!!, 1e-9)
        assertEquals(5.4, metric("5,4 m")!!, 1e-9)
    }

    @Test fun imperialForms() {
        assertEquals(2.4384, imperial("8")!!, 1e-9)
        assertEquals(2.4384, imperial("8 ft")!!, 1e-9)
        assertEquals(0.762, imperial("30 in")!!, 1e-9)
        assertEquals(5.400675, imperial("17' 8 5/8\"")!!, 1e-6)
        assertEquals("metric still works", 2.5, imperial("2.5 m")!!, 1e-9)
    }

    @Test fun rejectsNonsenseAndOutOfRange() {
        for (s in listOf("", "abc", "m", "0", "-2", "900", "NaN", "Infinity")) assertNull(s, metric(s))
        assertNull(LengthInput.parse("12", UnitSystem.METRIC, 1.5..10.0))
    }

    @Test fun formatRoundTrips() {
        for (m in listOf(0.5, 2.44, 3.05, 12.34)) {
            assertEquals(m, metric(LengthInput.format(m, UnitSystem.METRIC))!!, 0.005)
            assertEquals(m, imperial(LengthInput.format(m, UnitSystem.IMPERIAL))!!, 0.002)
        }
    }
}
