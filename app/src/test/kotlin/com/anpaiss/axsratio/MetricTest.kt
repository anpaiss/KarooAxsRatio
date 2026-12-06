package com.anpaiss.axsratio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MetricTest {
    private val imperial = Units(imperialDistance = true, imperialTemperature = true)

    @Test fun `gear shows one digit, 10 to 13 as 0 to 3`() {
        assertEquals("-", Metric.GEAR.format(null))
        assertEquals("-", Metric.GEAR.format(0.0))
        assertEquals("9", Metric.GEAR.format(9.0))
        assertEquals("0", Metric.GEAR.format(10.0))
        assertEquals("3", Metric.GEAR.format(13.0))
        assertEquals("0", Metric.GEAR.format(9.99))   // rounded, not cut to 9
    }

    @Test fun `grade has a sign, no -0 and a dot whatever the locale`() {
        assertEquals("+0%", Metric.GRADE.format(-0.2))
        assertEquals("-5%", Metric.GRADE.format(-4.6))
        assertEquals("+12%", Metric.GRADE.format(12.0))
    }

    @Test fun `speed, temperature and distance in the rider's units`() {
        assertEquals("36", Metric.SPEED.format(10.0))
        assertEquals("22", Metric.SPEED.format(10.0, imperial))
        assertEquals("20°", Metric.TEMP.format(20.0))
        assertEquals("68°", Metric.TEMP.format(20.0, imperial))
        assertEquals("250m", Metric.DIST_TURN.format(250.0))
        assertEquals("1.5k", Metric.DIST_TURN.format(1500.0))
        assertEquals("820ft", Metric.DIST_TURN.format(250.0, imperial))
        assertEquals("1.2mi", Metric.DIST_TURN.format(2000.0, imperial))
    }

    @Test fun `a negative distance is no distance`() {
        assertEquals("-", Metric.DIST_TURN.format(-1.0))
        assertEquals("-", Metric.DIST_TURN.format(null))
    }

    @Test fun `gears 10 to 13 get their own tile colours`() {
        for (s in TileStyle.values()) assertNotEquals(s.name, s.colorsFor(Metric.GEAR, 9.0, null), s.colorsFor(Metric.GEAR, 10.0, null))
    }
}
