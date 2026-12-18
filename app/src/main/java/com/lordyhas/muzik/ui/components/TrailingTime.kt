package com.lordyhas.muzik.ui.components

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/**
 * What the time on the right of the Now Playing seek bar shows. The left one is always the
 * time heard so far. The first entry is the default.
 */
enum class TrailingTime(val label: String, val description: String) {
    REMAINING(label = "Time left", description = "Time left, counting down (-2:15)"),
    DURATION(label = "Song length", description = "Song length, fixed (3:57)");

    /** The time to show, in milliseconds, at [position] in a song that lasts [duration]. */
    fun millis(position: Long, duration: Long): Long = when (this) {
        REMAINING -> (duration - position).coerceAtLeast(0)
        DURATION -> duration.coerceAtLeast(0)
    }

    /** The time left is shown with a minus sign, the song length without. */
    val prefix: String get() = if (this == REMAINING) "-" else ""

    fun next(): TrailingTime = entries[(ordinal + 1) % entries.size]

    companion object {
        val DEFAULT = REMAINING
    }
}

/**
 * The listener's [TrailingTime] choice, set in Settings or by tapping the time on Now
 * Playing. It is Compose state, kept in `muzik_prefs`. `MainActivity` calls [init] before
 * `setContent`.
 */
object TrailingTimeStore {
    private const val PREFS = "muzik_prefs"
    private const val KEY = "trailing_time"

    private var prefs: SharedPreferences? = null

    var current: TrailingTime by mutableStateOf(TrailingTime.DEFAULT)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        current = TrailingTime.entries.firstOrNull { it.name == p.getString(KEY, null) }
            ?: TrailingTime.DEFAULT
    }

    fun select(choice: TrailingTime) {
        current = choice
        prefs?.edit { putString(KEY, choice.name) }
    }

    fun toggle() = select(current.next())
}
