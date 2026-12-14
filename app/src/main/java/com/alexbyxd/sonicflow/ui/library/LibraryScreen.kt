@file:Suppress("NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS",
    "TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS"
)

package com.alexbyxd.sonicflow.ui.library

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.alexbyxd.sonicflow.MainActivity
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.db.PlaylistEntity
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.model.toSongItem
import com.alexbyxd.sonicflow.ui.SongActionsBottomSheet
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SortOrder {
    A_Z,
    DATE_ADDED,
    ARTIST,
    DURATION
}

private enum class LibraryTab(val labelRes: Int) {
    PLAYLISTS(R.string.library_tab_playlists),
    RECAP(R.string.library_tab_recap),
    DEVICE_FILES(R.string.library_tab_device_files)
}

/**
 * One row of the device-files catalogue (S19): headers and songs share the
 * list, each with a stable key, and a song already carries the position the
 * segmented shapes need instead of re-scanning the whole list per row.
 */
private sealed interface LibraryListRow {
    val key: String

    data class Header(val title: String) : LibraryListRow {
        override val key: String = "header:$title"
    }

    data class Song(
        val song: SongItem,
        val localIndex: Int,
        val localCount: Int
    ) : LibraryListRow {
        override val key: String = "song:${song.id}"
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: PlayerSharedViewModel,
    onEditSong: (SongItem) -> Unit = {}
) {
    val context = LocalContext.current
    val mainActivity = remember(context) { getActivityFromContext(context) as? MainActivity }
    val fragmentActivity = remember(context) { getActivityFromContext(context) as? androidx.fragment.app.FragmentActivity }
    val fragmentManager = remember(fragmentActivity) { fragmentActivity?.supportFragmentManager }

    val isPlayerExpanded by viewModel.isPlayerExpanded.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(LibraryTab.DEVICE_FILES) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(SortOrder.A_Z) }
    var isRefreshing by remember { mutableStateOf(false) }

    val localSongs by viewModel.localSongs.collectAsStateWithLifecycle(emptyList())
    val favoriteIds by viewModel.favoriteSongIds.collectAsStateWithLifecycle(emptySet())
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val artworkUrls by viewModel.artworkUrls.collectAsStateWithLifecycle()

    val localPlaylists by viewModel.localPlaylistsFlow.collectAsStateWithLifecycle(emptyList())

    // Trigger local files scan on first composition
    LaunchedEffect(Unit) {
        if (localSongs.isEmpty()) {
            scanLocalFiles(context, viewModel)
        }
    }

    val nestedScrollConnection = remember(mainActivity) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                if (mainActivity != null) {
                    if (consumed.y < -10f) {
                        mainActivity.hideBottomNavWithAnimation()
                    } else if (consumed.y > 10f) {
                        mainActivity.showBottomNavWithAnimation()
                    }
                }
                return super.onPostScroll(consumed, available, source)
            }
        }
    }

    Scaffold(
        // snackbarHost = { SnackbarHost(hostState = snackbarHostState) }, // Replaced by global SnackbarController
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Header Row (Hides in Device Files)
                AnimatedVisibility(
                    visible = activeTab != LibraryTab.DEVICE_FILES,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.tab_library),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Horizontal scroll chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LibraryTab.entries.forEach { tab ->
                    val isSelected = activeTab == tab
                    val tabLabel = stringResource(tab.labelRes)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            activeTab = tab
                        },
                        label = { Text(tabLabel, fontWeight = FontWeight.SemiBold) },
                        shape = RoundedCornerShape(8.dp),
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection)
            ) {
                when (activeTab) {
                    LibraryTab.PLAYLISTS -> PlaylistsTabContent(viewModel)
                    LibraryTab.RECAP -> RecapTabContent(nestedScrollConnection, viewModel)
                    LibraryTab.DEVICE_FILES -> {
                        // Scan Local Files helper
                        val onRefreshAction = {
                            scope.launch {
                                isRefreshing = true
                                scanLocalFiles(context, viewModel)
                                isRefreshing = false
                            }
                        }

                        val pullToRefreshState = rememberPullToRefreshState()

                        PullToRefreshBox(
                            isRefreshing = isRefreshing,
                            onRefresh = { onRefreshAction() },
                            state = pullToRefreshState,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Search Bar
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
                                    leadingIcon = { Icon(Icons.Default.Search, null) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Default.Clear, null)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    shape = CircleShape,
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    )
                                )

                                // Sorting chips
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SortOrder.entries.forEach { order ->
                                        val isSel = sortOrder == order
                                        val orderLabel = stringResource(
                                            when (order) {
                                                SortOrder.A_Z -> R.string.sort_a_z
                                                SortOrder.DATE_ADDED -> R.string.sort_date_added
                                                SortOrder.ARTIST -> R.string.sort_artist
                                                SortOrder.DURATION -> R.string.sort_duration
                                            }
                                        )
                                        FilterChip(
                                            selected = isSel,
                                            onClick = { sortOrder = order },
                                            label = {
                                                Text(
                                                    text = orderLabel,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            border = null,
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                // Filter, Sort, and Group local songs
                                val filteredSongs = remember(localSongs, searchQuery) {
                                    localSongs.filter {
                                        it.title.contains(searchQuery, ignoreCase = true) || it.artist.contains(searchQuery, ignoreCase = true)
                                    }
                                }

                                val sortedAndGrouped = remember(filteredSongs, sortOrder, context) {
                                    if (filteredSongs.isEmpty()) return@remember emptyList()

                                    val sorted = when (sortOrder) {
                                        SortOrder.A_Z -> filteredSongs.sortedWith(compareBy { it.title.lowercase() })
                                        SortOrder.DATE_ADDED -> filteredSongs.sortedWith(compareByDescending { it.dateAdded })
                                        SortOrder.ARTIST -> filteredSongs.sortedWith(compareBy { it.artist.lowercase() })
                                        SortOrder.DURATION -> filteredSongs.sortedWith(compareByDescending { it.duration })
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
                                                val diff = (System.currentTimeMillis() / 1000) - song.dateAdded
                                                val days = diff / (60 * 60 * 24)
                                                val header = when {
                                                    days < 1 -> context.getString(R.string.library_group_today)
                                                    days < 2 -> context.getString(R.string.library_group_yesterday)
                                                    days < 7 -> context.getString(R.string.library_group_this_week)
                                                    days < 30 -> context.getString(R.string.library_group_this_month)
                                                    days < 365 -> context.getString(R.string.library_group_this_year)
                                                    else -> context.getString(R.string.library_group_older)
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

                                    val rows = mutableListOf<LibraryListRow>()
                                    for ((header, groupSongs) in groups) {
                                        rows.add(LibraryListRow.Header(header))
                                        groupSongs.forEachIndexed { localIndex, song ->
                                            rows.add(LibraryListRow.Song(song, localIndex, groupSongs.size))
                                        }
                                    }
                                    rows
                                }

                                if (sortedAndGrouped.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            stringResource(
                                                if (searchQuery.isNotEmpty()) R.string.library_no_matches
                                                else R.string.library_scan_empty
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .weight(1f),
                                        contentPadding = PaddingValues(bottom = 160.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        // S19: headers and songs are two different
                                        // row shapes; telling the LazyColumn which is
                                        // which lets it keep one subcompose slot per
                                        // kind instead of rebuilding both.
                                        items(
                                            items = sortedAndGrouped,
                                            key = { it.key },
                                            contentType = { row ->
                                                when (row) {
                                                    is LibraryListRow.Header -> "header"
                                                    is LibraryListRow.Song -> "song"
                                                }
                                            }
                                        ) { row ->
                                            if (row is LibraryListRow.Header) {
                                                Text(
                                                    text = row.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                                )
                                            } else if (row is LibraryListRow.Song) {
                                                val item = row.song
                                                val isPlaying = currentSong?.id == item.id
                                                val isFav = favoriteIds.contains(item.id)

                                                val localIndex = row.localIndex
                                                val count = row.localCount

                                                // SwipeToDismissBox implementation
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
                                                            SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                                            SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.secondaryContainer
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
                                                        val topRadius = if (localIndex == 0) 24.dp else 4.dp
                                                        val bottomRadius = if (localIndex == count - 1) 24.dp else 4.dp
                                                        val backgroundShape = RoundedCornerShape(
                                                            topStart = topRadius, topEnd = topRadius,
                                                            bottomStart = bottomRadius, bottomEnd = bottomRadius
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .padding(horizontal = 8.dp, vertical = 1.dp)
                                                                .clip(backgroundShape)
                                                                .background(color.copy(alpha = dismissState.progress.coerceIn(0f, 1f))),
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
                                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                                    } else {
                                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    },
                                                    content = {
                                                        SongListItem(
                                                            song = item,
                                                            isPlaying = isPlaying,
                                                            isFavorite = isFav,
                                                            artworkUrl = artworkUrls[item.id],
                                                            localIndex = localIndex,
                                                            localCount = count,
                                                            onClick = {
                                                                // Play clicked song, set the entire filtered songs list as queue
                                                                viewModel.setSongList(filteredSongs)
                                                                viewModel.playSong(item)
                                                            },
                                                            onLongClick = {
                                                                val bs = SongActionsBottomSheet.newInstance(item)
                                                                bs.setActionListener(object : SongActionsBottomSheet.ActionListener {
                                                                    override fun onPlay(song: SongItem) {
                                                                        viewModel.playSong(song)
                                                                    }
                                                                    override fun onPlayNext(song: SongItem) {
                                                                        viewModel.addToQueueNext(song)
                                                                        scope.launch {
                                                                            com.alexbyxd.sonicflow.ui.SnackbarController.showMessage(
                                                                                context.getString(R.string.snackbar_playing_next, song.title)
                                                                            )
                                                                        }
                                                                    }
                                                                    override fun onAddToQueue(song: SongItem) {
                                                                        viewModel.addToQueue(song)
                                                                        scope.launch {
                                                                            com.alexbyxd.sonicflow.ui.SnackbarController.showMessage(
                                                                                context.getString(R.string.snackbar_added_to_queue, song.title)
                                                                            )
                                                                        }
                                                                    }
                                                                    override fun onDelete(song: SongItem) {
                                                                        try {
                                                                            val file = java.io.File(song.path)
                                                                            if (file.exists()) file.delete()
                                                                            // Rescan
                                                                            scope.launch {
                                                                                scanLocalFiles(context, viewModel)
                                                                            }
                                                                        } catch (_: Exception) {}
                                                                    }
                                                                    override fun onEdit(song: SongItem) {
                                                                        onEditSong(song)
                                                                    }
                                                                    override fun onFavorite(song: SongItem, isFav: Boolean) {
                                                                        viewModel.toggleFavorite(song.id)
                                                                    }
                                                                    override fun onShare(song: SongItem) {
                                                                        try {
                                                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                                                type = "audio/*"
                                                                                putExtra(Intent.EXTRA_STREAM, song.contentUri)
                                                                                putExtra(
                                                                                    Intent.EXTRA_TEXT,
                                                                                    context.getString(R.string.share_listen_to, song.title)
                                                                                )
                                                                            }
                                                                            context.startActivity(
                                                                                Intent.createChooser(
                                                                                    intent,
                                                                                    context.getString(R.string.library_share_song)
                                                                                )
                                                                            )
                                                                        } catch (_: Exception) {}
                                                                    }
                                                                })
                                                                fragmentManager?.let { bs.show(it, "SongActionsBottomSheet") }
                                                            }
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
                }
            }
        }
    }
}
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SongListItem(
    song: SongItem,
    isPlaying: Boolean,
    isFavorite: Boolean,
    localIndex: Int,
    localCount: Int,
    artworkUrl: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val shapes = ListItemDefaults.segmentedShapes(index = localIndex, count = localCount)
    val defaultBg = MaterialTheme.colorScheme.surfaceContainer
    val playingBg = MaterialTheme.colorScheme.primaryContainer

    val contentColor = if (isPlaying) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isPlaying) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (isPlaying) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary

    ListItem(
        onClick = onClick,
        onLongClick = onLongClick,
        shapes = shapes,
        colors = ListItemDefaults.colors(
            containerColor = if (isPlaying) playingBg else defaultBg,
            headlineColor = contentColor,
            supportingColor = subTextColor,
            leadingIconColor = accentColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp),
        leadingContent = {
            SongArtworkImage(
                song = song,
                resolvedOnlineUrl = artworkUrl,
                contentDescription = stringResource(R.string.album_art),
                modifier = Modifier
                    .size(54.dp)
                    .clip(MaterialTheme.shapes.medium),
                contentScale = ContentScale.Crop,
                decodeSizeDp = 64,
                crossfade = false
            )
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isFavorite) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = stringResource(R.string.favorite),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (isPlaying) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.now_playing),
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        content = {
            Column {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistsTabContent(viewModel: PlayerSharedViewModel) {
    val localPlaylists by viewModel.localPlaylistsFlow.collectAsStateWithLifecycle(emptyList())

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var selectedLocalPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text(stringResource(R.string.playlist_create_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.playlist_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            viewModel.createLocalPlaylist(name)
                            showCreatePlaylistDialog = false
                        }
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text(stringResource(R.string.common_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    selectedLocalPlaylist?.let { playlist ->
        LocalPlaylistDetailsBottomSheet(
            playlist = playlist,
            viewModel = viewModel,
            onDismiss = { selectedLocalPlaylist = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // My Playlists Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.playlist_my_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = { showCreatePlaylistDialog = true }) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.playlist_create_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Local Playlists horizontal list
        if (localPlaylists.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clickable { showCreatePlaylistDialog = true },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.playlists_empty_prompt),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(localPlaylists) { playlist ->
                    Column(
                        modifier = Modifier
                            .width(120.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedLocalPlaylist = playlist }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.PlaylistPlay,
                                null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            playlist.title,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalPlaylistDetailsBottomSheet(
    playlist: PlaylistEntity,
    viewModel: PlayerSharedViewModel,
    onDismiss: () -> Unit
) {
    val songsEntity by viewModel.getSongsForLocalPlaylist(playlist.id).collectAsStateWithLifecycle(emptyList())
    val songs = remember(songsEntity) { songsEntity.mapNotNull { it.toSongItem() } }
    val artworkUrls by viewModel.artworkUrls.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        playlist.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        pluralStringResource(R.plurals.playlist_song_count, songs.size, songs.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Delete entire playlist button
                IconButton(
                    onClick = {
                        viewModel.deleteLocalPlaylist(playlist.id)
                        onDismiss()
                    }
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.playlist_delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons (Play & Shuffle)
            if (songs.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.setSongList(songs)
                            if (songs.isNotEmpty()) {
                                viewModel.playSong(songs.first())
                            }
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.playlist_play_all))
                    }

                    OutlinedButton(
                        onClick = {
                            val shuffled = songs.shuffled()
                            viewModel.setSongList(shuffled)
                            if (shuffled.isNotEmpty()) {
                                viewModel.playSong(shuffled.first())
                            }
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Shuffle, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.player_shuffle))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Songs List
            if (songs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.playlist_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(songs, key = { it.id }) { song ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.setSongList(songs)
                                        viewModel.playSong(song)
                                        onDismiss()
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Mini Thumbnail
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    SongArtworkImage(
                                        song = song,
                                        resolvedOnlineUrl = artworkUrls[song.id],
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        decodeSizeDp = 64,
                                        crossfade = false
                                    )
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        song.title,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        song.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Delete single song from playlist button
                                IconButton(
                                    onClick = {
                                        viewModel.removeSongFromLocalPlaylist(playlist.id, song.id.toString())
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = stringResource(R.string.playlist_remove_song),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapTabContent(
    nestedScrollConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    viewModel: PlayerSharedViewModel
) {
    val context = LocalContext.current
    val recap by viewModel.listeningRecapFlow.collectAsStateWithLifecycle(null)

    if (recap == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = stringResource(R.string.recap_no_stats_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = stringResource(R.string.recap_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.recap_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }
    } else {
        val data = recap!!

        val heroSong = remember(data.topSongs) { data.topSongs.firstOrNull() }
        var topSongColor by remember(heroSong?.thumbnailUrl) { mutableStateOf<Color?>(null) }
        LaunchedEffect(heroSong?.thumbnailUrl) {
            val url = heroSong?.thumbnailUrl?.takeIf {
                it.startsWith("http") || it.startsWith("content://") || it.startsWith("file://")
            }
            if (!url.isNullOrEmpty()) {
                withContext(Dispatchers.IO) {
                    try {
                        val loader = context.imageLoader
                        val request = ImageRequest.Builder(context)
                            .data(url)
                            .allowHardware(false)
                            .build()
                        val result = loader.execute(request)
                        if (result is SuccessResult) {
                            val bitmap = (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                            if (bitmap != null) {
                                val palette = Palette.from(bitmap).generate()
                                val vibrantColor = palette.getVibrantColor(0)
                                val dominantColor = palette.getDominantColor(0)
                                val darkVibrantColor = palette.getDarkVibrantColor(0)
                                val mutedColor = palette.getMutedColor(0)
                                val lightVibrantColor = palette.getLightVibrantColor(0)
                                
                                val extractedInt = if (vibrantColor != 0) vibrantColor
                                                   else if (dominantColor != 0) dominantColor
                                                   else if (darkVibrantColor != 0) darkVibrantColor
                                                   else if (mutedColor != 0) mutedColor
                                                   else if (lightVibrantColor != 0) lightVibrantColor
                                                   else 0
                                if (extractedInt != 0) {
                                    topSongColor = Color(extractedInt)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("RecapColor", "Failed to extract color: ${e.message}")
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection),
            contentPadding = PaddingValues(bottom = 160.dp)
        ) {
            // Sleek Gradient Banner
            item {
                val brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        MaterialTheme.colorScheme.background
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(brush)
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.recap_header_eyebrow),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = stringResource(R.string.recap_header_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.recap_header_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Glassmorphic Summary Metrics
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Total Listening Card
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Headset,
                                contentDescription = stringResource(R.string.recap_minutes_cd),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.recap_minutes_value, data.totalMinutes),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.recap_total_time),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }

                    // Peak Habit Mood Card
                    val moodIconRes = when (data.peakMood) {
                        "Morning Spark" -> R.drawable.ic_morning
                        "Afternoon Groove" -> R.drawable.ic_afternoon
                        "Evening Harmony" -> R.drawable.ic_evening
                        else -> R.drawable.ic_evening
                    }
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val moodTitle = when (data.peakMood) {
                                "Morning Spark" -> stringResource(R.string.recap_mood_morning)
                                "Afternoon Groove" -> stringResource(R.string.recap_mood_afternoon)
                                "Evening Harmony" -> stringResource(R.string.recap_mood_evening)
                                "Midnight Mystique" -> stringResource(R.string.recap_mood_midnight)
                                else -> data.peakMood
                            }
                            val moodDescription = when (data.peakMood) {
                                "Morning Spark" -> stringResource(R.string.recap_mood_morning_desc)
                                "Afternoon Groove" -> stringResource(R.string.recap_mood_afternoon_desc)
                                "Evening Harmony" -> stringResource(R.string.recap_mood_evening_desc)
                                "Midnight Mystique" -> stringResource(R.string.recap_mood_midnight_desc)
                                else -> data.peakMoodDescription
                            }
                            Icon(
                                painter = painterResource(id = moodIconRes),
                                contentDescription = stringResource(R.string.recap_peak_vibe_cd),
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = moodTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = moodDescription,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            // Top Songs Ranked Shelf
            item {
                Text(
                    text = stringResource(R.string.recap_top_songs),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 24.dp, top = 28.dp, bottom = 12.dp)
                )
            }

            // Hero #1 Song Card
            if (data.topSongs.isNotEmpty()) {
                val heroSong = data.topSongs.first()
                item {
                    val cardBgColor = topSongColor ?: MaterialTheme.colorScheme.primaryContainer
                    val isDark = topSongColor?.let { 
                        (0.2126f * it.red + 0.7152f * it.green + 0.0722f * it.blue) < 0.5f 
                    } ?: true

                    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
                    val animatedCardBgColor by animateColorAsState(
                        targetValue = cardBgColor,
                        animationSpec = effectsSpec,
                        label = "TopSongCardBgAnimation"
                    )

                    val titleColor = if (topSongColor != null) {
                        if (isDark) Color.White else Color(0xFF1C1B1F)
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }

                    val artistColor = if (topSongColor != null) {
                        if (isDark) Color.White.copy(alpha = 0.75f) else Color(0xFF1C1B1F).copy(alpha = 0.75f)
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    }

                    val playedCountColor = if (topSongColor != null) {
                        if (isDark) Color.White else Color(0xFF1C1B1F)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }

                    val badgeBgColor = if (topSongColor != null) {
                        if (isDark) Color.White.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.2f)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }

                    val badgeTextColor = if (topSongColor != null) {
                        if (isDark) Color.White else Color.Black
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .clickable {
                                toHistorySongItem(heroSong)?.let { viewModel.playSong(it) }
                            },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = animatedCardBgColor
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.size(110.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                            ) {
                                SongArtworkImage(
                                    song = remember(heroSong) { toHistorySongItem(heroSong) },
                                    modifier = Modifier.fillMaxSize(),
                                    contentDescription = stringResource(R.string.recap_cover_art)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeBgColor,
                                    modifier = Modifier.wrapContentSize()
                                ) {
                                    Text(
                                        text = stringResource(R.string.recap_top_track_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeTextColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = heroSong.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = titleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = heroSong.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = artistColor
                                )
                                Text(
                                    text = pluralStringResource(R.plurals.recap_played_times, heroSong.count, heroSong.count),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = playedCountColor
                                )
                            }
                        }
                    }
                }
            }

            // Remaining Top Songs (Ranked List)
            if (data.topSongs.size > 1) {
                items(
                    items = data.topSongs.drop(1),
                    key = { "${it.title}|${it.artist}" }
                ) { song ->
                    ListItem(
                        headlineContent = { Text(song.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(song.artist, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                SongArtworkImage(
                                    song = remember(song) { toHistorySongItem(song) },
                                    modifier = Modifier.fillMaxSize(),
                                    contentDescription = stringResource(R.string.recap_cover),
                                    decodeSizeDp = 64,
                                    crossfade = false
                                )
                            }
                        },
                        trailingContent = {
                            Text(
                                text = pluralStringResource(R.plurals.recap_play_count, song.count, song.count),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .clickable {
                                toHistorySongItem(song)?.let { viewModel.playSong(it) }
                            }
                    )
                }
            }

            // Top Artists Shelf
            if (data.topArtists.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.recap_top_artists),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 12.dp)
                    )
                }

                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(data.topArtists) { item ->
                            Column(
                                modifier = Modifier.width(96.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Person, null, modifier = Modifier.size(36.dp))
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = item.artist,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = pluralStringResource(R.plurals.recap_artist_songs_played, item.count, item.count),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Rebuilds a playable local song from a listening-recap entry. History rows keep the
 * MediaStore id as the song id and the file path as the thumbnail slot.
 */
private fun toHistorySongItem(stat: PlayerSharedViewModel.TopSongStat): SongItem? {
    val mediaId = stat.songId.toLongOrNull() ?: return null
    return SongItem(
        mediaId,
        stat.title,
        stat.artist,
        -1L,
        stat.thumbnailUrl,
        0L,
        System.currentTimeMillis() / 1000
    )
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
        } catch (_: Exception) {}
        withContext(Dispatchers.Main) {
            viewModel.setLocalSongs(songs)
        }
    }
}

private fun getActivityFromContext(context: Context): Activity? {
    var ctx = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
