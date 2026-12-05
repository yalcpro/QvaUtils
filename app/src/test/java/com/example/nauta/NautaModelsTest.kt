package com.example.nauta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NautaModelsTest {
    private fun session(rem: Long, at: Long) = Session("a", "u@nauta.com.cu", "c", "ip", "id", 0L, rem, at)

    @Test fun formatsSeconds() {
        assertEquals("01:02:03", formatSeconds(3723))
        assertEquals("00:00:00", formatSeconds(-5))
    }

    @Test fun remainingCountsDown() {
        assertEquals(90L, session(100, 1_000).remainingNow(11_000))
        assertEquals(0L, session(5, 0).remainingNow(60_000))
    }

    @Test fun unknownRemainingIsNull() {
        assertNull(session(-1, 0).remainingNow(1_000))
    }

    @Test fun formatsSpeed() {
        assertEquals("512 KB/s", formatSpeed(512.0 * 1024))
        assertEquals("1.5 MB/s", formatSpeed(1.5 * 1024 * 1024))
    }
}
