package com.alexbyxd.sonicflow.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.accentForWhiteText
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.ui.artworkInitial
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import com.alexbyxd.sonicflow.viewmodel.RecapAlbumStat
import com.alexbyxd.sonicflow.viewmodel.RecapNewArtist
import com.alexbyxd.sonicflow.viewmodel.RecapPeriod
import com.alexbyxd.sonicflow.viewmodel.RecapRecentSong
import com.alexbyxd.sonicflow.viewmodel.RecapRelativeTime
import com.alexbyxd.sonicflow.viewmodel.RecapTrackStat

@Composable
internal fun TopAlbumsCard(
    albums: List<RecapAlbumStat>,
    reducedMotion: Boolean,
    cardIndex: Int
) {
    val colors = MaterialTheme.colorScheme
    RecapCard(cardIndex, reducedMotion) {
        RecapCardTitle(stringResource(R.string.recap_top_albums_title))
        // Named albums are filtered before the cap so a null name never shortens the row.
        val namedAlbums = albums
            .mapNotNull { album -> album.name?.let { name -> album to name } }
            .take(10)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            namedAlbums.forEach { (album, albumName) ->
                Column(modifier = Modifier.width(104.dp)) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceContainerHigh)
                    ) {
                        val albumSong = remember(album.albumId, albumName, album.thumbnailUrl) {
                            artworkSongItem(
                                title = albumName,
                                albumId = album.albumId,
                                artworkUrl = album.thumbnailUrl?.takeIf { it.startsWith("http") }
                            )
                        }
                        SongArtworkImage(
                            song = albumSong,
                            modifier = Modifier.fillMaxSize(),
                            contentDescription = stringResource(R.string.recap_cover_art),
                            decodeSizeDp = 160
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = albumName,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = pluralStringResource(
                            R.plurals.recap_play_count,
                            album.playCount,
                            album.playCount
                        ),
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun LoopOnceCard(
    data: PlayerSharedViewModel.ListeningRecap,
    reducedMotion: Boolean,
    cardIndex: Int
) {
    RecapCard(cardIndex, reducedMotion) {
        RecapCardTitle(stringResource(R.string.recap_loop_card_title))
        val maxCount = maxOf(
            data.loopSongs.maxOfOrNull { it.playCount } ?: 1,
            data.onceSongs.maxOfOrNull { it.playCount } ?: 1,
            1
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LoopColumn(
                title = stringResource(R.string.recap_loop_title),
                songs = data.loopSongs.take(3),
                maxCount = maxCount,
                accent = true,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
            LoopColumn(
                title = stringResource(R.string.recap_once_title),
                songs = data.onceSongs.take(3),
                maxCount = maxCount,
                accent = false,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LoopColumn(
    title: String,
    songs: List<RecapTrackStat>,
    maxCount: Int,
    accent: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceContainerHigh)
            .padding(13.dp)
    ) {
        Text(
            text = title.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.3.sp,
            color = colors.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (songs.isEmpty()) {
            Text(
                text = stringResource(R.string.recap_no_period_data),
                fontSize = 11.sp,
                color = colors.onSurfaceVariant
            )
        } else {
            songs.forEachIndexed { index, song ->
                if (index > 0) Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = song.title,
                        modifier = Modifier.weight(1f),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    LoopCountLabel(
                        playCount = song.playCount,
                        accent = accent,
                        reducedMotion = reducedMotion
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val target = (song.playCount.toFloat() / maxCount.coerceAtLeast(1))
                    .coerceIn(0.04f, 1f)
                val fraction = animatedBarFraction(
                    target = target,
                    delayMillis = if (reducedMotion) 0 else 200 + index * 90,
                    reducedMotion = reducedMotion,
                    key = "loop-${song.songId}-${song.playCount}-$maxCount-$accent"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.07f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                if (accent) {
                                    Brush.horizontalGradient(listOf(colors.primary, colors.tertiary))
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(
                                            colors.onSurfaceVariant.copy(alpha = 0.7f),
                                            colors.onSurfaceVariant.copy(alpha = 0.35f)
                                        )
                                    )
                                }
                            )
                    )
                }
            }
        }
    }
}

/** Single count format for a loop column entry. */
private fun playCountLabel(playCount: Int): String = "${playCount}×"

/**
 * Count label for a [LoopColumn] entry. It always derives from the song's own
 * [playCount], never from the column's visual accent, so the label and the bar
 * width below cannot disagree. A single play renders the static "1×" badge;
 * repeated plays use the animated counter. [accent] only picks the styling.
 */
@Composable
private fun LoopCountLabel(
    playCount: Int,
    accent: Boolean,
    reducedMotion: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val color = if (accent) colors.primary else colors.onSurfaceVariant
    val fontWeight = if (accent) FontWeight.ExtraBold else FontWeight.Bold
    if (playCount <= 1) {
        Text(
            text = playCountLabel(playCount),
            fontSize = 12.sp,
            fontWeight = fontWeight,
            color = color
        )
    } else {
        CountUpText(
            target = playCount,
            reducedMotion = reducedMotion,
            color = color,
            fontSize = 12.sp,
            fontWeight = fontWeight
        )
    }
}

@Composable
internal fun NewArtistsCard(
    data: PlayerSharedViewModel.ListeningRecap,
    period: RecapPeriod,
    reducedMotion: Boolean,
    cardIndex: Int
) {
    val colors = MaterialTheme.colorScheme
    RecapCard(cardIndex, reducedMotion) {
        val titleRes = when (period) {
            RecapPeriod.TODAY -> R.string.recap_new_artists_today
            RecapPeriod.WEEK -> R.string.recap_new_artists_week
            RecapPeriod.MONTH -> R.string.recap_new_artists_month
        }
        RecapCardTitle(stringResource(titleRes))
        if (data.newArtists.isEmpty()) {
            Text(
                text = stringResource(R.string.recap_new_artist_empty),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                data.newArtists.take(5).forEach { artist ->
                    NewArtistRow(artist = artist, reducedMotion = reducedMotion)
                }
            }
        }
    }
}

@Composable
private fun NewArtistRow(artist: RecapNewArtist, reducedMotion: Boolean) {
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val angle = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "recapNewArtistRing")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                tween(7000, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "recapNewArtistAngle"
        )
        value
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = angle }
            ) {
                val stroke = 3.dp.toPx()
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
                    .size(29.dp)
                    .clip(CircleShape)
                    .background(darkAccent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = artworkInitial(artist.artist),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.width(11.dp))
        Text(
            text = artist.artist,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(darkAccent)
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = stringResource(R.string.recap_new_badge).uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = relativeTimeLabel(artist.relativeTime, artist.daysAgo),
            fontSize = 11.sp,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun relativeTimeLabel(relativeTime: RecapRelativeTime, daysAgo: Int): String =
    when (relativeTime) {
        RecapRelativeTime.TODAY -> stringResource(R.string.recap_time_today)
        RecapRelativeTime.YESTERDAY -> stringResource(R.string.recap_time_yesterday)
        RecapRelativeTime.DAYS_AGO -> stringResource(R.string.recap_time_days_ago, daysAgo)
    }

@Composable
internal fun ListenAgainCard(
    data: PlayerSharedViewModel.ListeningRecap,
    currentSong: SongItem?,
    reducedMotion: Boolean,
    cardIndex: Int,
    onPlay: (RecapRecentSong) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    RecapCard(cardIndex, reducedMotion) {
        RecapCardTitle(stringResource(R.string.recap_listen_again_title))
        if (data.recentSongs.isEmpty()) {
            Text(
                text = stringResource(R.string.recap_no_period_data),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                data.recentSongs.take(5).forEach { song ->
                    val isPlaying = currentSong?.id?.toString() == song.songId
                    val playActionLabel = stringResource(R.string.recap_play_song, song.title)
                    // The whole row is the single click target; the play badge is decorative.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isPlaying) colors.surfaceContainerHigh.copy(alpha = 0.7f)
                                else Color.Transparent
                            )
                            .clickable(onClickLabel = playActionLabel) { onPlay(song) }
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.surfaceContainerHigh)
                        ) {
                            SongArtworkImage(
                                song = remember(song.songId, song.thumbnailUrl) {
                                    recentSongItem(song)
                                },
                                modifier = Modifier.fillMaxSize(),
                                contentDescription = stringResource(R.string.recap_cover_art),
                                decodeSizeDp = 96
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${song.artist} · ${
                                    relativeTimeLabel(song.relativeTime, song.daysAgo)
                                }",
                                fontSize = 11.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (isPlaying) darkAccent else colors.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (isPlaying) Color.White else colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
