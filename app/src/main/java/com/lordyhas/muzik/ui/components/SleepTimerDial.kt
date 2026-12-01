package com.lordyhas.muzik.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Moon
import com.lordyhas.muzik.ui.theme.AccentFill
import com.lordyhas.muzik.ui.theme.AccentPrimary
import com.lordyhas.muzik.ui.theme.AccentSecondary
import com.lordyhas.muzik.ui.theme.OnAccentFill
import com.lordyhas.muzik.ui.theme.TextMuted
import com.lordyhas.muzik.ui.theme.TextPrimary
import com.lordyhas.muzik.ui.theme.TextSecondary
import com.lordyhas.muzik.ui.theme.TrackBackground
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Round dial for the sleep timer: drag the moon handle round, one turn per hour, up to
 * [SleepDialMath.MAX_MINUTES]. Hours already wound up stay as a faint full ring under the arc.
 */
@Composable
fun SleepTimerDial(
    minutes: Int,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 244.dp
) {
    val haptics = LocalHapticFeedback.current
    val currentOnChange by rememberUpdatedState(onMinutesChange)
    // Fractional while dragging, so slow moves still add up
    var total by remember { mutableFloatStateOf(minutes.toFloat()) }
    LaunchedEffect(minutes) {
        if (total.roundToInt() != minutes) total = minutes.toFloat()
    }

    val handleSize = 40.dp
    val ringWidth = 12.dp
    val density = LocalDensity.current
    val ringRadiusPx = with(density) { ((diameter - handleSize) / 2).toPx() }
    val lap = SleepDialMath.lapFraction(minutes)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(diameter)
            .semantics {
                contentDescription = "Sleep timer length"
                stateDescription = formatSleepMinutes(minutes)
                progressBarRangeInfo = ProgressBarRangeInfo(
                    minutes.toFloat(),
                    SleepDialMath.MIN_MINUTES.toFloat()..SleepDialMath.MAX_MINUTES.toFloat()
                )
                setProgress { value ->
                    currentOnChange(value.roundToInt().coerceIn(SleepDialMath.MIN_MINUTES, SleepDialMath.MAX_MINUTES))
                    true
                }
            }
            .pointerInput(Unit) {
                val center = Offset(size.width / 2f, size.height / 2f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // Touches near the middle have no clear angle: ignore them
                    if (hypot(down.position.x - center.x, down.position.y - center.y) < size.width * 0.22f) {
                        return@awaitEachGesture
                    }
                    var last = SleepDialMath.minuteAt(down.position.x - center.x, down.position.y - center.y)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val now = SleepDialMath.minuteAt(change.position.x - center.x, change.position.y - center.y)
                        val before = total.roundToInt()
                        total = SleepDialMath.drag(total, last, now)
                        last = now
                        val after = total.roundToInt()
                        if (after != before) {
                            if (after / 5 != before / 5) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnChange(after)
                        }
                        change.consume()
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = ringWidth.toPx()
            val topLeft = Offset(center.x - ringRadiusPx, center.y - ringRadiusPx)
            val arcSize = Size(ringRadiusPx * 2, ringRadiusPx * 2)

            drawCircle(TrackBackground, radius = ringRadiusPx, style = Stroke(stroke))

            // A dot every five minutes, larger on the quarters
            val dotRadius = ringRadiusPx - stroke - 8.dp.toPx()
            for (i in 0 until 12) {
                val angle = Math.toRadians(i * 30.0 - 90.0)
                drawCircle(
                    color = if (i % 3 == 0) TextSecondary else TextMuted.copy(alpha = 0.6f),
                    radius = if (i % 3 == 0) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    center = Offset(
                        center.x + dotRadius * cos(angle).toFloat(),
                        center.y + dotRadius * sin(angle).toFloat()
                    )
                )
            }

            if (minutes >= 60 && lap < 1f) {
                drawCircle(AccentPrimary.copy(alpha = 0.28f), radius = ringRadiusPx, style = Stroke(stroke))
            }
            rotate(-90f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(AccentSecondary, AccentPrimary, AccentSecondary)),
                    startAngle = 0f,
                    sweepAngle = 360f * lap,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dialValue(minutes),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                color = TextPrimary
            )
            Text(
                text = when {
                    minutes == 1 -> "minute"
                    minutes < 60 -> "minutes"
                    else -> "hours"
                },
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
        }

        // The handle rides the ring at the current minute of the hour
        val angle = Math.toRadians(lap * 360.0 - 90.0)
        val handleOffset = IntOffset(
            (ringRadiusPx * cos(angle)).roundToInt(),
            (ringRadiusPx * sin(angle)).roundToInt()
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { handleOffset }
                .size(handleSize)
                .background(AccentFill, CircleShape)
        ) {
            Icon(Lucide.Moon, contentDescription = null, tint = OnAccentFill, modifier = Modifier.size(18.dp))
        }
    }
}

/** "45" under 1 hour, "1:25" from 1 hour on. */
private fun dialValue(minutes: Int): String =
    if (minutes < 60) "$minutes" else "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}"
