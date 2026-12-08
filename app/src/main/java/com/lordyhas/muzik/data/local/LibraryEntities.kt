package com.lordyhas.muzik.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A song the user hearted. [songId] is the MediaStore id. */
@Entity(tableName = "liked_songs")
data class LikedSongEntity(
    @PrimaryKey val songId: Long,
    val likedAt: Long
)

/**
 * Listening history per song, used for "Recently played", "Most played", "Rediscover" and the
 * taste profile. [completeCount] and [skipCount] count plays that went to the end or were left
 * early (see PlayOutcomes); they start at 0 for history recorded before v3.
 */
@Entity(tableName = "play_stats")
data class PlayStatEntity(
    @PrimaryKey val songId: Long,
    val playCount: Int,
    val lastPlayedAt: Long,
    @ColumnInfo(defaultValue = "0") val skipCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val completeCount: Int = 0
)

/**
 * One finished play, in order: which songs are heard together and one after the other (song
 * radio). [outcome] is a PlayOutcome code. Only the latest [LibraryDao.MAX_PLAY_EVENTS] are kept.
 */
@Entity(tableName = "play_events")
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val playedAt: Long,
    val listenedMs: Long,
    val outcome: Int
)

@Dao
interface LibraryDao {

    // ─── Likes ────────────────────────────────────────────────────────────────

    @Query("SELECT * FROM liked_songs ORDER BY likedAt DESC")
    fun getLikedSongs(): Flow<List<LikedSongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun like(entity: LikedSongEntity)

    @Query("DELETE FROM liked_songs WHERE songId = :songId")
    suspend fun unlike(songId: Long)

    // ─── Play stats ───────────────────────────────────────────────────────────

    @Query("SELECT * FROM play_stats")
    fun getPlayStats(): Flow<List<PlayStatEntity>>

    @Query("INSERT OR IGNORE INTO play_stats (songId, playCount, lastPlayedAt) VALUES (:songId, 0, 0)")
    suspend fun ensurePlayStat(songId: Long)

    @Query("UPDATE play_stats SET playCount = playCount + 1, lastPlayedAt = :playedAt WHERE songId = :songId")
    suspend fun incrementPlayCount(songId: Long, playedAt: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlayStats(stats: List<PlayStatEntity>)

    @Query("UPDATE play_stats SET completeCount = completeCount + 1 WHERE songId = :songId")
    suspend fun incrementCompleteCount(songId: Long)

    @Query("UPDATE play_stats SET skipCount = skipCount + 1 WHERE songId = :songId")
    suspend fun incrementSkipCount(songId: Long)

    // ─── Play events ──────────────────────────────────────────────────────────

    @Insert
    suspend fun insertPlayEvent(event: PlayEventEntity)

    /** The latest [limit] plays, oldest first. */
    @Query("SELECT * FROM (SELECT * FROM play_events ORDER BY id DESC LIMIT :limit) ORDER BY id ASC")
    suspend fun getRecentPlayEvents(limit: Int): List<PlayEventEntity>

    @Query("DELETE FROM play_events WHERE id <= (SELECT MAX(id) FROM play_events) - :keep")
    suspend fun trimPlayEvents(keep: Int)

    companion object {
        const val MAX_PLAY_EVENTS = 5000
    }
}
