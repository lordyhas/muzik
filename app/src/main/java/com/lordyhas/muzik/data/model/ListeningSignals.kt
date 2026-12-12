package com.lordyhas.muzik.data.model

import kotlin.math.min

/** How one play of a song ended, as recorded by the playback service. */
enum class PlayOutcome(val code: Int) {
    /** Played to the end, or nearly. */
    COMPLETED(0),

    /** Left early for another song: the listener didn't want it right then. */
    SKIPPED(1),

    /** Somewhere in between, or stopped without moving on to another song. */
    PARTIAL(2);

    companion object {
        fun of(code: Int): PlayOutcome = entries.firstOrNull { it.code == code } ?: PARTIAL
    }
}

/** The rules that turn "how long was it heard, and how did it end" into a [PlayOutcome]. */
object PlayOutcomes {

    /** Leaving a song before this (or before half of a short song) counts as a skip. */
    const val SKIP_WITHIN_MS = 30_000L

    /** Hearing this share of a song counts as a full play, even without reaching the end. */
    const val COMPLETE_FRACTION = 0.8

    /**
     * [endedNaturally]: the player reached the end of the song (or repeated it). [movedOn]: the
     * listener went to another song of the queue (Next, Previous, a tap in the queue). Replacing
     * the whole queue or stopping playback is not a skip: it says nothing about this song.
     */
    fun classify(listenedMs: Long, durationMs: Long, endedNaturally: Boolean, movedOn: Boolean): PlayOutcome = when {
        endedNaturally -> PlayOutcome.COMPLETED
        durationMs > 0 && listenedMs >= durationMs * COMPLETE_FRACTION -> PlayOutcome.COMPLETED
        movedOn && listenedMs < skipThreshold(durationMs) -> PlayOutcome.SKIPPED
        else -> PlayOutcome.PARTIAL
    }

    fun skipThreshold(durationMs: Long): Long =
        if (durationMs > 0) min(SKIP_WITHIN_MS, durationMs / 2) else SKIP_WITHIN_MS
}

/** Everything the app knows about how the listener feels about one song. */
data class SongSignals(
    val playCount: Int = 0,
    /** Millis since epoch, 0 when never played. */
    val lastPlayedAt: Long = 0L,
    val skipCount: Int = 0,
    val completeCount: Int = 0,
    val liked: Boolean = false,
    /** How many of the listener's own playlists contain it. */
    val playlistCount: Int = 0
)
