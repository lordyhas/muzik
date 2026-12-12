package com.lordyhas.muzik.service

import com.lordyhas.muzik.data.model.TasteItem
import com.lordyhas.muzik.data.model.TasteOrder
import com.lordyhas.muzik.data.model.TasteProfile
import com.lordyhas.muzik.data.repository.TasteStore
import kotlin.random.Random

/**
 * Muzik's shuffle: still random, but songs the listener likes tend to come earlier, songs
 * heard in the last hours and often skipped ones later, and the same artist doesn't play twice
 * in a row when something else can come in between. Every song stays in the list.
 */
object SmartShuffle {

    /** [items] in smart shuffle order; [item] tells who each one is. */
    fun <T> order(
        items: List<T>,
        item: (T) -> TasteItem,
        random: Random = Random.Default,
        profile: TasteProfile = TasteStore.profile(items.map(item)),
        nowMillis: Long = System.currentTimeMillis()
    ): List<T> {
        val weighted = TasteOrder.weightedShuffle(items, random) { profile.weight(item(it), nowMillis) }
        return TasteOrder.spreadArtists(weighted) { item(it).artist }
    }

    /** The weight of a queue entry, for [QueueRules.shuffled] on the player's own queue. */
    fun queueWeight(entries: List<QueueEntry>, nowMillis: Long = System.currentTimeMillis()): (QueueEntry) -> Double {
        val profile = TasteStore.profile(entries.map { it.tasteItem() })
        return { entry -> profile.weight(entry.tasteItem(), nowMillis) }
    }

    private fun QueueEntry.tasteItem() = TasteItem(songId, artist)
}
