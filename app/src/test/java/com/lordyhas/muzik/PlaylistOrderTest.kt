package com.lordyhas.muzik

import com.lordyhas.muzik.data.model.Playlist
import com.lordyhas.muzik.data.model.PlaylistEnds
import com.lordyhas.muzik.data.model.PlaylistSort
import com.lordyhas.muzik.data.model.decodeLastPlayed
import com.lordyhas.muzik.data.model.encodeLastPlayed
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistOrderTest {

    private fun playlist(id: String, name: String, createdAt: Long) =
        Playlist(id = id, name = name, songIds = emptyList(), createdAt = createdAt)

    private val playlists = listOf(
        playlist("a", "Road", 1L),
        playlist("b", "chill", 2L),
        playlist("c", "Work", 3L),
        playlist("d", "Alpha", 4L)
    )

    private fun order(sort: PlaylistSort, ends: PlaylistEnds = PlaylistEnds(), lastPlayed: Map<String, Long> = emptyMap()) =
        ends.apply(sort.apply(playlists, lastPlayed)).joinToString("") { it.id }

    @Test
    fun sorts() {
        assertEquals("abcd", order(PlaylistSort.OLDEST))
        assertEquals("dcba", order(PlaylistSort.NEWEST))
        assertEquals("dbac", order(PlaylistSort.NAME))
    }

    @Test
    fun lastPlayed_putsNeverPlayedLast_newestFirst() {
        assertEquals("badc", order(PlaylistSort.LAST_PLAYED, lastPlayed = mapOf("a" to 10L, "b" to 20L)))
    }

    @Test
    fun keptPlaylists_stayAtTheEnds_whateverTheSort() {
        val ends = PlaylistEnds(firstId = "c", lastId = "b")
        assertEquals("cadb", order(PlaylistSort.OLDEST, ends))
        assertEquals("cdab", order(PlaylistSort.NEWEST, ends))
        assertEquals("cdab", order(PlaylistSort.NAME, ends))
    }

    @Test
    fun missingKeptPlaylist_isIgnored() {
        assertEquals("abcd", order(PlaylistSort.OLDEST, PlaylistEnds("gone", "gone too")))
    }

    @Test
    fun toggling_replaces_releases_andNeverKeepsTheSameAtBothEnds() {
        val ends = PlaylistEnds().toggleFirst("a").toggleLast("b")
        assertEquals(PlaylistEnds("a", "b"), ends)
        assertEquals(PlaylistEnds("c", "b"), ends.toggleFirst("c"))
        assertEquals(PlaylistEnds(null, "b"), ends.toggleFirst("a"))
        assertEquals(PlaylistEnds("b", null), ends.toggleFirst("b"))
        assertEquals(PlaylistEnds(null, "a"), ends.toggleLast("a"))
        assertEquals(PlaylistEnds("a", null), ends.without("b"))
    }

    @Test
    fun lastPlayed_roundTrips_andSkipsBadLines() {
        val times = mapOf("a" to 10L, "b" to 20L)
        assertEquals(times, decodeLastPlayed(times.encodeLastPlayed()))
        assertEquals(mapOf("a" to 1L), decodeLastPlayed("1:a\nx:b\n3:\n"))
        assertEquals(emptyMap<String, Long>(), decodeLastPlayed(null))
    }
}
