package com.lordyhas.muzik.data.model

/** How the listener's own playlists are ordered. */
enum class PlaylistSort(val label: String) {
    OLDEST("Oldest first"),
    NEWEST("Newest first"),
    NAME("Name"),
    LAST_PLAYED("Recently played");

    /** [lastPlayed] maps a playlist id to when it was last started; never played ones go last, newest first. */
    fun apply(playlists: List<Playlist>, lastPlayed: Map<String, Long>): List<Playlist> = when (this) {
        OLDEST -> playlists.sortedBy { it.createdAt }
        NEWEST -> playlists.sortedByDescending { it.createdAt }
        NAME -> playlists.sortedBy { it.name.lowercase() }
        LAST_PLAYED -> playlists.sortedWith(
            compareByDescending<Playlist> { lastPlayed[it.id] ?: 0L }.thenByDescending { it.createdAt }
        )
    }
}

/** The playlist kept first and the one kept last, whatever the sort order. Never the same one. */
data class PlaylistEnds(val firstId: String? = null, val lastId: String? = null) {

    /** Keeps [id] first (taking the place of the previous one), or lets it go if it already was. */
    fun toggleFirst(id: String): PlaylistEnds =
        if (firstId == id) copy(firstId = null) else PlaylistEnds(id, lastId.takeIf { it != id })

    /** Same as [toggleFirst], for the last place. */
    fun toggleLast(id: String): PlaylistEnds =
        if (lastId == id) copy(lastId = null) else PlaylistEnds(firstId.takeIf { it != id }, id)

    fun without(id: String): PlaylistEnds =
        PlaylistEnds(firstId.takeIf { it != id }, lastId.takeIf { it != id })

    /** Moves the kept playlists to their ends; ids that no longer exist are ignored. */
    fun apply(sorted: List<Playlist>): List<Playlist> {
        val (first, others) = sorted.partition { it.id == firstId }
        val (last, middle) = others.partition { it.id == lastId }
        return first + middle + last
    }
}

fun Map<String, Long>.encodeLastPlayed(): String = entries.joinToString("\n") { (id, time) -> "$time:$id" }

fun decodeLastPlayed(saved: String?): Map<String, Long> =
    saved.orEmpty().lines().mapNotNull { line ->
        val time = line.substringBefore(':').toLongOrNull()
        val id = line.substringAfter(':', missingDelimiterValue = "")
        if (time == null || id.isBlank()) null else id to time
    }.toMap()
