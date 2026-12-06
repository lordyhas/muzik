package com.lordyhas.muzik.data.model

import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * "Mix for you": a playlist picked from the listener's own library and history.
 *
 * - Most of it comes from songs they already know (played or liked), weighted by taste: liked,
 *   finished, often played songs are more likely, songs heard in the last hours less.
 * - The rest is songs they never played, weighted by how much they like the artist (and a
 *   welcome for new songs), so the mix also brings out forgotten corners of the library.
 * - No artist takes more than [MAX_PER_ARTIST] places, and the same artist never plays twice
 *   in a row when avoidable.
 *
 * Without any history it is a varied random pick. The app builds one per day (see
 * MusicViewModel), so the mix doesn't move while it's being listened to.
 */
object MixForYou {

    const val SIZE = 50
    const val MAX_PER_ARTIST = 4

    /** Share of the mix that goes to songs never played, once there is a history. */
    const val UNHEARD_SHARE = 0.3

    /** The mix for the whole [library], from the listener's [signals]. */
    fun forLibrary(library: List<Song>, signals: Map<Long, SongSignals>, nowMillis: Long, random: Random): List<Song> {
        val profile = TasteProfile(signals, library.map { it.tasteItem() })
        return build(library, Song::tasteItem, profile, nowMillis, random)
    }

    fun <T> build(
        items: List<T>,
        item: (T) -> TasteItem,
        profile: TasteProfile,
        nowMillis: Long,
        random: Random,
        size: Int = SIZE
    ): List<T> {
        if (items.isEmpty()) return emptyList()
        val (known, unheard) = items.partition {
            val s = profile.signalsOf(item(it).songId)
            s.playCount > 0 || s.liked
        }
        val unheardTarget = if (known.isEmpty()) size else (size * UNHEARD_SHARE).roundToInt()
        val knownTarget = size - unheardTarget

        val knownPicks = TasteOrder.weightedShuffle(known, random) { profile.weight(item(it), nowMillis) }
        // Unheard songs have no freshness to speak of: only the artist and newness count
        val unheardPicks = TasteOrder.weightedShuffle(unheard, random) {
            2.0.pow(profile.score(item(it), nowMillis).coerceIn(-2.0, 4.5) / 1.5)
        }

        val counts = HashMap<String, Int>()
        val chosen = LinkedHashSet<T>()
        fun take(candidates: List<T>, target: Int, capped: Boolean = true) {
            var taken = 0
            for (candidate in candidates) {
                if (taken >= target || chosen.size >= size) return
                if (candidate in chosen) continue
                val key = TasteProfile.artistKey(item(candidate).artist)
                if (capped && key != null && (counts[key] ?: 0) >= MAX_PER_ARTIST) continue
                if (key != null) counts[key] = (counts[key] ?: 0) + 1
                chosen.add(candidate)
                taken++
            }
        }
        take(knownPicks, knownTarget)
        take(unheardPicks, unheardTarget)
        // Not enough of one kind (a small library, or few played songs): fill with the other
        take(knownPicks, size)
        take(unheardPicks, size)
        // Still short: the library has too few artists for the cap, so let it go
        take(knownPicks, size, capped = false)
        take(unheardPicks, size, capped = false)

        val ordered = TasteOrder.weightedShuffle(chosen.toList(), random) { profile.weight(item(it), nowMillis) }
        return TasteOrder.spreadArtists(ordered) { item(it).artist }
    }
}
