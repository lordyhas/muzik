package com.lordyhas.muzik

import com.lordyhas.muzik.data.model.SongSignals
import com.lordyhas.muzik.data.model.TasteItem
import com.lordyhas.muzik.data.model.TasteProfile
import com.lordyhas.muzik.service.QueueEntry
import com.lordyhas.muzik.service.QueueRules
import com.lordyhas.muzik.service.SmartShuffle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SmartShuffleTest {

    private val now = 1_800_000_000_000L

    private fun entry(id: Int, artist: String, added: Boolean = false) =
        QueueEntry(id.toLong(), added = added, order = if (added) -1 else id - 1, tag = id - 1, artist = artist)

    @Test
    fun `shuffle keeps added songs in their slots and every album song`() {
        val queue = listOf(entry(1, "A"), entry(2, "A"), entry(3, "B", added = true), entry(4, "B"), entry(5, "C"), entry(6, "C"))
        val shuffled = QueueRules.shuffled(queue, 1, Random(7))
        assertEquals(queue.take(3), shuffled.take(3))
        assertEquals(queue.drop(3).toSet(), shuffled.drop(3).toSet())
    }

    @Test
    fun `shuffle spreads artists when it can`() {
        val queue = listOf(entry(1, "X")) + (2..9).map { entry(it, if (it % 2 == 0) "A" else "B") }
        repeat(20) { seed ->
            val upcoming = QueueRules.shuffled(queue, 0, Random(seed)).drop(1).map { it.artist }
            assertTrue(upcoming.zipWithNext().none { (a, b) -> a == b })
        }
    }

    @Test
    fun `liked songs tend to come first`() {
        val songs = (1..40).map { TasteItem(it.toLong(), "Artist $it") }
        val profile = TasteProfile(
            (1..5).associate { it.toLong() to SongSignals(playCount = 10, completeCount = 10, liked = true) },
            songs
        )
        var likedInTopTen = 0
        repeat(100) { seed ->
            likedInTopTen += SmartShuffle.order(songs, { it }, Random(seed), profile, now).take(10).count { it.songId <= 5 }
        }
        // Plain shuffle would put 5 x 10/40 = 1.25 liked songs in the first ten
        assertTrue("liked in top ten: ${likedInTopTen / 100.0}", likedInTopTen / 100.0 > 2.5)
    }

    @Test
    fun `smart order keeps every song`() {
        val songs = (1..30).map { TasteItem(it.toLong(), "Artist ${it % 4}") }
        val ordered = SmartShuffle.order(songs, { it }, Random(1), TasteProfile.EMPTY, now)
        assertEquals(songs.toSet(), ordered.toSet())
    }
}
