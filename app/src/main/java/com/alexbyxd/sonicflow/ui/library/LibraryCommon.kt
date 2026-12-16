@file:Suppress("NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS",
    "TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS"
)

package com.alexbyxd.sonicflow.ui.library

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.viewmodel.CatalogSong
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class SortOrder {
    A_Z,
    DATE_ADDED,
    ARTIST,
    DURATION
}

internal enum class LibraryTab(val labelRes: Int) {
    PLAYLISTS(R.string.library_tab_playlists),
    ALBUMS(R.string.library_tab_albums),
    DEVICE_FILES(R.string.library_tab_files)
}

internal fun SongItem.toCatalogSong(): CatalogSong = CatalogSong(
    id = id,
    title = title,
    artist = artist,
    albumId = albumId,
    durationMs = duration,
    dateAdded = dateAdded
)

@Composable
internal fun LibraryBackgroundCover(song: SongItem, artworkUrl: String?) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp)
                .offset(y = (-70).dp)
                .graphicsLayer {
                    alpha = 0.26f
                    rotationZ = -7f
                    scaleX = 1.12f
                    scaleY = 1.12f
                }
                .clip(RoundedCornerShape(44.dp))
        ) {
            SongArtworkImage(
                song = song,
                resolvedOnlineUrl = artworkUrl,
                modifier = Modifier.fillMaxSize(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                decodeSizeDp = 420,
                crossfade = false
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to colors.background.copy(alpha = 0.34f),
                        0.38f to colors.background.copy(alpha = 0.72f),
                        0.72f to colors.background,
                        1f to colors.background
                    )
                )
        )
    }
}

// Background scanner helper
@RequiresApi(Build.VERSION_CODES.Q)
internal suspend fun scanLocalFiles(context: Context, viewModel: PlayerSharedViewModel) {
    withContext(Dispatchers.IO) {
        val songs = ArrayList<SongItem>()
        try {
            val proj = arrayOf(
                android.provider.MediaStore.Audio.Media._ID,
                android.provider.MediaStore.Audio.Media.TITLE,
                android.provider.MediaStore.Audio.Media.ARTIST,
                android.provider.MediaStore.Audio.Media.ALBUM_ID,
                android.provider.MediaStore.Audio.Media.DATA,
                android.provider.MediaStore.Audio.Media.DURATION,
                android.provider.MediaStore.Audio.Media.DATE_ADDED
            )
            val prefs = context.getSharedPreferences("AppSettings", Context.MODE_PRIVATE)
            val hiddenFolders = (prefs.getString("hidden_folders", "") ?: "").split("||").filter { it.isNotEmpty() }
            val ignoreShort = prefs.getBoolean("ignore_short_audio", false)
            val minDurationMs = if (ignoreShort) prefs.getFloat("ignore_short_audio_duration", 30f).toLong() * 1000L else 0L

            context.contentResolver.query(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                proj,
                "${android.provider.MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${android.provider.MediaStore.Audio.Media.TITLE} ASC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ALBUM_ID)
                val dataCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DATA)
                val durCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DURATION)
                val dateCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DATE_ADDED)
                while (c.moveToNext()) {
                    val path = c.getString(dataCol)
                    if (path != null && hiddenFolders.any { path.startsWith(it) }) {
                        continue
                    }
                    val duration = c.getLong(durCol)
                    if (ignoreShort && duration < minDurationMs) {
                        continue
                    }

                    songs.add(
                        SongItem(
                            c.getLong(idCol),
                            c.getString(titleCol),
                            c.getString(artistCol),
                            c.getLong(albumCol),
                            c.getString(dataCol),
                            c.getLong(durCol),
                            c.getLong(dateCol)
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        withContext(Dispatchers.Main) {
            viewModel.setLocalSongs(songs)
        }
    }
}

internal fun getActivityFromContext(context: Context): Activity? {
    var ctx = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/** Blends two theme colours channel-wise, like CSS `color-mix`. */
internal fun blendColors(from: Color, to: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * t,
        green = from.green + (to.green - from.green) * t,
        blue = from.blue + (to.blue - from.blue) * t,
        alpha = from.alpha + (to.alpha - from.alpha) * t
    )
}

/**
 * Resolves a pill/selected-tab background that keeps white text at WCAG AA
 * (4.5:1) for any cover palette. Candidates are tried in this order:
 * 1. `blendColors(accent, background, 0.38f)` (38% accent over the background).
 * 2. If contrast with white is still below 4.5:1, blend 55%..100% of the
 *    accent into `scrim` in 0.05 steps and take the first passing candidate.
 * 3. If none pass, darken the opaque scrim toward black until white text
 *    reaches 4.5:1.
 */
internal fun accentForWhiteText(accent: Color, background: Color, scrim: Color): Color {
    val opaqueBackground = background.compositeOver(Color.Black)
    fun contrastWithWhite(color: Color): Float {
        val opaqueColor = color.compositeOver(opaqueBackground)
        return 1.05f / (opaqueColor.luminance() + 0.05f)
    }
    val initial = blendColors(accent, background, 0.38f)
    if (contrastWithWhite(initial) >= 4.5f) return initial
    var step = 0.55f
    while (step <= 1f) {
        val candidate = blendColors(accent, scrim, step)
        if (contrastWithWhite(candidate) >= 4.5f) return candidate
        step += 0.05f
    }
    val opaqueScrim = scrim.compositeOver(opaqueBackground)
    var darken = 0.05f
    var fallback = opaqueScrim
    while (contrastWithWhite(fallback) < 4.5f) {
        fallback = if (darken >= 1f) {
            Color.Black
        } else {
            blendColors(opaqueScrim, Color.Black, darken)
        }
        darken += 0.05f
    }
    return fallback
}

internal fun formatArtistAlbum(artist: String, albumName: String?): String {
    val cleanArtist = artist.trim()
    val cleanAlbum = albumName?.trim().orEmpty()
    return when {
        cleanArtist.isEmpty() -> cleanAlbum
        cleanAlbum.isEmpty() -> cleanArtist
        else -> "$cleanArtist · $cleanAlbum"
    }
}
