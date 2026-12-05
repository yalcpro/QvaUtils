package com.example.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedMathTest {
    @Test fun formatsUnits() {
        assertEquals("500 B/s", SpeedMath.format(500))
        assertEquals("1.0 KB/s", SpeedMath.format(1024))
        assertEquals("2.00 MB/s", SpeedMath.format(2L * 1024 * 1024))
    }

    @Test fun averageOfEmptyIsZero() {
        assertEquals(0L, SpeedMath.average(emptyList()))
        assertEquals(200L, SpeedMath.average(listOf(100L, 300L)))
    }

    @Test fun hidesBelowThreshold() {
        assertFalse(SpeedMath.nextVisible(true, 599, 10))
        assertFalse(SpeedMath.nextVisible(false, 0, 0))
    }

    @Test fun reappearsOnlyAfterStabilizing() {
        assertFalse(SpeedMath.nextVisible(false, 5000, SpeedMath.STABLE_SECONDS - 1))
        assertTrue(SpeedMath.nextVisible(false, 5000, SpeedMath.STABLE_SECONDS))
        assertTrue(SpeedMath.nextVisible(true, 700, 0))
    }
}
