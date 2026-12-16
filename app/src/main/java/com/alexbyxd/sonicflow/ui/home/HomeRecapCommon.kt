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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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

@Composable
internal fun animatedBarFraction(
    target: Float,
    delayMillis: Int,
    reducedMotion: Boolean,
    key: Any?
): Float {
    var started by remember(key, reducedMotion) { mutableStateOf(reducedMotion) }
    LaunchedEffect(key, reducedMotion) {
        if (reducedMotion) {
            started = true
        } else {
            started = false
            delay(delayMillis.toLong())
            started = true
        }
    }
    val value by animateFloatAsState(
        targetValue = if (started) target else 0.06f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 900,
            easing = FastOutSlowInEasing
        ),
        label = "recapBarValue"
    )
    return if (reducedMotion) target else value
}

internal fun recentSongItem(song: RecapRecentSong): SongItem? {
    val mediaId = song.songId.toLongOrNull() ?: return null
    return SongItem(
        mediaId,
        song.title,
        song.artist,
        -1L,
        song.thumbnailUrl,
        0L,
        System.currentTimeMillis() / 1000
    )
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
 * Resolves a pill/check/badge background that keeps white text at WCAG AA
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
