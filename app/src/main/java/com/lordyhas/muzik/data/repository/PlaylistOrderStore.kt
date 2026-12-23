package com.lordyhas.muzik.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.lordyhas.muzik.data.model.PlaylistEnds
import com.lordyhas.muzik.data.model.decodeLastPlayed
import com.lordyhas.muzik.data.model.encodeLastPlayed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which playlists are kept first and last, and when each one was last started, persisted in
 * `muzik_prefs`. Process-wide, since the playback service records playlists started from the car.
 */
object PlaylistOrderStore {

    private const val PREFS = "muzik_prefs"
    private const val KEY_FIRST = "playlist_kept_first"
    private const val KEY_LAST = "playlist_kept_last"
    private const val KEY_LAST_PLAYED = "playlist_last_played"

    private var prefs: SharedPreferences? = null

    private val _ends = MutableStateFlow(PlaylistEnds())
    val ends: StateFlow<PlaylistEnds> = _ends.asStateFlow()

    private val _lastPlayed = MutableStateFlow<Map<String, Long>>(emptyMap())
    val lastPlayed: StateFlow<Map<String, Long>> = _lastPlayed.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _ends.value = PlaylistEnds(p.getString(KEY_FIRST, null), p.getString(KEY_LAST, null))
        _lastPlayed.value = decodeLastPlayed(p.getString(KEY_LAST_PLAYED, null))
    }

    fun setEnds(ends: PlaylistEnds) {
        _ends.value = ends
        prefs?.edit {
            putString(KEY_FIRST, ends.firstId)
            putString(KEY_LAST, ends.lastId)
        }
    }

    @Synchronized
    fun markPlayed(playlistId: String) = saveLastPlayed(_lastPlayed.value + (playlistId to System.currentTimeMillis()))

    /** Forgets a deleted playlist. */
    @Synchronized
    fun remove(playlistId: String) {
        setEnds(_ends.value.without(playlistId))
        saveLastPlayed(_lastPlayed.value - playlistId)
    }

    private fun saveLastPlayed(next: Map<String, Long>) {
        _lastPlayed.value = next
        prefs?.edit { putString(KEY_LAST_PLAYED, next.encodeLastPlayed()) }
    }
}
