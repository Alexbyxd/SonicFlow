package com.alexbyxd.sonicflow.model

import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.File
import java.io.Serializable
import androidx.core.net.toUri

data class SongItem(
    @JvmField val id: Long,
    @JvmField val title: String,
    @JvmField val artist: String,
    @JvmField val albumId: Long,
    @JvmField val path: String?,
    @JvmField val duration: Long,
    @JvmField val dateAdded: Long,
    @JvmField val data: String?
) : Serializable {

    @JvmField var thumbnailUrl: String? = null
    @JvmField var lufs: Float? = null

    /**
     * Album artwork resolved from an online catalogue (Deezer / iTunes) for a
     * local file that carries no embedded picture. Filled by the artwork
     * provider; `null` until a lookup succeeds, and it stays `null` when no
     * catalogue knows the song.
     */
    @JvmField var artworkUrl: String? = null

    private var uriString: String? = null

    var contentUri: Uri
        get() = uriString?.toUri() ?: "content://media/external/audio/media/$id".toUri()
        set(value) {
            uriString = value.toString()
        }

    // Main constructor with automatic cleaning fallbacks
    constructor(
        id: Long,
        rawTitle: String?,
        rawArtist: String?,
        albumId: Long,
        path: String?,
        duration: Long,
        dateAdded: Long
    ) : this(
        id,
        cleanTitle(rawTitle, path),
        cleanArtist(rawArtist, path),
        albumId,
        path,
        duration,
        dateAdded,
        path
    )

    // Secondary constructor without duration for backwards compatibility
    constructor(id: Long, title: String?, artist: String?, albumId: Long, path: String?, dateAdded: Long) : 
        this(id, title, artist, albumId, path, 0, dateAdded)

    fun getAlbumArtUri(): Uri? {
        if (thumbnailUrl != null) return thumbnailUrl!!.toUri()
        if (albumId > 0) {
            return "content://media/external/audio/albumart/$albumId".toUri()
        }
        if (path != null && File(path).exists()) {
            return Uri.fromFile(File(path))
        }
        getOnlineArtworkUri()?.let { return it }
        return contentUri
    }

    /**
     * Artwork resolved online for this song, or `null` when nothing was found.
     * This is the last resort: embedded pictures and MediaStore album art stay
     * the preferred sources.
     */
    fun getOnlineArtworkUri(): Uri? = artworkUrl?.takeIf { it.isNotBlank() }?.toUri()

    @RequiresApi(Build.VERSION_CODES.Q)
    fun getEmbeddedPicture(context: android.content.Context): ByteArray? {
        val currentPath = path ?: return null
        if (currentPath.startsWith("http")) return null
        try {
            context.contentResolver.openFileDescriptor(contentUri, "r")?.use { pfd ->
                android.media.MediaMetadataRetriever().use { mmr ->
                    mmr.setDataSource(pfd.fileDescriptor)
                    return mmr.embeddedPicture
                }
            }
        } catch (_: Exception) {}
        return null
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false
        val songItem = other as SongItem
        return id == songItem.id
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }

    companion object {
        private fun cleanTitle(rawTitle: String?, path: String?): String {
            var cleanTitle = rawTitle ?: "Unknown Title"
            if (cleanTitle.trim().isEmpty() || cleanTitle.equals("<unknown>", ignoreCase = true)) {
                cleanTitle = "Unknown Title"
            }
            if (path != null && cleanTitle == "Unknown Title") {
                try {
                    var fileName = File(path).name
                    if (fileName.lowercase().endsWith(".mp3")) {
                        fileName = fileName.substring(0, fileName.length - 4)
                    } else if (fileName.lowercase().endsWith(".m4a")) {
                        fileName = fileName.substring(0, fileName.length - 4)
                    }
                    if (fileName.contains(" - ")) {
                        val parts = fileName.split(" - ", limit = 2)
                        cleanTitle = parts[0].trim()
                    } else {
                        cleanTitle = fileName.trim()
                    }
                } catch (_: Exception) {}
            }
            return cleanTitle
        }

        private fun cleanArtist(rawArtist: String?, path: String?): String {
            var cleanArtist = rawArtist ?: "Unknown Artist"
            if (cleanArtist.trim().isEmpty() || cleanArtist.equals("<unknown>", ignoreCase = true)) {
                cleanArtist = "Unknown Artist"
            }
            if (path != null && cleanArtist == "Unknown Artist") {
                try {
                    var fileName = File(path).name
                    if (fileName.lowercase().endsWith(".mp3")) {
                        fileName = fileName.substring(0, fileName.length - 4)
                    } else if (fileName.lowercase().endsWith(".m4a")) {
                        fileName = fileName.substring(0, fileName.length - 4)
                    }
                    if (fileName.contains(" - ")) {
                        val parts = fileName.split(" - ", limit = 2)
                        cleanArtist = parts[1].trim()
                    }
                } catch (_: Exception) {}
            }
            return cleanArtist
        }
    }
}

fun SongItem.toPlaylistSongEntity(playlistId: Long, position: Int = 0): com.alexbyxd.sonicflow.data.db.PlaylistSongEntity {
    return com.alexbyxd.sonicflow.data.db.PlaylistSongEntity(
        playlistId = playlistId,
        songId = this.id.toString(),
        title = this.title,
        artist = this.artist,
        album = "",
        duration = this.duration,
        thumbnailUrl = this.thumbnailUrl ?: this.path,
        addedAt = System.currentTimeMillis(),
        position = position,
        lufs = this.lufs
    )
}

fun com.alexbyxd.sonicflow.data.db.PlaylistSongEntity.toSongItem(): SongItem? {
    // Every playable song is a local MediaStore entry; ids that are not media ids
    // are leftovers from the removed online catalogue and cannot be resolved.
    val localId = this.songId.toLongOrNull() ?: return null
    return SongItem(
        localId,
        this.title,
        this.artist,
        -1L, // albumId
        this.thumbnailUrl, // path is stored in thumbnailUrl
        this.duration,
        this.addedAt
    ).apply {
        this.lufs = this@toSongItem.lufs
    }
}
