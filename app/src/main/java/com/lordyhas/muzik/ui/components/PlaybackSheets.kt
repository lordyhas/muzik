package com.lordyhas.muzik.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.TimerOff
import com.lordyhas.muzik.service.EqualizerInfo
import com.lordyhas.muzik.service.EqualizerSettings
import com.lordyhas.muzik.service.SleepTimer
import com.lordyhas.muzik.ui.theme.AccentFill
import com.lordyhas.muzik.ui.theme.AccentPrimary
import com.lordyhas.muzik.ui.theme.OnAccentFill
import com.lordyhas.muzik.ui.theme.StrokeSubtle
import com.lordyhas.muzik.ui.theme.SurfaceCard
import com.lordyhas.muzik.ui.theme.SurfaceDark
import com.lordyhas.muzik.ui.theme.SurfaceElevated
import com.lordyhas.muzik.ui.theme.TextMuted
import com.lordyhas.muzik.ui.theme.TextPrimary
import com.lordyhas.muzik.ui.theme.TextSecondary
import java.util.Locale
import kotlinx.coroutines.delay
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.ListEnd
import java.util.Date

/** Milliseconds left on a running timer, ticking every second; null when no timed sleep is set. */
@Composable
fun rememberSleepRemaining(timer: SleepTimer): Long? {
    if (timer !is SleepTimer.At) return null
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    return (timer.endsAtMillis - now).coerceAtLeast(0L)
}

fun formatCountdown(ms: Long): String {
    val totalSeconds = ms / 1000
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

@Composable
internal fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .padding(vertical = 12.dp)
            .size(width = 40.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(TextSecondary.copy(alpha = 0.4f))
    )
}

// ─── Sleep timer ────────────────────────────────────────────────────────────

private val SLEEP_SHORTCUTS = listOf(15, 30, 45, 60, 90, 120)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    timer: SleepTimer,
    finishSong: Boolean,
    onFinishSongChange: (Boolean) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val remaining = rememberSleepRemaining(timer)
    // A running timer opens on what's left of it, rounded up to the minute
    var minutes by remember {
        mutableIntStateOf(
            if (timer is SleepTimer.At) ((timer.endsAtMillis - System.currentTimeMillis() + 59_999L) / 60_000L)
                .toInt().coerceIn(SleepDialMath.MIN_MINUTES, SleepDialMath.MAX_MINUTES)
            else 30
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Text("Sleep timer", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            Text(
                text = when (timer) {
                    is SleepTimer.At -> "Music stops in ${formatCountdown(remaining ?: 0)}"
                    SleepTimer.EndOfTrack -> "Music stops when this song ends"
                    SleepTimer.Off -> "Turn the moon to choose when the music stops"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (timer == SleepTimer.Off) TextSecondary else AccentPrimary
            )

            Spacer(modifier = Modifier.height(20.dp))

            SleepTimerDial(
                minutes = minutes,
                onMinutesChange = { minutes = it },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(12.dp))
            StopsAtLabel(minutes = minutes, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SLEEP_SHORTCUTS.forEach { option ->
                    FilterChip(
                        selected = minutes == option,
                        onClick = { minutes = option },
                        label = { Text(formatSleepMinutes(option)) },
                        shape = CircleShape,
                        colors = chipColors(),
                        border = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onFinishSongChange(!finishSong) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Lucide.Music, contentDescription = null, tint = AccentPrimary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Let the song finish", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text(
                            text = if (finishSong) "Stops once the song ends" else "Fades out when the time is up",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = finishSong,
                        onCheckedChange = onFinishSongChange,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = AccentPrimary,
                            checkedThumbColor = Color.White,
                            uncheckedTrackColor = SurfaceElevated,
                            uncheckedBorderColor = StrokeSubtle
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(StrokeSubtle)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onEndOfTrack()
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Lucide.ListEnd, contentDescription = null, tint = AccentPrimary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        "Stop after this song",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (timer == SleepTimer.EndOfTrack) {
                        Icon(Lucide.Check, contentDescription = "Selected", tint = AccentPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (timer != SleepTimer.Off) {
                    OutlinedButton(
                        onClick = {
                            onCancel()
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, StrokeSubtle),
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Icon(Lucide.TimerOff, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Turn off", color = TextPrimary)
                    }
                }
                Button(
                    onClick = {
                        onSetMinutes(minutes)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentFill, contentColor = OnAccentFill),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text(if (timer is SleepTimer.At) "Update" else "Start", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** "Stops at 01:14", in the phone's own 12/24-hour format, kept current while the sheet is open. */
@Composable
private fun StopsAtLabel(minutes: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            now = System.currentTimeMillis()
        }
    }
    val stopsAt = remember(minutes, now) {
        DateFormat.getTimeFormat(context).format(Date(now + minutes * 60_000L))
    }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Lucide.Clock, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Stops at ", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(stopsAt, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
    }
}

/** "45 min", "1 h", "2 h 15 min". */
fun formatSleepMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m min"
        m == 0 -> "$h h"
        else -> "$h h $m min"
    }
}

// ─── Audio effects: speed + equalizer ───────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEffectsSheet(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    equalizer: EqualizerSettings,
    equalizerInfo: EqualizerInfo?,
    onEqualizerEnabled: (Boolean) -> Unit,
    onPresetSelected: (Int) -> Unit,
    onBandLevelChange: (band: Int, level: Int) -> Unit,
    onResetEqualizer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            // ── Speed ────────────────────────────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Playback speed",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatSpeed(speed),
                    style = MaterialTheme.typography.titleMedium,
                    color = AccentPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { option ->
                    FilterChip(
                        selected = speed == option,
                        onClick = { onSpeedChange(option) },
                        label = { Text(formatSpeed(option)) },
                        shape = CircleShape,
                        colors = chipColors(),
                        border = null
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ── Equalizer ────────────────────────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Equalizer", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = if (equalizerInfo == null) "Not available on this device" else "Shape the sound to your taste",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = equalizer.enabled && equalizerInfo != null,
                    onCheckedChange = onEqualizerEnabled,
                    enabled = equalizerInfo != null,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = AccentPrimary,
                        checkedThumbColor = Color.White,
                        uncheckedTrackColor = SurfaceElevated,
                        uncheckedBorderColor = StrokeSubtle
                    )
                )
            }

            if (equalizerInfo != null) {
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = equalizer.preset == -1,
                        onClick = onResetEqualizer,
                        label = { Text("Custom") },
                        shape = CircleShape,
                        colors = chipColors(),
                        border = null
                    )
                    equalizerInfo.presets.forEachIndexed { index, name ->
                        FilterChip(
                            selected = equalizer.preset == index,
                            onClick = { onPresetSelected(index) },
                            label = { Text(name) },
                            shape = CircleShape,
                            colors = chipColors(),
                            border = null
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val levels = equalizer.bandLevels
                    .takeIf { it.size == equalizerInfo.bandFrequenciesHz.size }
                    ?: List(equalizerInfo.bandFrequenciesHz.size) { 0 }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceCard)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    equalizerInfo.bandFrequenciesHz.forEachIndexed { band, freq ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = formatFrequency(freq),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                modifier = Modifier.width(64.dp)
                            )
                            ThinSlider(
                                value = levels[band].toFloat(),
                                onValueChange = { onBandLevelChange(band, it.toInt()) },
                                onValueChangeFinished = {},
                                valueRange = equalizerInfo.minLevel.toFloat()..equalizerInfo.maxLevel.toFloat(),
                                thumbColor = if (equalizer.enabled) AccentPrimary else TextMuted,
                                activeTrackColor = if (equalizer.enabled) AccentPrimary else TextMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatDb(levels[band]),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = TextMuted,
                                modifier = Modifier.width(52.dp).padding(start = 8.dp)
                            )
                        }
                    }
                }

                TextButton(onClick = onResetEqualizer, modifier = Modifier.align(Alignment.End)) {
                    Text("Reset to flat", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
internal fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = SurfaceCard,
    labelColor = TextPrimary,
    selectedContainerColor = AccentFill,
    selectedLabelColor = OnAccentFill
)

fun formatSpeed(speed: Float): String =
    if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed}x".replace(".0x", "x")

private fun formatFrequency(hz: Int): String =
    if (hz >= 1000) "${hz / 1000}${if (hz % 1000 >= 100) "." + (hz % 1000) / 100 else ""} kHz" else "$hz Hz"

/** Equalizer levels are in millibels. */
private fun formatDb(millibels: Int): String {
    val db = millibels / 100f
    return (if (db > 0) "+" else "") + String.format(Locale.US, "%.0f dB", db)
}
