package com.lordyhas.muzik.data.repository

import android.content.Context
import com.lordyhas.muzik.data.model.Song
import com.lordyhas.muzik.data.model.SongSignals
import com.lordyhas.muzik.data.model.TasteItem
import com.lordyhas.muzik.data.model.TasteProfile
import com.lordyhas.muzik.data.model.tasteItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide view of the listener's taste, shared by the UI and the playback service (which
 * shuffles on its own when the album loops or from Android Auto). It follows the Room signals
 * live; the app tells it which songs are in the library with [setLibrary].
 */
object TasteStore {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    private val _signals = MutableStateFlow<Map<Long, SongSignals>>(emptyMap())
    val signals: StateFlow<Map<Long, SongSignals>> = _signals.asStateFlow()

    @Volatile
    private var library: List<TasteItem> = emptyList()

    @Synchronized
    fun init(context: Context) {
        if (started) return
        started = true
        val repository = LibraryRepository(context.applicationContext)
        scope.launch {
            repository.getSignals().collect { _signals.value = it }
        }
    }

    /** The visible library, so artists the listener loves lift their unplayed songs too. */
    fun setLibrary(songs: List<Song>) {
        library = songs.map { it.tasteItem() }
    }

    /**
     * The listener's taste right now. [fallback] stands in for the library when the app hasn't
     * loaded it in this process (the playback service started on its own).
     */
    fun profile(fallback: List<TasteItem> = emptyList()): TasteProfile =
        TasteProfile(_signals.value, library.ifEmpty { fallback })
}
