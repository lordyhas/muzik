package com.lordyhas.muzik

import com.lordyhas.muzik.ui.components.SleepDialMath
import com.lordyhas.muzik.ui.components.formatSleepMinutes
import org.junit.Assert.assertEquals
import org.junit.Test

class SleepDialMathTest {

    @Test
    fun minuteAt_readsTheDialClockwiseFromTheTop() {
        assertEquals(0f, SleepDialMath.minuteAt(0f, -100f), 0.01f)
        assertEquals(15f, SleepDialMath.minuteAt(100f, 0f), 0.01f)
        assertEquals(30f, SleepDialMath.minuteAt(0f, 100f), 0.01f)
        assertEquals(45f, SleepDialMath.minuteAt(-100f, 0f), 0.01f)
    }

    @Test
    fun drag_movesByTheAngleTurned() {
        assertEquals(40f, SleepDialMath.drag(30f, 10f, 20f), 0.01f)
        assertEquals(20f, SleepDialMath.drag(30f, 20f, 10f), 0.01f)
    }

    @Test
    fun drag_acrossTheTopGoesIntoTheNextOrPreviousHour() {
        assertEquals(62f, SleepDialMath.drag(58f, 58f, 2f), 0.01f)
        assertEquals(58f, SleepDialMath.drag(62f, 2f, 58f), 0.01f)
    }

    @Test
    fun drag_staysBetweenOneMinuteAndEightHours() {
        assertEquals(1f, SleepDialMath.drag(3f, 10f, 0f), 0.01f)
        assertEquals(480f, SleepDialMath.drag(478f, 10f, 25f), 0.01f)
    }

    @Test
    fun lapFraction_fillsTheRingOnWholeHours() {
        assertEquals(0.25f, SleepDialMath.lapFraction(15), 0.001f)
        assertEquals(0.5f, SleepDialMath.lapFraction(90), 0.001f)
        assertEquals(1f, SleepDialMath.lapFraction(120), 0.001f)
    }

    @Test
    fun formatSleepMinutes_readsNaturally() {
        assertEquals("45 min", formatSleepMinutes(45))
        assertEquals("2 h", formatSleepMinutes(120))
        assertEquals("1 h 25 min", formatSleepMinutes(85))
    }
}
