package com.alexbyxd.sonicflow.ui.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Single source of truth for the artwork fallback chain every screen shares:
 * embedded picture → MediaStore album art → online catalogue URL → `ic_music_note`.
 *
 * The online URL is filled by [com.alexbyxd.sonicflow.data.artwork.ArtworkProvider]
 * and stays `null` when no catalogue knows the song, which degrades to the icon
 * without an error state or a retry.
 */
object SongArtwork {

    /**
     * Resolves the model to hand to an image loader (Coil/Glide): a `ByteArray`
     * for embedded pictures or a [Uri], or `null` when only the icon is left.
     *
     * Reads the embedded picture, so call it from a worker thread or from
     * [rememberSongArtworkModel].
     */
    fun resolve(context: Context, song: SongItem?, resolvedOnlineUrl: String? = null): Any? {
        if (song == null) return null
        return embeddedPicture(context, song)
            ?: mediaStoreAlbumArt(context, song)
            ?: onlineArtworkUri(context, resolvedOnlineUrl ?: song.artworkUrl)
    }

    /**
     * Online artwork is opt-in. Checking the preference here, not only before the
     * lookup, means a URL resolved while the setting was on is not served after
     * the user turns it off.
     */
    private fun onlineArtworkUri(context: Context, url: String?): Uri? {
        if (url.isNullOrBlank()) return null
        val enabled = context.getSharedPreferences("AppSettings", Context.MODE_PRIVATE)
            .getBoolean("online_artwork_enabled", false)
        return if (enabled) url.toUri() else null
    }

    /** Bitmap variant for callers that render a [Bitmap] directly. Blocking. */
    fun resolveBitmap(context: Context, song: SongItem?): Bitmap? {
        return when (val model = resolve(context, song)) {
            null -> null
            is ByteArray -> runCatching { BitmapFactory.decodeByteArray(model, 0, model.size) }.getOrNull()
            else -> runCatching {
                com.bumptech.glide.Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(model)
                    .override(256)
                    .submit()
                    .get()
            }.getOrNull()
        }
    }

    private fun embeddedPicture(context: Context, song: SongItem): ByteArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching { song.getEmbeddedPicture(context) }.getOrNull()
    }

    /**
     * MediaStore album art, but only when the provider actually has a file for
     * it: the album art URI is routinely registered with no picture behind it,
     * and serving a dead URI would hide the online fallback.
     */
    private fun mediaStoreAlbumArt(context: Context, song: SongItem): Uri? {
        if (song.albumId <= 0) return null
        val uri = "content://media/external/audio/albumart/${song.albumId}".toUri()
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { uri }
        }.getOrNull()
    }
}

/**
 * Remembers the artwork model for [song], re-resolving when the online lookup
 * lands. [resolvedOnlineUrl] is the observable value the ViewModel publishes:
 * `SongItem` equality is id-only, so re-assigning a song copy with artwork to a
 * StateFlow is conflated and cannot wake the UI on its own.
 */
@Composable
fun rememberSongArtworkModel(song: SongItem?, resolvedOnlineUrl: String? = null): Any? {
    val context = LocalContext.current.applicationContext
    val onlineUrl = resolvedOnlineUrl ?: song?.artworkUrl
    val state = produceState<Any?>(
        initialValue = onlineUrl?.toUri(),
        key1 = song?.id,
        key2 = onlineUrl
    ) {
        value = withContext(Dispatchers.IO) {
            if (song == null) null else SongArtwork.resolve(context, song, onlineUrl)
        }
    }
    return state.value
}

/** Album artwork for any row that shows a song, with the shared icon fallback. */
@Composable
fun SongArtworkImage(
    song: SongItem?,
    resolvedOnlineUrl: String? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
    fallbackRes: Int = R.drawable.ic_music_note
) {
    val model = rememberSongArtworkModel(song, resolvedOnlineUrl)
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(model ?: fallbackRes)
            .crossfade(true)
            .placeholder(fallbackRes)
            .error(fallbackRes)
            .fallback(fallbackRes)
            .build(),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}
