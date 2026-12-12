package com.lordyhas.muzik

import android.net.FakeUri
import com.lordyhas.muzik.data.model.HistoryPlay
import com.lordyhas.muzik.data.model.PlayOutcome
import com.lordyhas.muzik.data.model.Song
import com.lordyhas.muzik.data.model.SongRadio
import com.lordyhas.muzik.data.model.TasteProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SongRadioTest {

    private val now = 1_800_000_000_000L
    private val minute = 60_000L

    private fun song(id: Long, artist: String, albumId: Long = id, folder: String = "/music/$artist", year: Int? = null) = Song(
        id = id,
        title = "Song $id",
        artist = artist,
        album = "Album $albumId",
        albumId = albumId,
        duration = 200_000L,
        contentUri = FakeUri("content://media/$id"),
        folderPath = folder,
        year = year
    )

    private fun play(id: Long, at: Long, outcome: PlayOutcome = PlayOutcome.COMPLETED) = HistoryPlay(id, at, outcome)
    private val noHistory = SongRadio.Together(emptyMap(), emptyMap(), emptyMap())

    @Test
    fun `songs heard in the same session count, other sessions and skips don't`() {
        val history = listOf(
            play(1, 0), play(2, 4 * minute), play(3, 8 * minute, PlayOutcome.SKIPPED),
            play(4, 3 * 60 * minute) // hours later: another session
        )
        val together = SongRadio.together(1, history, emptyList())
        assertEquals(mapOf(2L to 1), together.sessions)
        assertEquals(1.0, together.transitions[2L]!!, 1e-9)
    }

    @Test
    fun `big playlists count less than small ones`() {
        val small = listOf(1L, 2L, 3L)
        val big = listOf(1L, 4L) + (100L..200L)
        val together = SongRadio.together(1, emptyList(), listOf(small, big))
        assertTrue(together.playlists.getValue(2L) > together.playlists.getValue(4L))
        assertEquals(null, together.playlists[1L])
    }

    @Test
    fun `tags link songs from day one`() {
        val seed = song(1, "Ayo", albumId = 10, year = 2004)
        assertTrue(SongRadio.similarity(seed, song(2, "Ayo", albumId = 10), noHistory) > SongRadio.similarity(seed, song(3, "Ayo"), noHistory))
        assertTrue(SongRadio.similarity(seed, song(3, "Ayo"), noHistory) > SongRadio.similarity(seed, song(4, "Bo", year = 2005), noHistory))
        assertEquals(0.0, SongRadio.similarity(seed, song(5, "Cy"), noHistory), 1e-9)
    }

    @Test
    fun `the radio starts with the seed and holds no repeats`() {
        val library = (1L..120L).map { song(it, "Artist ${it % 15}") }
        val radio = SongRadio.build(library[0], library, TasteProfile.EMPTY, noHistory, now, Random(1))
        assertEquals(library[0], radio.first())
        assertEquals(SongRadio.SIZE, radio.size)
        assertEquals(radio.size, radio.toSet().size)
    }

    @Test
    fun `songs heard with the seed come early`() {
        val library = (1L..120L).map { song(it, "Artist $it") }
        val history = (0 until 5).flatMap { day ->
            val start = day * 24 * 60 * minute
            listOf(play(1, start), play(77, start + 4 * minute), play(78, start + 8 * minute))
        }
        val together = SongRadio.together(1, history, emptyList())
        repeat(10) { seed ->
            val radio = SongRadio.build(library[0], library, TasteProfile.EMPTY, together, now, Random(seed))
            // 77 always follows the seed, 78 was only heard in the same sessions
            assertTrue(radio.indexOfFirst { it.id == 77L } in 1..5)
            assertTrue(radio.indexOfFirst { it.id == 78L } in 1..10)
        }
    }

    @Test
    fun `the seed artist doesn't take over the radio`() {
        val library = (1L..60L).map { song(it, "Ayo") } + (61L..160L).map { song(it, "Other ${it % 20}") }
        val radio = SongRadio.build(library[0], library, TasteProfile.EMPTY, noHistory, now, Random(2))
        assertTrue(radio.count { it.artist == "Ayo" } <= (SongRadio.SIZE * SongRadio.SEED_ARTIST_SHARE).toInt())
        assertTrue(radio[1].artist != "Ayo")
    }

    @Test
    fun `a small library gives every song once`() {
        val library = (1L..8L).map { song(it, "Artist $it") }
        assertEquals(library.toSet(), SongRadio.build(library[3], library, TasteProfile.EMPTY, noHistory, now, Random(3)).toSet())
    }
}
