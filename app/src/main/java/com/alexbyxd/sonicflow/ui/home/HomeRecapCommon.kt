package com.alexbyxd.sonicflow.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.viewmodel.RecapRecentSong
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun RecapCard(
    index: Int,
    reducedMotion: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var visible by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(reducedMotion, index) {
        if (reducedMotion) {
            visible = true
        } else {
            delay((index * 55L))
            visible = true
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "recapCardAlpha"
    )
    val shift by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "recapCardShift"
    )
    val offsetPx = with(LocalDensity.current) { 18.dp.toPx() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 7.dp)
            .graphicsLayer {
                this.alpha = alpha
                translationY = shift * offsetPx
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surfaceContainer)
                .padding(18.dp),
            content = content
        )
    }
}

@Composable
internal fun RecapCardTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 14.dp)
    )
}

@Composable
internal fun CountUpText(
    target: Int,
    reducedMotion: Boolean,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier
) {
    val animated = remember { Animatable(if (reducedMotion) target.toFloat() else 0f) }
    LaunchedEffect(target, reducedMotion) {
        if (reducedMotion) {
            animated.snapTo(target.toFloat())
        } else {
            animated.snapTo(0f)
            animated.animateTo(
                targetValue = target.toFloat(),
                animationSpec = tween(780, easing = FastOutSlowInEasing)
            )
        }
    }
    val display = if (reducedMotion) target else animated.value.roundToInt()
    Text(
        text = display.toString(),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight
    )
}

/**
 * Baseline fraction of a bar before it rises, kept non-zero by design so an
 * empty hour or day still shows a small visible stub instead of collapsing.
 */
private const val STARTING_BAR_FRACTION = 0.06f

/** Rise time of a bar from [STARTING_BAR_FRACTION] to its target fraction. */
private const val BAR_RISE_DURATION_MS = 900

@Composable
internal fun animatedBarFraction(
    target: Float,
    delayMillis: Int,
    reducedMotion: Boolean,
    key: Any?
): Float {
    // Reduced motion starts already risen; otherwise `remember` starts at false and
    // the only state change is the post-delay `started = true` below.
    var started by remember(key, reducedMotion) { mutableStateOf(reducedMotion) }
    LaunchedEffect(key, reducedMotion) {
        if (!reducedMotion) {
            delay(delayMillis.toLong())
            started = true
        }
    }
    val value by animateFloatAsState(
        targetValue = if (started) target else STARTING_BAR_FRACTION,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else BAR_RISE_DURATION_MS,
            easing = FastOutSlowInEasing
        ),
        label = "recapBarValue"
    )
    return if (reducedMotion) target else value
}

/** Media id sentinel for an artwork carrier that does not represent a playable row. */
internal const val NO_MEDIA_ID = -1L

/** Album id sentinel for an artwork carrier whose cover is not keyed by an album. */
internal const val NO_ALBUM_ID = -1L

/** Duration sentinel for an artwork carrier, which is never played. */
internal const val NO_DURATION = 0L

/** Deterministic dateAdded for an artwork carrier: never the wall clock, never read. */
private const val ARTWORK_DATE_ADDED = 0L

/**
 * Builds the [SongItem] that exists ONLY to feed the artwork path
 * (`SongArtworkImage` / `SongArtwork`).
 *
 * The artwork consumer reads exactly: `id` (cache key), `path` (the local
 * thumbnail path the bitmap is decoded from) and `artworkUrl` (the online cover
 * fallback); `albumId` selects MediaStore album art when positive. Everything
 * else is an explicit sentinel or deterministic value, because a recap card
 * never plays or persists this item: [NO_MEDIA_ID]/[NO_ALBUM_ID]/[NO_DURATION]
 * as needed and [ARTWORK_DATE_ADDED], never the wall clock.
 */
internal fun artworkSongItem(
    mediaId: Long = NO_MEDIA_ID,
    title: String,
    artist: String = "",
    albumId: Long = NO_ALBUM_ID,
    thumbnailUrl: String? = null,
    artworkUrl: String? = null
): SongItem = SongItem(
    id = mediaId,
    rawTitle = title,
    rawArtist = artist,
    albumId = albumId,
    path = thumbnailUrl,
    duration = NO_DURATION,
    dateAdded = ARTWORK_DATE_ADDED
).apply {
    this.artworkUrl = artworkUrl
}

internal fun recentSongItem(song: RecapRecentSong): SongItem? {
    val mediaId = song.songId.toLongOrNull() ?: return null
    return artworkSongItem(
        mediaId = mediaId,
        title = song.title,
        artist = song.artist,
        thumbnailUrl = song.thumbnailUrl
    )
}
