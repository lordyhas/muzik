package com.lordyhas.muzik

import com.lordyhas.muzik.data.model.MixForYou
import com.lordyhas.muzik.data.model.SongSignals
import com.lordyhas.muzik.data.model.TasteItem
import com.lordyhas.muzik.data.model.TasteProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MixForYouTest {

    private val now = 1_800_000_000_000L

    /** 200 songs by 40 artists; the first 60 have been played, the first 10 are liked. */
    private val library = (1..200).map { TasteItem(it.toLong(), "Artist ${it % 40}") }
    private val profile = TasteProfile(
        (1..60).associate { id ->
            id.toLong() to SongSignals(playCount = 3, lastPlayedAt = now - 10L * 24 * 3600 * 1000, completeCount = 3, liked = id <= 10)
        },
        library
    )

    private fun mix(seed: Int, items: List<TasteItem> = library, p: TasteProfile = profile) =
        MixForYou.build(items, { it }, p, now, Random(seed))

    @Test
    fun `the mix has the full size and no repeats`() {
        val mix = mix(1)
        assertEquals(MixForYou.SIZE, mix.size)
        assertEquals(mix.size, mix.toSet().size)
    }

    @Test
    fun `most of it is known songs, the rest unheard ones`() {
        val mix = mix(2)
        val unheard = mix.count { it.songId > 60 }
        assertEquals((MixForYou.SIZE * MixForYou.UNHEARD_SHARE).toInt(), unheard)
    }

    @Test
    fun `no artist takes more than its share`() {
        repeat(10) { seed ->
            val perArtist = mix(seed).groupingBy { it.artist }.eachCount()
            assertTrue(perArtist.values.all { it <= MixForYou.MAX_PER_ARTIST })
        }
    }

    @Test
    fun `liked songs make it in more often than other known songs`() {
        var liked = 0
        repeat(50) { seed -> liked += mix(seed).count { it.songId <= 10 } }
        // 35 known places out of 60 known songs: a flat pick would take about 5.8 of the 10 liked
        assertTrue("liked per mix: ${liked / 50.0}", liked / 50.0 > 7.0)
    }

    @Test
    fun `without history the mix is still full and varied`() {
        val mix = mix(3, p = TasteProfile(emptyMap(), library))
        assertEquals(MixForYou.SIZE, mix.size)
        assertTrue(mix.zipWithNext().none { (a, b) -> a.artist == b.artist })
    }

    @Test
    fun `a single artist library still gives a full mix`() {
        val solo = (1..80).map { TasteItem(it.toLong(), "Solo") }
        assertEquals(MixForYou.SIZE, mix(4, solo, TasteProfile.EMPTY).size)
    }

    @Test
    fun `a small library gives every song once`() {
        val small = library.take(12)
        assertEquals(small.toSet(), mix(5, small).toSet())
    }
}
