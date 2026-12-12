package com.lordyhas.muzik.data.repository

import android.content.Context
import com.lordyhas.muzik.data.local.LikedSongEntity
import com.lordyhas.muzik.data.local.LibraryDao
import com.lordyhas.muzik.data.local.MuzikDatabase
import com.lordyhas.muzik.data.local.PlayEventEntity
import com.lordyhas.muzik.data.local.PlayStatEntity
import com.lordyhas.muzik.data.model.PlayOutcome
import com.lordyhas.muzik.data.model.SongSignals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Likes and listening history, backed by Room. */
class LibraryRepository(context: Context) {

    private val database = MuzikDatabase.getInstance(context)
    private val dao = database.libraryDao()

    fun getLikedSongs(): Flow<List<LikedSongEntity>> = dao.getLikedSongs()

    fun getPlayStats(): Flow<List<PlayStatEntity>> = dao.getPlayStats()

    suspend fun setLiked(songId: Long, liked: Boolean) {
        if (liked) dao.like(LikedSongEntity(songId, System.currentTimeMillis())) else dao.unlike(songId)
    }

    suspend fun recordPlay(songId: Long, playedAt: Long = System.currentTimeMillis()) {
        dao.ensurePlayStat(songId)
        dao.incrementPlayCount(songId, playedAt)
    }

    /** How a play ended (full play or skip) and the play itself, for the listening history. */
    suspend fun recordOutcome(songId: Long, playedAt: Long, listenedMs: Long, outcome: PlayOutcome) {
        dao.ensurePlayStat(songId)
        when (outcome) {
            PlayOutcome.COMPLETED -> dao.incrementCompleteCount(songId)
            PlayOutcome.SKIPPED -> dao.incrementSkipCount(songId)
            PlayOutcome.PARTIAL -> Unit
        }
        dao.insertPlayEvent(PlayEventEntity(songId = songId, playedAt = playedAt, listenedMs = listenedMs, outcome = outcome.code))
        dao.trimPlayEvents(LibraryDao.MAX_PLAY_EVENTS)
    }

    /** The latest plays, oldest first. */
    suspend fun recentPlayEvents(limit: Int = LibraryDao.MAX_PLAY_EVENTS): List<PlayEventEntity> =
        dao.getRecentPlayEvents(limit)

    /** Every song's likes, plays, skips and playlists, kept up to date by Room. */
    fun getSignals(): Flow<Map<Long, SongSignals>> = combine(
        dao.getPlayStats(),
        dao.getLikedSongs(),
        database.playlistDao().getAllPlaylistSongs()
    ) { stats, liked, playlistRows ->
        val likedIds = liked.mapTo(HashSet()) { it.songId }
        val playlistCounts = playlistRows.groupingBy { it.songId }.eachCount()
        val ids = stats.map { it.songId } + likedIds + playlistCounts.keys
        val statsById = stats.associateBy { it.songId }
        ids.distinct().associateWith { id ->
            val stat = statsById[id]
            SongSignals(
                playCount = stat?.playCount ?: 0,
                lastPlayedAt = stat?.lastPlayedAt ?: 0L,
                skipCount = stat?.skipCount ?: 0,
                completeCount = stat?.completeCount ?: 0,
                liked = id in likedIds,
                playlistCount = playlistCounts[id] ?: 0
            )
        }
    }

    /** One-time import of the old SharedPreferences "recently played" list (most recent first). */
    suspend fun importRecentHistory(songIdsMostRecentFirst: List<Long>) {
        val now = System.currentTimeMillis()
        dao.insertPlayStats(
            songIdsMostRecentFirst.mapIndexed { i, id -> PlayStatEntity(id, playCount = 1, lastPlayedAt = now - i * 1000L) }
        )
    }
}
