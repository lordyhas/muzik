package com.lordyhas.muzik.service

import com.lordyhas.muzik.data.model.PlayOutcome
import com.lordyhas.muzik.data.model.PlayOutcomes

/**
 * Follows the song playing to tell, once it changes, how long it was heard and how it ended
 * (full play, skip, or in between). Pure so it can be unit-tested: the playback service feeds
 * it the player's events and a monotonic clock ([clockMs], e.g. elapsedRealtime).
 */
class ListeningTracker {

    /** One play once it's over. [playedAt] is wall-clock millis of when it started. */
    data class FinishedPlay(val songId: Long, val playedAt: Long, val listenedMs: Long, val outcome: PlayOutcome)

    private var songId: Long? = null
    private var playedAt = 0L
    private var durationMs = 0L
    private var listenedMs = 0L
    private var playingSince: Long? = null
    private var heard = false

    /** A new song is current ([songId] null when the queue is empty). */
    fun start(songId: Long?, wallMs: Long, clockMs: Long, playing: Boolean) {
        this.songId = songId
        playedAt = wallMs
        durationMs = 0L
        listenedMs = 0L
        heard = playing
        playingSince = if (playing) clockMs else null
    }

    fun setPlaying(playing: Boolean, clockMs: Long) {
        val since = playingSince
        if (playing && since == null) {
            playingSince = clockMs
            heard = true
        } else if (!playing && since != null) {
            listenedMs += (clockMs - since).coerceAtLeast(0)
            playingSince = null
        }
    }

    /** The current song's length, once the player knows it. */
    fun setDuration(ms: Long) {
        if (ms > 0) durationMs = ms
    }

    /**
     * Ends the current play and returns it, or null when nothing was actually heard (a song
     * passed over while paused says nothing about it).
     */
    fun finish(clockMs: Long, endedNaturally: Boolean, movedOn: Boolean): FinishedPlay? {
        val id = songId ?: return null
        setPlaying(false, clockMs)
        songId = null
        if (!heard) return null
        val outcome = PlayOutcomes.classify(listenedMs, durationMs, endedNaturally, movedOn)
        return FinishedPlay(id, playedAt, listenedMs, outcome)
    }
}
