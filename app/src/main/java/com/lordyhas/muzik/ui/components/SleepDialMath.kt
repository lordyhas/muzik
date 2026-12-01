package com.lordyhas.muzik.ui.components

import kotlin.math.atan2

/**
 * The sleep timer dial: one turn is one hour, and turning past the top adds or removes an hour,
 * from [MIN_MINUTES] up to [MAX_MINUTES].
 */
object SleepDialMath {
    const val MIN_MINUTES = 1
    const val MAX_MINUTES = 8 * 60

    /** Where a touch at ([dx], [dy]) from the center sits on the dial, in minutes (0 at the top, clockwise). */
    fun minuteAt(dx: Float, dy: Float): Float {
        val degrees = Math.toDegrees(atan2(dx.toDouble(), -dy.toDouble())).toFloat()
        return ((degrees + 360f) % 360f) / 6f
    }

    /**
     * The new length after the finger moved from [fromMinute] to [toMinute] on the dial. A move
     * that crosses the top goes into the next or previous hour rather than jumping back 59 minutes.
     */
    fun drag(total: Float, fromMinute: Float, toMinute: Float): Float {
        var delta = toMinute - fromMinute
        if (delta > 30f) delta -= 60f
        if (delta < -30f) delta += 60f
        return (total + delta).coerceIn(MIN_MINUTES.toFloat(), MAX_MINUTES.toFloat())
    }

    /** How far round the current hour the arc goes, 0 to 1; a whole hour fills the ring. */
    fun lapFraction(minutes: Int): Float =
        if (minutes > 0 && minutes % 60 == 0) 1f else (minutes % 60) / 60f
}
