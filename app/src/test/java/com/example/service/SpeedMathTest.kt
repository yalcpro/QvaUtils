package com.example.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertEquals as eq
import org.junit.Test

class SpeedMathTest {
    @Test fun formatsUnits() {
        assertEquals("500 B/s", SpeedMath.format(500))
        assertEquals("1.0 KB/s", SpeedMath.format(1024))
        assertEquals("2.00 MB/s", SpeedMath.format(2L * 1024 * 1024))
    }

    @Test fun negativeBecomesZero() {
        eq("0 B/s", SpeedMath.format(-10))
    }
}
