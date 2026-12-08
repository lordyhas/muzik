package com.lordyhas.muzik.data.model

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * A song as the taste rules see it. Small on purpose: the playback service builds these from
 * queue items too, where only the id and the artist are known.
 */
data class TasteItem(
    val songId: Long,
    val artist: String,
    /** Seconds since epoch (MediaStore DATE_ADDED), 0 when unknown. */
    val dateAdded: Long = 0L
)

fun Song.tasteItem(): TasteItem = TasteItem(id, artist, dateAdded)

/**
 * What the listener likes, built from their own listening only (likes, plays, skips, full
 * plays, playlists). Nothing leaves the device and nothing is trained: every rule is a plain
 * formula, so the same history always gives the same scores.
 *
 * [library] is used to know which songs belong to which artist, so that an artist the listener
 * loves lifts their songs that were never played yet.
 */
class TasteProfile(
    private val signals: Map<Long, SongSignals>,
    library: List<TasteItem>
) {
    private val artistAffinity: Map<String, Double> = buildMap {
        val totals = HashMap<String, Double>()
        for (item in library) {
            val key = artistKey(item.artist) ?: continue
            val s = signals[item.songId] ?: continue
            val love = s.playCount - 1.5 * s.skipCount + (if (s.liked) 3.0 else 0.0) + 0.5 * min(s.playlistCount, 4)
            totals[key] = (totals[key] ?: 0.0) + max(love, 0.0)
        }
        totals.forEach { (artist, total) -> put(artist, ln(1.0 + total)) }
    }

    /** True once there is anything to go on: a play, a like or a playlist. */
    val hasHistory: Boolean = signals.values.any { it.playCount > 0 || it.liked || it.playlistCount > 0 }

    fun signalsOf(songId: Long): SongSignals = signals[songId] ?: NONE

    /** How much the listener likes the artist, 0 for unknown ones (roughly 0..4). */
    fun artistAffinity(artist: String): Double = artistKey(artist)?.let { artistAffinity[it] } ?: 0.0

    /**
     * How much the listener seems to like this song, around 0 for a song nothing is known about,
     * up to about 6 for a liked, often played and always finished one, negative for one that
     * is usually skipped.
     */
    fun score(item: TasteItem, nowMillis: Long): Double {
        val s = signalsOf(item.songId)
        var score = 0.0
        if (s.liked) score += 2.5
        // A skipped play is still counted as a play: only the others say "I wanted this"
        score += 0.6 * ln(1.0 + max(s.playCount - s.skipCount, 0))
        score += 0.5 * min(s.playlistCount, 3)
        val ended = s.completeCount + s.skipCount
        if (ended > 0) {
            // Smoothed share of full plays: one skip on a new song barely counts, ten do
            val completion = (s.completeCount + 1.0) / (ended + 2.0)
            score += 3.0 * (completion - 0.5)
        }
        score += 0.4 * artistAffinity(item.artist)
        if (s.playCount == 0 && item.dateAdded > 0 && nowMillis - item.dateAdded * 1000 < NEW_FOR_MS) score += 0.75
        return score
    }

    /** Lowers songs heard very recently, so the same favorites don't come back every time. */
    fun freshness(songId: Long, nowMillis: Long): Double {
        val last = signalsOf(songId).lastPlayedAt
        if (last <= 0) return 1.0
        val ago = nowMillis - last
        return when {
            ago < HOUR -> 0.1
            ago < 6 * HOUR -> 0.3
            ago < 24 * HOUR -> 0.5
            ago < 72 * HOUR -> 0.8
            else -> 1.0
        }
    }

    /**
     * A positive weight for random picks: liked songs come up 3 to 4 times as often as
     * unknown ones and often skipped ones about half as often, never 0, so every song can
     * still come up.
     */
    fun weight(item: TasteItem, nowMillis: Long): Double =
        2.0.pow(score(item, nowMillis).coerceIn(-2.0, 4.5) / 1.5) * freshness(item.songId, nowMillis)

    companion object {
        private val NONE = SongSignals()
        private const val HOUR = 60L * 60 * 1000
        private const val NEW_FOR_MS = 30L * 24 * HOUR

        /** A profile that knows nothing: every weight is the same. */
        val EMPTY = TasteProfile(emptyMap(), emptyList())

        /** Artists compared case-insensitively; unknown artists never count as the same one. */
        fun artistKey(artist: String): String? {
            val key = artist.trim().lowercase()
            return key.takeUnless { it.isEmpty() || it == "<unknown>" || it == "unknown artist" }
        }
    }
}

/** Ordering helpers shared by the smart shuffle, the mix and the radio. Pure, unit-tested. */
object TasteOrder {

    /**
     * A random order where heavier items tend to come first (Efraimidis-Spirakis): every item
     * stays in the list, only the order is weighted.
     */
    fun <T> weightedShuffle(items: List<T>, random: Random, weight: (T) -> Double): List<T> =
        items.map { item ->
            val u = random.nextDouble().coerceAtLeast(1e-12)
            item to ln(u) / weight(item).coerceAtLeast(1e-6)
        }.sortedByDescending { it.second }.map { it.first }

    /**
     * [count] items picked at random without repeats, heavier ones more likely: the first
     * [count] of [weightedShuffle].
     */
    fun <T> weightedPick(items: List<T>, count: Int, random: Random, weight: (T) -> Double): List<T> =
        weightedShuffle(items, random, weight).take(count)

    /**
     * Keeps the order but avoids the same artist twice in a row: when the next item's artist
     * just played, the first item within [lookahead] that doesn't repeat takes its place. An
     * album by one artist stays as it is, since nothing else can come in between.
     */
    fun <T> spreadArtists(items: List<T>, lookahead: Int = 12, artistOf: (T) -> String): List<T> {
        if (items.size < 3) return items
        val remaining = items.toMutableList()
        val result = ArrayList<T>(items.size)
        var lastArtist: String? = null
        while (remaining.isNotEmpty()) {
            val window = min(lookahead, remaining.size)
            val index = (0 until window).firstOrNull { i ->
                val key = TasteProfile.artistKey(artistOf(remaining[i]))
                key == null || key != lastArtist
            } ?: 0
            val next = remaining.removeAt(index)
            result.add(next)
            lastArtist = TasteProfile.artistKey(artistOf(next))
        }
        return result
    }

    /** At most [max] items per artist, in order (unknown artists are not limited). */
    fun <T> capPerArtist(items: List<T>, max: Int, artistOf: (T) -> String): List<T> {
        val counts = HashMap<String, Int>()
        return items.filter { item ->
            val key = TasteProfile.artistKey(artistOf(item)) ?: return@filter true
            val n = counts[key] ?: 0
            if (n >= max) false else {
                counts[key] = n + 1
                true
            }
        }
    }
}
