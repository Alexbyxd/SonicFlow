package com.alexbyxd.sonicflow.viewmodel

import java.util.Locale

/**
 * T9 / S32 — pure Kotlin library catalogue logic. It carries no Android or
 * Compose dependencies so album grouping, artist grouping, cross-tab search,
 * playlist duration totals and duration formatting can be tested on the JVM.
 */
data class CatalogSong(
    val id: Long,
    val title: String,
    val artist: String,
    val albumId: Long,
    val durationMs: Long,
    /**
     * Date-added sort key (epoch seconds) carried for the search result ordering;
     * the catalog operations themselves do not read it.
     */
    val dateAdded: Long
)

data class CatalogAlbum(
    val albumId: Long,
    val name: String,
    val artist: String,
    val songs: List<CatalogSong>,
    val coverSongId: Long?
) {
    val songCount: Int get() = songs.size
    val totalDurationMs: Long get() = LibraryCatalog.totalDurationMs(songs)
}

data class CatalogArtist(
    val name: String,
    val songs: List<CatalogSong>,
    val coverSongId: Long?
) {
    val songCount: Int get() = songs.size
}

data class CatalogSearchHit(
    val song: CatalogSong,
    /** Album name resolved from MediaStore, or null when it could not be resolved. */
    val albumName: String?
)

data class DurationParts(
    val hours: Long,
    val minutes: Long,
    val seconds: Long
)

object LibraryCatalog {

    /**
     * Album-id validity rule shared by album grouping and search: only positive
     * album ids can carry a resolved album name. An invalid id (0, the
     * MediaStore "unknown album" sentinel, or a negative id) never resolves a
     * name, even when the caller-supplied map contains that key.
     */
    private fun isValidAlbumId(albumId: Long): Boolean = albumId > 0L

    /** Resolved album name for [song], applying the shared album-id validity rule. */
    private fun albumNameFor(song: CatalogSong, albumNames: Map<Long, String>): String? =
        if (isValidAlbumId(song.albumId)) {
            albumNames[song.albumId]?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }

    /**
     * Groups songs by albumId using names resolved externally (MediaStore
     * Audio.Albums lives in the ViewModel). Albums without a non-blank name or
     * with an invalid id are skipped so the grid never shows untitled sleeves.
     */
    fun groupAlbums(songs: List<CatalogSong>, albumNames: Map<Long, String>): List<CatalogAlbum> =
        songs
            .filter { isValidAlbumId(it.albumId) }
            .groupBy { it.albumId }
            .mapNotNull { (albumId, albumSongs) ->
                val name = albumNameFor(albumSongs.first(), albumNames) ?: return@mapNotNull null
                val sortedSongs = albumSongs.sortedWith(
                    compareBy<CatalogSong> { it.title.lowercase(Locale.ROOT) }.thenBy { it.id }
                )
                CatalogAlbum(
                    albumId = albumId,
                    name = name,
                    artist = dominantArtist(albumSongs),
                    songs = sortedSongs,
                    coverSongId = sortedSongs.firstOrNull()?.id
                )
            }
            .sortedWith(compareBy<CatalogAlbum> { it.name.lowercase(Locale.ROOT) }.thenBy { it.albumId })

    /**
     * Album artist policy: most songs wins, then the case-insensitive name, and finally
     * the raw name so two spellings that differ only by case ("Zed" / "ZED") resolve the
     * same way whatever order the songs arrive in.
     */
    private fun dominantArtist(albumSongs: List<CatalogSong>): String =
        albumSongs
            .map { it.artist.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { it.key.lowercase(Locale.ROOT) }
                    .thenBy { it.key }
            )
            .firstOrNull()
            ?.key
            .orEmpty()

    /** Groups songs by trimmed artist name, skipping empty artists. */
    fun groupArtists(songs: List<CatalogSong>): List<CatalogArtist> =
        songs
            .filter { it.artist.isNotBlank() }
            .groupBy { it.artist.trim() }
            .map { (artist, artistSongs) ->
                val sortedSongs = artistSongs.sortedWith(
                    compareBy<CatalogSong> { it.title.lowercase(Locale.ROOT) }.thenBy { it.id }
                )
                CatalogArtist(
                    name = artist,
                    songs = sortedSongs,
                    coverSongId = sortedSongs.firstOrNull()?.id
                )
            }
            .sortedWith(compareBy<CatalogArtist> { it.name.lowercase(Locale.ROOT) }.thenBy { it.name })

    /**
     * Real-time library search across all three tabs: matches title, artist and
     * resolved album name case-insensitively. A blank query returns no hits so
     * the caller can restore the active tab content.
     *
     * Album names are resolved only for valid album ids (see [albumNameFor]); an
     * invalid id never matches by album name and reports a null album name.
     *
     * The result contains at most one hit per song id. When the input has
     * duplicate entries for the same id, the first entry with a resolvable album
     * name wins; if none resolves, the first matching entry is kept.
     */
    fun search(
        songs: List<CatalogSong>,
        albumNames: Map<Long, String>,
        query: String
    ): List<CatalogSearchHit> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        return songs
            .mapNotNull { song ->
                val albumName = albumNameFor(song, albumNames)
                val matches = song.title.contains(term, ignoreCase = true) ||
                    song.artist.contains(term, ignoreCase = true) ||
                    (albumName != null && albumName.contains(term, ignoreCase = true))
                if (matches) CatalogSearchHit(song, albumName) else null
            }
            .groupBy { it.song.id }
            .map { (_, hitsForSong) ->
                hitsForSong.firstOrNull { it.albumName != null } ?: hitsForSong.first()
            }
            .sortedWith(
                compareBy<CatalogSearchHit> { it.song.title.lowercase(Locale.ROOT) }
                    .thenBy { it.song.artist.lowercase(Locale.ROOT) }
                    .thenBy { it.song.id }
            )
    }

    /** Sum of song durations, clamping any negative value to zero. */
    fun totalDurationMs(songs: List<CatalogSong>): Long =
        songs.sumOf { it.durationMs.coerceAtLeast(0L) }

    fun playlistDurationMs(durations: List<Long>): Long =
        durations.sumOf { it.coerceAtLeast(0L) }

    fun durationParts(durationMs: Long): DurationParts {
        val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
        return DurationParts(
            hours = totalSeconds / 3600L,
            minutes = (totalSeconds % 3600L) / 60L,
            seconds = totalSeconds % 60L
        )
    }

    /** Clock format for song rows: `m:ss` or `h:mm:ss`. */
    fun formatDurationMs(durationMs: Long): String {
        val parts = durationParts(durationMs)
        return if (parts.hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", parts.hours, parts.minutes, parts.seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", parts.minutes, parts.seconds)
        }
    }
}
