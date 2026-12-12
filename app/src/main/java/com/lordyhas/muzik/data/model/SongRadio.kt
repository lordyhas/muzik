package com.lordyhas.muzik.data.model

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/** One finished play of the listening history, oldest first (see the play_events table). */
data class HistoryPlay(val songId: Long, val playedAt: Long, val outcome: PlayOutcome)

/**
 * "Start radio" from a song: songs that go with it, from the listener's own library.
 *
 * How close two songs are comes first from how the listener uses them, which gets better
 * with every play:
 * - heard in the same listening session (plays less than [SESSION_GAP_MS] apart, skips left out),
 * - heard right after the seed song,
 * - kept together in the listener's playlists (big catch-all playlists count less).
 *
 * Then from the tags, which work from day one: same artist, same album, same folder, close
 * release years. The listener's taste breaks ties, and the radio still spreads artists.
 */
object SongRadio {

    const val SIZE = 50
    const val SESSION_GAP_MS = 30L * 60 * 1000

    /** The seed's artist can fill at most this share of the radio; any other artist [MAX_PER_ARTIST]. */
    const val SEED_ARTIST_SHARE = 0.3
    const val MAX_PER_ARTIST = 4

    /** What the history and the playlists say about songs and the seed. */
    class Together(
        /** Sessions where the song was heard along with the seed. */
        val sessions: Map<Long, Int>,
        /** Times the song was played right after (or just before) the seed. */
        val transitions: Map<Long, Double>,
        /** Playlists holding both, each counting less the bigger it is. */
        val playlists: Map<Long, Double>
    )

    fun together(seedId: Long, history: List<HistoryPlay>, playlists: Collection<List<Long>>): Together {
        val heard = history.filter { it.outcome != PlayOutcome.SKIPPED }

        val sessions = HashMap<Long, Int>()
        var session = ArrayList<Long>()
        fun closeSession() {
            if (seedId in session) session.toSet().forEach { if (it != seedId) sessions[it] = (sessions[it] ?: 0) + 1 }
            session = ArrayList()
        }
        var lastAt = Long.MIN_VALUE
        for (play in heard) {
            if (session.isNotEmpty() && play.playedAt - lastAt > SESSION_GAP_MS) closeSession()
            session.add(play.songId)
            lastAt = play.playedAt
        }
        closeSession()

        val transitions = HashMap<Long, Double>()
        heard.zipWithNext().forEach { (a, b) ->
            if (b.playedAt - a.playedAt > SESSION_GAP_MS || a.songId == b.songId) return@forEach
            if (a.songId == seedId) transitions[b.songId] = (transitions[b.songId] ?: 0.0) + 1.0
            if (b.songId == seedId) transitions[a.songId] = (transitions[a.songId] ?: 0.0) + 0.5
        }

        val inPlaylists = HashMap<Long, Double>()
        playlists.filter { seedId in it }.forEach { list ->
            val share = min(1.0, 20.0 / list.size)
            list.toSet().forEach { if (it != seedId) inPlaylists[it] = (inPlaylists[it] ?: 0.0) + share }
        }
        return Together(sessions, transitions, inPlaylists)
    }

    /** How well [other] goes with [seed]: 0 when nothing links them, about 2 to 8 when much does. */
    fun similarity(seed: Song, other: Song, together: Together): Double {
        var score = 0.0
        score += 1.5 * ln(1.0 + (together.sessions[other.id] ?: 0))
        score += 1.0 * ln(1.0 + (together.transitions[other.id] ?: 0.0))
        score += 1.2 * sqrt(together.playlists[other.id] ?: 0.0)
        val seedArtist = TasteProfile.artistKey(seed.artist)
        if (seedArtist != null && seedArtist == TasteProfile.artistKey(other.artist)) score += 2.0
        if (seed.albumId > 0 && seed.albumId == other.albumId) score += 1.0
        if (seed.folderPath.isNotBlank() && seed.folderPath == other.folderPath) score += 0.8
        val seedYear = seed.year
        val otherYear = other.year
        if (seedYear != null && otherYear != null && seedYear > 0 && otherYear > 0) {
            val gap = abs(seedYear - otherYear)
            if (gap <= 2) score += 0.5 else if (gap <= 6) score += 0.25
        }
        return score
    }

    /**
     * The radio: [seed] first, then up to [size] - 1 songs that go with it, closest more likely
     * first. When too few songs are linked to the seed, the rest is filled by taste.
     */
    fun build(
        seed: Song,
        library: List<Song>,
        profile: TasteProfile,
        together: Together,
        nowMillis: Long,
        random: Random,
        size: Int = SIZE
    ): List<Song> {
        val candidates = library.filter { it.id != seed.id }
        val similarity = candidates.associate { it.id to similarity(seed, it, together) }
        fun weight(song: Song): Double {
            val taste = profile.score(song.tasteItem(), nowMillis).coerceIn(-2.0, 4.5)
            // Similarity leads; taste and freshness only lean
            return 4.0.pow(similarity.getValue(song.id)) * 2.0.pow(taste / 3) * sqrt(profile.freshness(song.id, nowMillis))
        }
        val (linked, others) = candidates.partition { similarity.getValue(it.id) > 0.0 }

        val seedArtist = TasteProfile.artistKey(seed.artist)
        val seedArtistMax = (size * SEED_ARTIST_SHARE).toInt().coerceAtLeast(1)
        val counts = HashMap<String, Int>()
        seedArtist?.let { counts[it] = 1 }
        val chosen = LinkedHashSet<Song>()
        fun take(pool: List<Song>, capped: Boolean) {
            for (song in pool) {
                if (chosen.size >= size - 1) return
                if (song in chosen) continue
                val key = TasteProfile.artistKey(song.artist)
                if (capped && key != null) {
                    val max = if (key == seedArtist) seedArtistMax else MAX_PER_ARTIST
                    if ((counts[key] ?: 0) >= max) continue
                }
                if (key != null) counts[key] = (counts[key] ?: 0) + 1
                chosen.add(song)
            }
        }
        take(TasteOrder.weightedShuffle(linked, random, ::weight), capped = true)
        take(TasteOrder.weightedShuffle(others, random) { profile.weight(it.tasteItem(), nowMillis) }, capped = true)
        // A library with few artists: let the cap go rather than end the radio early
        take(TasteOrder.weightedShuffle(linked + others, random, ::weight), capped = false)

        // Closest songs tend to come first, artists spread out (the seed stays first)
        val ordered = TasteOrder.weightedShuffle(chosen.toList(), random, ::weight)
        return TasteOrder.spreadArtists(listOf(seed) + ordered) { it.artist }
    }
}
