package com.alexbyxd.sonicflow.ui.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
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
     * S19: decoded, thumbnail-sized covers kept in memory. A row that scrolls
     * back into the viewport draws straight from here instead of asking Coil to
     * decode — and upload to a hardware bitmap — the same cover again.
     */
    const val MaxCachedBitmaps = 64

    /**
     * S19: how many rows may be reading their artwork at the same time. A fast
     * scroll composes hundreds of songs in a second and each read opens the
     * file with MediaMetadataRetriever, so an unbounded fan-out saturates the
     * disk and makes every cover late; four readers keep the queue moving.
     */
    const val MaxConcurrentResolutions = 4

    private val cache = SongArtworkCache<SongArtworkKey>(maxEntries = MaxCachedModels)

    private val thumbnails = SongArtworkCache<SongArtworkBitmapKey>(maxEntries = MaxCachedBitmaps)

    private val resolutionPermits = Semaphore(permits = MaxConcurrentResolutions)

    /** Decoding is bounded as well: a fast scroll must not saturate every core. */
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(MaxConcurrentResolutions)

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

    // ---------------------------------------------------------------------
    // S19 — decoded thumbnails for the song lists
    // ---------------------------------------------------------------------

    /** The key of the decoded thumbnail of [song], at [sizePx] on its longest side. */
    fun bitmapCacheKey(
        context: Context,
        song: SongItem,
        resolvedOnlineUrl: String?,
        sizePx: Int
    ): SongArtworkBitmapKey =
        SongArtworkBitmapKey(
            model = cacheKey(context, song, resolvedOnlineUrl),
            sizePx = sizePx.coerceAtLeast(1)
        )

    /**
     * What a row draws for its cover without touching the disk: the remembered
     * thumbnail, the remembered "no artwork" fallback, or a remote cover that
     * Coil has to fetch. A local cover whose thumbnail has not been decoded yet
     * falls back to the icon until [resolveVisual] delivers it.
     */
    fun cachedVisual(key: SongArtworkBitmapKey?): SongArtworkVisual {
        if (key == null) return SongArtworkVisual.Icon
        when (val cached = thumbnails.get(key)) {
            is ArtworkCacheResult.Hit ->
                (cached.model as? ImageBitmap)?.let { return SongArtworkVisual.Thumbnail(it) }
            ArtworkCacheResult.NoArtwork -> return SongArtworkVisual.Icon
            ArtworkCacheResult.Miss -> Unit
        }
        val model = cachedModel(key.model)
        return if (model != null && isRemoteModel(model)) {
            SongArtworkVisual.Remote(model)
        } else {
            SongArtworkVisual.Icon
        }
    }

    /**
     * Resolves [key] into something a row can draw. The model is read through
     * the shared cache and the thumbnail is decoded off the main thread, bounded
     * to [targetPx] so a full-size cover is never decoded for a 54 dp row.
     */
    suspend fun resolveVisual(
        context: Context,
        song: SongItem?,
        key: SongArtworkBitmapKey?,
        resolvedOnlineUrl: String? = null
    ): SongArtworkVisual {
        if (song == null || key == null) return SongArtworkVisual.Icon
        when (val cached = thumbnails.get(key)) {
            is ArtworkCacheResult.Hit ->
                (cached.model as? ImageBitmap)?.let { return SongArtworkVisual.Thumbnail(it) }
            ArtworkCacheResult.NoArtwork -> return SongArtworkVisual.Icon
            ArtworkCacheResult.Miss -> Unit
        }

        val model = resolveModel(context, song, key.model, resolvedOnlineUrl)
        if (model == null) {
            thumbnails.put(key, null)
            return SongArtworkVisual.Icon
        }
        if (isRemoteModel(model)) return SongArtworkVisual.Remote(model)

        val bitmap = decodeThumbnail(context, model, key.sizePx)
        if (bitmap == null) {
            thumbnails.put(key, null)
            return SongArtworkVisual.Icon
        }
        thumbnails.put(key, bitmap)
        return SongArtworkVisual.Thumbnail(bitmap)
    }

    /** Whether [model] only exists on a server, in which case Coil fetches it. */
    private fun isRemoteModel(model: Any): Boolean {
        val uri = model as? Uri ?: return false
        return uri.scheme == "http" || uri.scheme == "https"
    }

    private suspend fun decodeThumbnail(context: Context, model: Any, targetPx: Int): ImageBitmap? =
        withContext(decodeDispatcher) {
            runCatching {
                when (model) {
                    is ByteArray -> decodeBytes(model, targetPx)
                    is Uri -> decodeUri(context, model, targetPx)
                    else -> null
                }
            }.getOrNull()?.asImageBitmap()
        }

    private fun decodeBytes(bytes: ByteArray, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = SongArtworkDownscale.sampleSizeFor(bounds.outWidth, bounds.outHeight, targetPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
            .getOrNull() ?: return null
        return scaleToTarget(decoded, targetPx)
    }

    private fun decodeUri(context: Context, uri: Uri, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = SongArtworkDownscale.sampleSizeFor(bounds.outWidth, bounds.outHeight, targetPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        return scaleToTarget(decoded, targetPx)
    }

    /** Scales the sampled bitmap down to the thumbnail size, keeping its aspect ratio. */
    private fun scaleToTarget(bitmap: Bitmap, targetPx: Int): Bitmap {
        val size = SongArtworkDownscale.scaledSizeFor(bitmap.width, bitmap.height, targetPx)
            ?: return bitmap
        return runCatching {
            Bitmap.createScaledBitmap(bitmap, size.first, size.second, true)
        }.getOrDefault(bitmap)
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
 *
 * S19: a local cover is drawn from the shared decoded-thumbnail cache with a
 * plain `Image`, so composing a row costs a cache lookup instead of building a
 * Coil request and enqueueing it on the main thread. Only a cover that exists
 * solely on a server still goes through Coil, which is the one that has to
 * fetch it.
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
    val context = LocalContext.current
    val decodeSizePx = with(LocalDensity.current) {
        decodeSizeDp.dp.roundToPx().coerceAtLeast(1)
    }
    when (val visual = rememberSongArtworkVisual(song, resolvedOnlineUrl, decodeSizePx)) {
        is SongArtworkVisual.Thumbnail -> {
            val fade = remember { Animatable(1f) }
            if (crossfade) {
                LaunchedEffect(visual.bitmap) {
                    fade.snapTo(0f)
                    fade.animateTo(1f, tween(durationMillis = 300, easing = LinearEasing))
                }
            }
            Image(
                bitmap = visual.bitmap,
                contentDescription = contentDescription,
                modifier = if (crossfade) {
                    modifier.graphicsLayer { alpha = fade.value }
                } else {
                    modifier
                },
                contentScale = contentScale
            )
        }

        is SongArtworkVisual.Remote -> {
            val request = remember(context, visual.model, fallbackRes, decodeSizePx, crossfade) {
                ImageRequest.Builder(context)
                    .data(visual.model)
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

        SongArtworkVisual.Icon -> Image(
            painter = painterResource(fallbackRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}

/**
 * What a row draws for its cover (S19): the icon while there is nothing to
 * show, a decoded thumbnail, or a model Coil still has to fetch from a server.
 */
sealed interface SongArtworkVisual {
    data object Icon : SongArtworkVisual
    data class Thumbnail(val bitmap: ImageBitmap) : SongArtworkVisual
    data class Remote(val model: Any) : SongArtworkVisual
}

/**
 * Remembers the drawable cover of [song] for a row of the given size.
 *
 * The cache probe goes straight into the initial state, so a thumbnail that was
 * decoded before renders on the first frame with no I/O, and the decode runs in
 * a [LaunchedEffect] so a row that scrolls away cancels it.
 */
@Composable
internal fun rememberSongArtworkVisual(
    song: SongItem?,
    resolvedOnlineUrl: String? = null,
    sizePx: Int = 192
): SongArtworkVisual {
    val context = LocalContext.current.applicationContext
    val onlineUrl = resolvedOnlineUrl ?: song?.artworkUrl
    val key = remember(song?.id, song?.path, song?.albumId, onlineUrl, sizePx) {
        song?.let { SongArtwork.bitmapCacheKey(context, it, onlineUrl, sizePx) }
    }
    var visual by remember(key) { mutableStateOf(SongArtwork.cachedVisual(key)) }
    LaunchedEffect(key) {
        // A thumbnail remembered from a previous appearance needs no coroutine.
        if (visual is SongArtworkVisual.Thumbnail) return@LaunchedEffect
        val resolved = SongArtwork.resolveVisual(context, song, key, onlineUrl)
        if (resolved != visual) visual = resolved
    }
    return visual
}
