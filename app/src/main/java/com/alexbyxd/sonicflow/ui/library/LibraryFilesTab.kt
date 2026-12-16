package com.alexbyxd.sonicflow.ui.library

import android.content.Context
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.accentForWhiteText
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.ui.blendColors
import com.alexbyxd.sonicflow.viewmodel.LibraryCatalog
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * One row of the device-files catalogue (S19): headers and songs share the
 * list, each with a stable key, and a song already carries the position the
 * shapes need instead of re-scanning the whole list per row.
 */
private sealed interface LibraryFileListRow {
    val key: String

    data class Header(val title: String) : LibraryFileListRow {
        override val key: String = "header:$title"
    }

    data class Song(
        val song: SongItem,
        val localIndex: Int
    ) : LibraryFileListRow {
        override val key: String = "song:${song.id}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeviceFilesTabContent(
    context: Context,
    viewModel: PlayerSharedViewModel,
    localSongs: List<SongItem>,
    albumNames: Map<Long, String>,
    sortOrder: SortOrder,
    onSortOrderChange: (SortOrder) -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    currentSong: SongItem?,
    playbackIsPlaying: Boolean,
    artworkUrls: Map<Long, String>,
    reducedMotion: Boolean,
    onSongLongClick: (SongItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()

    // Explicit clock: while DATE_ADDED grouping is shown, tick once a minute so
    // headers refresh across day boundaries while the screen stays composed
    // (T8 / S9 C4 R3-002).
    val nowSeconds by produceState(
        initialValue = System.currentTimeMillis() / 1000L,
        key1 = sortOrder
    ) {
        if (sortOrder != SortOrder.DATE_ADDED) return@produceState
        // Refresh right away when the producer (re)starts for DATE_ADDED so
        // headers are never stale after switching back, then tick each minute.
        value = System.currentTimeMillis() / 1000L
        while (true) {
            delay(60_000L)
            value = System.currentTimeMillis() / 1000L
        }
    }

    val sortedAndGrouped = remember(localSongs, sortOrder, context, nowSeconds) {
        if (localSongs.isEmpty()) return@remember emptyList()

        val sorted = when (sortOrder) {
            SortOrder.A_Z -> localSongs.sortedWith(compareBy { it.title.lowercase() })
            SortOrder.DATE_ADDED -> localSongs.sortedWith(compareByDescending { it.dateAdded })
            SortOrder.ARTIST -> localSongs.sortedWith(compareBy { it.artist.lowercase() })
            SortOrder.DURATION -> localSongs.sortedWith(compareByDescending { it.duration })
        }

        val groups = LinkedHashMap<String, MutableList<SongItem>>()
        when (sortOrder) {
            SortOrder.A_Z -> {
                for (song in sorted) {
                    val header = if (song.title.isEmpty()) "#" else {
                        val char = song.title.uppercase().first()
                        if (char.isLetter()) char.toString() else "#"
                    }
                    groups.getOrPut(header) { mutableListOf() }.add(song)
                }
            }

            SortOrder.DATE_ADDED -> {
                for (song in sorted) {
                    val header = when (dateAddedBucket(song.dateAdded, nowSeconds)) {
                        DateAddedBucket.TODAY -> context.getString(R.string.library_group_today)
                        DateAddedBucket.YESTERDAY -> context.getString(R.string.library_group_yesterday)
                        DateAddedBucket.THIS_WEEK -> context.getString(R.string.library_group_this_week)
                        DateAddedBucket.THIS_MONTH -> context.getString(R.string.library_group_this_month)
                        DateAddedBucket.THIS_YEAR -> context.getString(R.string.library_group_this_year)
                        DateAddedBucket.OLDER -> context.getString(R.string.library_group_older)
                    }
                    groups.getOrPut(header) { mutableListOf() }.add(song)
                }
            }

            SortOrder.ARTIST -> {
                for (song in sorted) {
                    val header = song.artist.ifBlank { context.getString(R.string.artist_unknown) }
                    groups.getOrPut(header) { mutableListOf() }.add(song)
                }
            }

            SortOrder.DURATION -> {
                for (song in sorted) {
                    val min = song.duration / 60000
                    val header = when {
                        min < 2 -> context.getString(R.string.library_duration_under_2)
                        min < 4 -> context.getString(R.string.library_duration_2_4)
                        min < 6 -> context.getString(R.string.library_duration_4_6)
                        min < 10 -> context.getString(R.string.library_duration_6_10)
                        else -> context.getString(R.string.library_duration_over_10)
                    }
                    groups.getOrPut(header) { mutableListOf() }.add(song)
                }
            }
        }

        val rows = mutableListOf<LibraryFileListRow>()
        for ((header, groupSongs) in groups) {
            rows.add(LibraryFileListRow.Header(header))
            groupSongs.forEachIndexed { localIndex, song ->
                rows.add(LibraryFileListRow.Song(song, localIndex))
            }
        }
        rows
    }

    val playbackQueue = remember(sortedAndGrouped) {
        sortedAndGrouped.filterIsInstance<LibraryFileListRow.Song>().map { it.song }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.library_tab_device_files).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.3.sp,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.playlist_song_count,
                        localSongs.size,
                        localSongs.size
                    ),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SortPillRow(
                    selected = sortOrder,
                    onSelect = onSortOrderChange
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (sortedAndGrouped.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.library_scan_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 160.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = sortedAndGrouped,
                        key = { it.key },
                        contentType = { row ->
                            when (row) {
                                is LibraryFileListRow.Header -> "header"
                                is LibraryFileListRow.Song -> "song"
                            }
                        }
                    ) { row ->
                        if (row is LibraryFileListRow.Header) {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp)
                            )
                        } else if (row is LibraryFileListRow.Song) {
                            val item = row.song
                            val isPlaying = currentSong?.id == item.id && playbackIsPlaying
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { dismissValue ->
                                    when (dismissValue) {
                                        SwipeToDismissBoxValue.StartToEnd -> {
                                            viewModel.addToQueueNext(item)
                                            scope.launch {
                                                com.alexbyxd.sonicflow.ui.SnackbarController.showMessage(
                                                    context.getString(R.string.snackbar_playing_next, item.title)
                                                )
                                            }
                                            false
                                        }

                                        SwipeToDismissBoxValue.EndToStart -> {
                                            viewModel.addToQueue(item)
                                            scope.launch {
                                                com.alexbyxd.sonicflow.ui.SnackbarController.showMessage(
                                                    context.getString(R.string.snackbar_added_to_queue, item.title)
                                                )
                                            }
                                            false
                                        }

                                        else -> false
                                    }
                                }
                            )

                            SwipeToDismissBox(
                                state = dismissState,
                                backgroundContent = {
                                    val color = when (dismissState.dismissDirection) {
                                        SwipeToDismissBoxValue.StartToEnd -> colors.primaryContainer
                                        SwipeToDismissBoxValue.EndToStart -> colors.secondaryContainer
                                        else -> Color.Transparent
                                    }
                                    val icon = when (dismissState.dismissDirection) {
                                        SwipeToDismissBoxValue.StartToEnd -> Icons.Default.SkipNext
                                        SwipeToDismissBoxValue.EndToStart -> Icons.AutoMirrored.Filled.QueueMusic
                                        else -> null
                                    }
                                    val alignment = when (dismissState.dismissDirection) {
                                        SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                                        SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                                        else -> Alignment.Center
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(
                                                color.copy(
                                                    alpha = dismissState.progress.coerceIn(0f, 1f)
                                                )
                                            ),
                                        contentAlignment = alignment
                                    ) {
                                        if (icon != null) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .padding(horizontal = 24.dp)
                                                    .graphicsLayer {
                                                        val p = dismissState.progress
                                                        scaleX = (p * 1.2f).coerceIn(0.6f, 1.1f)
                                                        scaleY = (p * 1.2f).coerceIn(0.6f, 1.1f)
                                                        alpha = p.coerceIn(0.3f, 1.0f)
                                                    },
                                                tint = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                                                    colors.onPrimaryContainer
                                                } else {
                                                    colors.onSecondaryContainer
                                                }
                                            )
                                        }
                                    }
                                },
                                content = {
                                    val playFromQueue = {
                                        viewModel.setSongList(playbackQueue)
                                        viewModel.playSong(item)
                                    }
                                    LibrarySongRow(
                                        song = item,
                                        rank = row.localIndex + 1,
                                        albumName = albumNames[item.albumId],
                                        artworkUrl = artworkUrls[item.id],
                                        isPlaying = isPlaying,
                                        reducedMotion = reducedMotion,
                                        onClick = playFromQueue,
                                        onLongClick = { onSongLongClick(item) },
                                        onPlay = playFromQueue
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortPillRow(
    selected: SortOrder,
    onSelect: (SortOrder) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val darkAccent2 = accentForWhiteText(colors.tertiary, colors.background, colors.scrim)
    SortOrder.entries.forEach { order ->
        val isSelected = order == selected
        val labelRes = when (order) {
            SortOrder.A_Z -> R.string.sort_a_z
            SortOrder.DATE_ADDED -> R.string.sort_date_added
            SortOrder.ARTIST -> R.string.sort_artist
            SortOrder.DURATION -> R.string.sort_duration
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (isSelected) {
                        Brush.horizontalGradient(listOf(darkAccent, darkAccent2))
                    } else {
                        Brush.horizontalGradient(
                            listOf(
                                colors.surfaceContainerHigh.copy(alpha = 0.88f),
                                colors.surfaceContainerHigh.copy(alpha = 0.88f)
                            )
                        )
                    }
                )
                .clickable { onSelect(order) }
                .padding(horizontal = 13.dp, vertical = 7.dp)
        ) {
            Text(
                text = stringResource(labelRes),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else colors.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibrarySongRow(
    song: SongItem,
    rank: Int,
    albumName: String?,
    artworkUrl: String?,
    isPlaying: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val haloAlpha = when {
        !isPlaying -> 0f
        reducedMotion -> 0.30f
        else -> {
            val transition = rememberInfiniteTransition(label = "librarySongHalo")
            val value by transition.animateFloat(
                initialValue = 0.18f,
                targetValue = 0.50f,
                animationSpec = infiniteRepeatable(
                    tween(1500, easing = FastOutSlowInEasing),
                    RepeatMode.Reverse
                ),
                label = "librarySongHaloAlpha"
            )
            value
        }
    }
    val background = if (isPlaying) {
        Brush.verticalGradient(
            listOf(
                blendColors(colors.surfaceContainer, colors.primary, 0.20f),
                blendColors(colors.surfaceContainer, colors.primary, 0.08f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                colors.surfaceContainer.copy(alpha = 0.78f),
                colors.surfaceContainer.copy(alpha = 0.42f)
            )
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 6.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(22.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isPlaying) {
                AnimatedEqualizer(
                    reducedMotion = reducedMotion,
                    tint = colors.primary,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Text(
                    text = rank.toString().padStart(2, '0'),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(
                    if (isPlaying) colors.primary.copy(alpha = haloAlpha)
                    else Color.Transparent
                )
                .padding(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(15.dp))
                    .background(colors.surfaceContainerHigh)
            ) {
                SongArtworkImage(
                    song = song,
                    resolvedOnlineUrl = artworkUrl,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = stringResource(R.string.album_art),
                    contentScale = ContentScale.Crop,
                    decodeSizeDp = 64,
                    crossfade = false
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 13.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (isPlaying) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = formatArtistAlbum(song.artist, albumName),
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = LibraryCatalog.formatDurationMs(song.duration),
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (isPlaying) darkAccent else colors.surfaceContainerHigh)
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = stringResource(R.string.recap_play_song, song.title),
                tint = if (isPlaying) Color.White else colors.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun AnimatedEqualizer(
    reducedMotion: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val phase = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "libraryEq")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                tween(1000, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "libraryEqPhase"
        )
        value
    }
    Canvas(modifier = modifier) {
        val gap = size.width * 0.14f
        val barWidth = ((size.width - gap * 2f) / 3f).coerceAtLeast(1f)
        val baseFractions = floatArrayOf(0.60f, 1.00f, 0.45f)
        for (i in 0..2) {
            val fraction = if (reducedMotion) {
                baseFractions[i]
            } else {
                0.35f + 0.65f * ((sin(phase + i * 1.6f) + 1f) / 2f)
            }
            val h = size.height * fraction.coerceIn(0.25f, 1f)
            drawRoundRect(
                color = tint,
                topLeft = Offset(i * (barWidth + gap), size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
