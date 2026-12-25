package com.lordyhas.muzik

import com.lordyhas.muzik.ui.components.TrailingTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TrailingTimeTest {

    @Test
    fun timeLeftCountsDownAndNeverGoesNegative() {
        assertEquals(135_000L, TrailingTime.REMAINING.millis(position = 102_000, duration = 237_000))
        assertEquals(0L, TrailingTime.REMAINING.millis(position = 240_000, duration = 237_000))
        assertEquals("-", TrailingTime.REMAINING.prefix)
    }

    @Test
    fun songLengthStaysFixed() {
        assertEquals(237_000L, TrailingTime.DURATION.millis(position = 0, duration = 237_000))
        assertEquals(237_000L, TrailingTime.DURATION.millis(position = 102_000, duration = 237_000))
        assertEquals("", TrailingTime.DURATION.prefix)
    }

    @Test
    fun anUnknownLengthShowsZero() {
        // ExoPlayer reports C.TIME_UNSET (a large negative) before the length is known.
        assertEquals(0L, TrailingTime.DURATION.millis(position = 0, duration = Long.MIN_VALUE + 1))
    }

    @Test
    fun tappingSwitchesBetweenTheTwoChoices() {
        assertEquals(TrailingTime.DURATION, TrailingTime.REMAINING.next())
        assertEquals(TrailingTime.REMAINING, TrailingTime.DURATION.next())
        assertEquals(TrailingTime.REMAINING, TrailingTime.DEFAULT)
    }
}
