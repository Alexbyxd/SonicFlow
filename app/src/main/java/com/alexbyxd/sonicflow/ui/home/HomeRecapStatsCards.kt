package com.alexbyxd.sonicflow.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.accentForWhiteText
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import com.alexbyxd.sonicflow.viewmodel.RecapArtistStat
import com.alexbyxd.sonicflow.viewmodel.RecapDay
import com.alexbyxd.sonicflow.viewmodel.RecapPeriod
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
internal fun ActivityCard(
    data: PlayerSharedViewModel.ListeningRecap,
    reducedMotion: Boolean,
    cardIndex: Int
) {
    val colors = MaterialTheme.colorScheme
    RecapCard(cardIndex, reducedMotion) {
        RecapCardTitle(stringResource(R.string.recap_activity_title))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatBox(
                value = data.minutesToday,
                label = stringResource(R.string.recap_min_today),
                highlight = true,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
            StatBox(
                value = data.minutesWeek,
                label = stringResource(R.string.recap_min_week),
                highlight = false,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
            StatBox(
                value = data.minutesMonth,
                label = stringResource(R.string.recap_min_month),
                highlight = false,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        val dayLetters = stringArrayResource(R.array.recap_week_day_letters)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            data.weekDays.forEach { day ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = dayLetters.getOrElse(day.dayIndex) { "" },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    DayRing(day = day, reducedMotion = reducedMotion)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot(
                filled = true,
                text = stringResource(R.string.recap_legend_listened)
            )
            LegendDot(
                filled = false,
                text = stringResource(R.string.recap_legend_no_plays)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = pluralStringResource(
                    R.plurals.recap_streak_days,
                    data.streakDays,
                    data.streakDays
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.onSurface
            )
            Text(
                text = stringResource(R.string.recap_streak_suffix),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatBox(
    value: Long,
    label: String,
    highlight: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 11.dp, vertical = 13.dp)
    ) {
        CountUpText(
            target = value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            reducedMotion = reducedMotion,
            color = if (highlight) colors.primary else colors.onSurface,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DayRing(day: RecapDay, reducedMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val darkAccent2 = accentForWhiteText(colors.tertiary, colors.background, colors.scrim)

    when {
        day.isToday && day.hasPlays -> {
            val pulse = if (reducedMotion) {
                0f
            } else {
                val transition = rememberInfiniteTransition(label = "recapTodayRing")
                val value by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        tween(1300, easing = FastOutSlowInEasing),
                        RepeatMode.Reverse
                    ),
                    label = "recapTodayPulse"
                )
                value
            }
            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                if (!reducedMotion) {
                    // The halo grows 30 dp -> 38 dp. A layout size would be clamped by the
                    // 32 dp parent, so the growth is a draw-time scale.
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer {
                                val scale = 1f + pulse * (8f / 30f)
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.18f - pulse * 0.08f))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(darkAccent, darkAccent2))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.library_group_today),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        day.hasPlays -> {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(darkAccent, darkAccent2))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = stringResource(R.string.recap_day_listened_cd),
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        else -> {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.32f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = stringResource(R.string.recap_day_empty_cd),
                    tint = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(filled: Boolean, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (filled) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary)))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.45f), CircleShape)
            )
        }
        Text(text = text, fontSize = 10.sp, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun TopArtistCard(
    data: PlayerSharedViewModel.ListeningRecap,
    period: RecapPeriod,
    reducedMotion: Boolean,
    cardIndex: Int
) {
    val colors = MaterialTheme.colorScheme
    RecapCard(cardIndex, reducedMotion) {
        val titleRes = when (period) {
            RecapPeriod.TODAY -> R.string.recap_top_artist_today
            RecapPeriod.WEEK -> R.string.recap_top_artist_week
            RecapPeriod.MONTH -> R.string.recap_top_artist_month
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            HeroEqualizerBackground(
                modifier = Modifier.matchParentSize(),
                reducedMotion = reducedMotion
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                RecapCardTitle(stringResource(titleRes))
                val artist = data.topArtist
                if (artist == null) {
                    Text(
                        text = stringResource(R.string.recap_no_period_data),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HeroArtistArt(artist = artist, reducedMotion = reducedMotion)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = artist.artist,
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.recap_most_played_artist),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CountUpText(
                                    target = artist.playCount,
                                    reducedMotion = reducedMotion,
                                    color = colors.primary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                val playsText = pluralStringResource(
                                    R.plurals.recap_play_count_bare,
                                    artist.playCount
                                )
                                Text(
                                    text = "$playsText · ${recapDuration(artist.totalMinutes)}",
                                    fontSize = 12.sp,
                                    color = colors.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(9.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GrowthChip(artist.growthPercent)
                                NeutralChip(
                                    pluralStringResource(
                                        R.plurals.recap_distinct_songs,
                                        artist.distinctSongCount,
                                        artist.distinctSongCount
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun recapDuration(minutes: Long): String {
    val hours = minutes / 60L
    val mins = (minutes % 60L).toInt()
    return if (hours > 0L) {
        stringResource(R.string.recap_duration_hours_minutes, hours.toInt(), mins)
    } else {
        stringResource(R.string.recap_minutes_value, mins)
    }
}

@Composable
private fun HeroArtistArt(artist: RecapArtistStat, reducedMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val angle = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "recapHeroRing")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                tween(9000, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "recapHeroRingAngle"
        )
        value
    }
    Box(modifier = Modifier.size(88.dp), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = angle
                    alpha = 0.7f
                }
        ) {
            val stroke = 5.dp.toPx()
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(colors.primary, colors.tertiary, colors.primary)
                ),
                radius = (size.minDimension - stroke) / 2f,
                style = Stroke(width = stroke)
            )
        }
        Box(
            modifier = Modifier
                .size(74.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceContainerHigh)
        ) {
            SongArtworkImage(
                song = remember(artist.artist, artist.songId, artist.thumbnailUrl) {
                    artistSongItem(artist)
                },
                modifier = Modifier.fillMaxSize(),
                contentDescription = stringResource(R.string.recap_cover_art),
                decodeSizeDp = 120
            )
        }
    }
}

private fun artistSongItem(artist: RecapArtistStat): SongItem? {
    val mediaId = artist.songId?.toLongOrNull() ?: return null
    return artworkSongItem(
        mediaId = mediaId,
        title = artist.artist,
        artist = artist.artist,
        thumbnailUrl = artist.thumbnailUrl
    )
}

@Composable
private fun HeroEqualizerBackground(modifier: Modifier, reducedMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val phase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "recapHeroEq")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                tween(2600, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "recapHeroEqPhase"
        )
        value
    }
    Canvas(
        modifier = modifier.graphicsLayer { alpha = 0.16f }
    ) {
        val bars = 24
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(1f)
        for (i in 0 until bars) {
            val waveA = (sin(i * 0.9f + phase) + 1f) / 2f
            // Integer harmonics only: phase wraps 2*PI -> 0 every cycle, and a fractional
            // multiplier would make this bar jump at the wrap.
            val waveB = (sin(i * 1.7f - phase) + 1f) / 2f
            val factor = (0.24f + 0.3f * waveA + 0.24f * waveB).coerceIn(0.18f, 0.9f)
            val height = size.height * factor
            val x = i * (barWidth + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.primary, colors.tertiary.copy(alpha = 0.35f)),
                    startY = size.height - height,
                    endY = size.height
                ),
                topLeft = Offset(x, size.height - height),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun GrowthChip(growthPercent: Int) {
    val label = stringResource(
        R.string.recap_growth_vs_previous,
        abs(growthPercent)
    )
    if (growthPercent == 0) {
        NeutralChip(label)
        return
    }
    val colors = MaterialTheme.colorScheme
    val positive = growthPercent > 0
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val contentColor = if (positive) Color.White else colors.onSurface
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (positive) darkAccent else colors.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (positive) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
private fun NeutralChip(text: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface
        )
    }
}

/** Axis label anchors every six hours; the last bucket is appended so the axis ends on the data. */
private val HOUR_AXIS_LABEL_STARTS = listOf(0, 6, 12, 18)

/**
 * Hour-axis labels derived from the bucket list itself, so the labels, the per-bar
 * index and the peak index cannot silently desynchronize if the histogram shape
 * changes. For the current 24-bucket shape this renders 00/06/12/18/23.
 */
private fun hourAxisLabels(buckets: List<Int>): List<String> {
    if (buckets.isEmpty()) return emptyList()
    val indexes = (HOUR_AXIS_LABEL_STARTS.filter { it <= buckets.lastIndex } + buckets.lastIndex)
        .distinct()
    return indexes.map { String.format(Locale.getDefault(), "%02d", it) }
}

@Composable
internal fun HoursCard(
    data: PlayerSharedViewModel.ListeningRecap,
    reducedMotion: Boolean,
    cardIndex: Int
) {
    val colors = MaterialTheme.colorScheme
    RecapCard(cardIndex, reducedMotion) {
        RecapCardTitle(stringResource(R.string.recap_when_title))
        val buckets = data.hourHistogram.buckets
        val maxCount = buckets.maxOrNull() ?: 0
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                buckets.forEachIndexed { hour, count ->
                    val target = if (maxCount == 0) 0.06f else {
                        (0.06f + 0.94f * (count.toFloat() / maxCount.toFloat())).coerceIn(0.06f, 1f)
                    }
                    val fraction = animatedBarFraction(
                        target = target,
                        delayMillis = if (reducedMotion) 0 else hour * 22,
                        reducedMotion = reducedMotion,
                        key = "hour-$hour-$count-$maxCount"
                    )
                    val isPeak = data.hourHistogram.peakHour == hour && count > 0
                    val barModifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                    Box(
                        modifier = if (isPeak) {
                            barModifier.background(Brush.verticalGradient(listOf(colors.primary, colors.tertiary)))
                        } else {
                            barModifier.background(colors.surfaceContainerHigh)
                        }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            hourAxisLabels(buckets).forEach { label ->
                Text(text = label, fontSize = 10.sp, color = colors.onSurfaceVariant)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        val peakHour = data.hourHistogram.peakHour
        if (peakHour != null && data.hourHistogram.peakCount > 0) {
            val peakLabel = String.format(Locale.getDefault(), "%02d:00", peakHour)
            Text(
                text = stringResource(
                    R.string.recap_peak_hour,
                    peakLabel,
                    data.hourHistogram.peakCount
                ),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurface
            )
        } else {
            Text(
                text = stringResource(R.string.recap_no_period_data),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
