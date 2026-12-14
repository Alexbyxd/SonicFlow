package com.alexbyxd.sonicflow.ui.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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

    /** Songs whose resolved model the lists keep in memory (S19). */
    const val MaxCachedModels = 256

    /**
     * S19: how many rows may be reading their artwork at the same time. A fast
     * scroll composes hundreds of songs in a second and each read opens the
     * file with MediaMetadataRetriever, so an unbounded fan-out saturates the
     * disk and makes every cover late; four readers keep the queue moving.
     */
    const val MaxConcurrentResolutions = 4

    private val cache = SongArtworkCache(maxEntries = MaxCachedModels)

    private val resolutionPermits = Semaphore(permits = MaxConcurrentResolutions)

    /**
     * Resolves the model to hand to an image loader (Coil/Glide): a `ByteArray`
     * for embedded pictures or a [Uri], or `null` when only the icon is left.
     *
     * Reads the embedded picture, so call it from a worker thread or through
     * [rememberSongArtworkModel], which goes through the shared cache.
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
        return if (isOnlineArtworkEnabled(context)) url.toUri() else null
    }

    /** Whether the online artwork setting is on. Cheap: SharedPreferences is in memory. */
    fun isOnlineArtworkEnabled(context: Context): Boolean =
        context.getSharedPreferences("AppSettings", Context.MODE_PRIVATE)
            .getBoolean("online_artwork_enabled", false)

    /**
     * The cache key for a row: the song, the file and album its art is read
     * from, and the online fallback the setting currently allows.
     */
    fun cacheKey(context: Context, song: SongItem, resolvedOnlineUrl: String?): SongArtworkKey =
        SongArtworkKey(
            songId = song.id,
            path = song.path,
            albumId = song.albumId,
            onlineUrl = resolvedOnlineUrl ?: song.artworkUrl,
            onlineArtworkEnabled = isOnlineArtworkEnabled(context)
        )

    /** The model already resolved for [key], or `null` when there is nothing cached. */
    fun cachedModel(key: SongArtworkKey?): Any? {
        if (key == null) return null
        return when (val cached = cache.get(key)) {
            is ArtworkCacheResult.Hit -> cached.model
            else -> null
        }
    }

    /**
     * S19: resolves [song] through the shared cache. A hit — including a
     * remembered "no artwork" — returns without touching the disk, and a row
     * that scrolls away while it waits for a reader is cancelled before it
     * starts its own read instead of piling onto a disk storm.
     */
    suspend fun resolveModel(
        context: Context,
        song: SongItem?,
        key: SongArtworkKey?,
        resolvedOnlineUrl: String? = null
    ): Any? {
        if (song == null || key == null) return null
        when (val cached = cache.get(key)) {
            is ArtworkCacheResult.Hit -> return cached.model
            ArtworkCacheResult.NoArtwork -> return null
            ArtworkCacheResult.Miss -> Unit
        }
        return withContext(Dispatchers.IO) {
            resolutionPermits.withPermit {
                // Another row for the same song may have filled it while this
                // one was queued: look again before paying for the read.
                cache.getOrResolve(key) { resolve(context, song, resolvedOnlineUrl) }
            }
        }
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
 *
 * S19: the model comes from the shared [SongArtwork] cache, so a row that
 * scrolls back into the viewport shows its cover immediately instead of
 * flashing the placeholder while it reads the file again.
 */
@Composable
fun rememberSongArtworkModel(song: SongItem?, resolvedOnlineUrl: String? = null): Any? {
    val context = LocalContext.current.applicationContext
    val onlineUrl = resolvedOnlineUrl ?: song?.artworkUrl
    val key = remember(song?.id, song?.path, song?.albumId, onlineUrl) {
        song?.let { SongArtwork.cacheKey(context, it, onlineUrl) }
    }
    // Cache probe straight into the initial state: a hit renders on the first
    // frame, with no I/O and no placeholder flicker.
    var model by remember(key) { mutableStateOf(SongArtwork.cachedModel(key)) }
    LaunchedEffect(key) {
        if (key != null) {
            model = SongArtwork.resolveModel(context, song, key, onlineUrl)
        }
    }
    return model
}

/**
 * Album artwork for any row that shows a song, with the shared icon fallback.
 *
 * [decodeSizeDp] bounds the decoded bitmap: a list thumbnail no longer decodes
 * a full-size cover per row. [crossfade] is off in song lists (S19), where the
 * fade only delays each cover behind a blank frame during a scroll.
 */
@Composable
fun SongArtworkImage(
    song: SongItem?,
    resolvedOnlineUrl: String? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
    fallbackRes: Int = R.drawable.ic_music_note,
    decodeSizeDp: Int = 96,
    crossfade: Boolean = true
) {
    val model = rememberSongArtworkModel(song, resolvedOnlineUrl)
    val context = LocalContext.current
    val decodeSizePx = with(LocalDensity.current) {
        decodeSizeDp.dp.roundToPx().coerceAtLeast(1)
    }
    val request = remember(context, model, fallbackRes, decodeSizePx, crossfade) {
        ImageRequest.Builder(context)
            .data(model ?: fallbackRes)
            .size(decodeSizePx)
            .crossfade(crossfade)
            .placeholder(fallbackRes)
            .error(fallbackRes)
            .fallback(fallbackRes)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}
