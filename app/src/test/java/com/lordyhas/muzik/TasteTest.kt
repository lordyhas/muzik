package com.lordyhas.muzik

import com.lordyhas.muzik.data.model.PlayOutcome
import com.lordyhas.muzik.data.model.PlayOutcomes
import com.lordyhas.muzik.data.model.SongSignals
import com.lordyhas.muzik.data.model.TasteItem
import com.lordyhas.muzik.data.model.TasteOrder
import com.lordyhas.muzik.data.model.TasteProfile
import com.lordyhas.muzik.service.ListeningTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TasteTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    // ─── Play outcomes ──────────────────────────────────────────────────────

    @Test
    fun `reaching the end is a full play`() {
        assertEquals(PlayOutcome.COMPLETED, PlayOutcomes.classify(5_000, 200_000, endedNaturally = true, movedOn = false))
    }

    @Test
    fun `hearing most of a song is a full play`() {
        assertEquals(PlayOutcome.COMPLETED, PlayOutcomes.classify(170_000, 200_000, endedNaturally = false, movedOn = true))
    }

    @Test
    fun `moving on early is a skip`() {
        assertEquals(PlayOutcome.SKIPPED, PlayOutcomes.classify(10_000, 200_000, endedNaturally = false, movedOn = true))
    }

    @Test
    fun `a short song is skipped within half of it`() {
        assertEquals(PlayOutcome.SKIPPED, PlayOutcomes.classify(15_000, 40_000, endedNaturally = false, movedOn = true))
        assertEquals(PlayOutcome.PARTIAL, PlayOutcomes.classify(25_000, 40_000, endedNaturally = false, movedOn = true))
    }

    @Test
    fun `replacing the queue early is not a skip`() {
        assertEquals(PlayOutcome.PARTIAL, PlayOutcomes.classify(10_000, 200_000, endedNaturally = false, movedOn = false))
    }

    // ─── Listening tracker ──────────────────────────────────────────────────

    @Test
    fun `tracker counts only the time actually playing`() {
        val tracker = ListeningTracker()
        tracker.start(1L, wallMs = now, clockMs = 0, playing = true)
        tracker.setDuration(200_000)
        tracker.setPlaying(false, 10_000) // 10 s heard
        tracker.setPlaying(true, 60_000) // paused for 50 s
        val play = tracker.finish(65_000, endedNaturally = false, movedOn = true)!!
        assertEquals(15_000, play.listenedMs)
        assertEquals(PlayOutcome.SKIPPED, play.outcome)
        assertEquals(now, play.playedAt)
    }

    @Test
    fun `a song passed over while paused is not recorded`() {
        val tracker = ListeningTracker()
        tracker.start(1L, wallMs = now, clockMs = 0, playing = false)
        assertNull(tracker.finish(1_000, endedNaturally = false, movedOn = true))
    }

    @Test
    fun `a play is finished only once`() {
        val tracker = ListeningTracker()
        tracker.start(1L, wallMs = now, clockMs = 0, playing = true)
        assertTrue(tracker.finish(1_000, endedNaturally = true, movedOn = false) != null)
        assertNull(tracker.finish(2_000, endedNaturally = true, movedOn = false))
    }

    // ─── Taste profile ──────────────────────────────────────────────────────

    private val loved = TasteItem(1, "Ayo")
    private val skipped = TasteItem(2, "Bo")
    private val unknown = TasteItem(3, "Cy")
    private val unplayedByLovedArtist = TasteItem(4, "ayo ")

    private val profile = TasteProfile(
        signals = mapOf(
            1L to SongSignals(playCount = 12, lastPlayedAt = now - 10 * day, completeCount = 10, liked = true),
            2L to SongSignals(playCount = 8, lastPlayedAt = now - 10 * day, skipCount = 7, completeCount = 1)
        ),
        library = listOf(loved, skipped, unknown, unplayedByLovedArtist)
    )

    @Test
    fun `liked and finished songs score above unknown ones, skipped ones below`() {
        val lovedScore = profile.score(loved, now)
        val unknownScore = profile.score(unknown, now)
        val skippedScore = profile.score(skipped, now)
        assertTrue(lovedScore > unknownScore)
        assertTrue(skippedScore < unknownScore)
    }

    @Test
    fun `an artist the listener loves lifts their unplayed songs`() {
        assertTrue(profile.score(unplayedByLovedArtist, now) > profile.score(unknown, now))
    }

    @Test
    fun `songs heard in the last hour weigh much less`() {
        val recent = TasteProfile(mapOf(1L to SongSignals(playCount = 1, lastPlayedAt = now - 60_000)), emptyList())
        assertEquals(0.1, recent.freshness(1L, now), 1e-9)
        assertEquals(1.0, recent.freshness(99L, now), 1e-9)
    }

    @Test
    fun `new songs get a small welcome`() {
        val fresh = TasteItem(5, "Dee", dateAdded = (now - 2 * day) / 1000)
        assertTrue(TasteProfile.EMPTY.score(fresh, now) > TasteProfile.EMPTY.score(unknown, now))
    }

    @Test
    fun `weights stay positive`() {
        listOf(loved, skipped, unknown).forEach { assertTrue(profile.weight(it, now) > 0) }
    }

    @Test
    fun `an empty profile has no history`() {
        assertFalse(TasteProfile.EMPTY.hasHistory)
        assertTrue(profile.hasHistory)
    }

    // ─── Ordering ───────────────────────────────────────────────────────────

    @Test
    fun `weighted shuffle keeps every item`() {
        val items = (1..50).toList()
        val shuffled = TasteOrder.weightedShuffle(items, Random(3)) { if (it % 2 == 0) 4.0 else 1.0 }
        assertEquals(items.toSet(), shuffled.toSet())
        assertEquals(items.size, shuffled.size)
    }

    @Test
    fun `heavier items tend to come first`() {
        val items = (1..100).toList()
        var heavyFirst = 0
        repeat(200) { seed ->
            val first = TasteOrder.weightedShuffle(items, Random(seed)) { if (it <= 10) 10.0 else 1.0 }.first()
            if (first <= 10) heavyFirst++
        }
        // 10 items with 10x the weight: about half of the first picks (100 / 190)
        assertTrue("heavy first $heavyFirst times", heavyFirst in 70..140)
    }

    @Test
    fun `spread avoids the same artist twice in a row`() {
        val items = listOf("A", "A", "A", "B", "B", "C")
        val spread = TasteOrder.spreadArtists(items) { it }
        assertEquals(items.sorted(), spread.sorted())
        assertEquals(listOf("A", "B", "A", "B", "A", "C"), spread)
    }

    @Test
    fun `spread leaves a single artist album alone`() {
        val album = listOf(1, 2, 3, 4)
        assertEquals(album, TasteOrder.spreadArtists(album) { "Same" })
    }

    @Test
    fun `unknown artists never count as the same one`() {
        val items = listOf("<unknown>", "<unknown>", "A", "")
        assertEquals(items, TasteOrder.spreadArtists(items) { it })
    }

    @Test
    fun `cap keeps the first songs of each artist`() {
        assertEquals(listOf("A1", "B1", "A2", "B2"), TasteOrder.capPerArtist(listOf("A1", "B1", "A2", "A3", "B2"), 2) { it.take(1) })
    }
}
