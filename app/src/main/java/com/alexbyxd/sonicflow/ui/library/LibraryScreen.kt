@file:Suppress("NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS",
    "TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS"
)

package com.alexbyxd.sonicflow.ui.library

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alexbyxd.sonicflow.MainActivity
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.SongActionsBottomSheet
import com.alexbyxd.sonicflow.ui.player.rememberReducedMotion
import com.alexbyxd.sonicflow.viewmodel.CatalogSearchHit
import com.alexbyxd.sonicflow.viewmodel.LibraryCatalog
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: PlayerSharedViewModel,
    onEditSong: (SongItem) -> Unit = {}
) {
    val context = LocalContext.current
    val mainActivity = remember(context) { getActivityFromContext(context) as? MainActivity }
    val fragmentActivity = remember(context) { getActivityFromContext(context) as? androidx.fragment.app.FragmentActivity }
    val fragmentManager = remember(fragmentActivity) { fragmentActivity?.supportFragmentManager }

    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val colors = MaterialTheme.colorScheme

    var activeTab by remember { mutableStateOf(LibraryTab.ALBUMS) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(SortOrder.A_Z) }
    var albumView by remember { mutableStateOf(AlbumView.ALBUMS) }
    var isRefreshing by remember { mutableStateOf(false) }

    val localSongs by viewModel.localSongs.collectAsStateWithLifecycle(emptyList())
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val playbackIsPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val artworkUrls by viewModel.artworkUrls.collectAsStateWithLifecycle()
    val localPlaylists by viewModel.localPlaylistsFlow.collectAsStateWithLifecycle(emptyList())
    val albumNames by viewModel.libraryAlbumNames.collectAsStateWithLifecycle(emptyMap())

    // Trigger local files scan on first composition
    LaunchedEffect(Unit) {
        if (localSongs.isEmpty()) {
            scanLocalFiles(context, viewModel)
        }
    }

    val catalogSongs = remember(localSongs) { localSongs.map { it.toCatalogSong() } }
    val songsById = remember(localSongs) { localSongs.associateBy { it.id } }
    val albums = remember(catalogSongs, albumNames) {
        LibraryCatalog.groupAlbums(catalogSongs, albumNames)
    }
    val artists = remember(catalogSongs) { LibraryCatalog.groupArtists(catalogSongs) }
    val searchHits = remember(catalogSongs, albumNames, searchQuery) {
        LibraryCatalog.search(catalogSongs, albumNames, searchQuery)
    }
    val orderedSearchHits = remember(searchHits, activeTab, sortOrder) {
        if (activeTab != LibraryTab.DEVICE_FILES) {
            searchHits
        } else {
            val comparator: Comparator<CatalogSearchHit> = when (sortOrder) {
                SortOrder.A_Z -> compareBy { it.song.title.lowercase() }
                SortOrder.DATE_ADDED -> compareByDescending { it.song.dateAdded }
                SortOrder.ARTIST -> compareBy { it.song.artist.lowercase() }
                SortOrder.DURATION -> compareByDescending { it.song.durationMs }
            }
            searchHits.sortedWith(comparator)
        }
    }

    val nestedScrollConnection = remember(mainActivity) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: NestedScrollSource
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

    val onRefreshAction: () -> Unit = {
        scope.launch {
            isRefreshing = true
            scanLocalFiles(context, viewModel)
            isRefreshing = false
        }
    }

    val onSongLongClick: (SongItem) -> Unit = { item ->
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
                } catch (_: Exception) {
                }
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
                } catch (_: Exception) {
                }
            }
        })
        fragmentManager?.let { bs.show(it, "SongActionsBottomSheet") }
    }

    Scaffold(
        containerColor = colors.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            currentSong?.let { playing ->
                LibraryBackgroundCover(
                    song = playing,
                    artworkUrl = artworkUrls[playing.id]
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                LibraryHeader(
                    songCount = localSongs.size,
                    albumCount = albums.size,
                    playlistCount = localPlaylists.size,
                    onSortClick = {
                        sortOrder = when (sortOrder) {
                            SortOrder.A_Z -> SortOrder.DATE_ADDED
                            SortOrder.DATE_ADDED -> SortOrder.ARTIST
                            SortOrder.ARTIST -> SortOrder.DURATION
                            SortOrder.DURATION -> SortOrder.A_Z
                        }
                    }
                )
                LibrarySearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    resultCount = orderedSearchHits.size
                )
                LibraryTabs(
                    selected = activeTab,
                    reducedMotion = reducedMotion,
                    onSelect = { activeTab = it }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .nestedScroll(nestedScrollConnection)
                ) {
                    if (searchQuery.isNotBlank()) {
                        SearchResultsContent(
                            hits = orderedSearchHits,
                            songsById = songsById,
                            artworkUrls = artworkUrls,
                            currentSong = currentSong,
                            onPlayHit = { hit ->
                                val queue = orderedSearchHits.mapNotNull { songsById[it.song.id] }
                                if (queue.isNotEmpty()) viewModel.setSongList(queue)
                                songsById[hit.song.id]?.let { viewModel.playSong(it) }
                            }
                        )
                    } else {
                        when (activeTab) {
                            LibraryTab.PLAYLISTS -> LibraryPlaylistsTab(
                                viewModel = viewModel,
                                artworkUrls = artworkUrls,
                                reducedMotion = reducedMotion
                            )

                            LibraryTab.ALBUMS -> AlbumsTabContent(
                                albums = albums,
                                artists = artists,
                                songsById = songsById,
                                artworkUrls = artworkUrls,
                                albumView = albumView,
                                reducedMotion = reducedMotion,
                                onAlbumViewChange = { albumView = it },
                                onPlaySongs = { catalogSongsList ->
                                    val items = catalogSongsList.mapNotNull { songsById[it.id] }
                                    if (items.isNotEmpty()) {
                                        viewModel.setSongList(items)
                                        viewModel.playSong(items.first())
                                    }
                                }
                            )

                            LibraryTab.DEVICE_FILES -> DeviceFilesTabContent(
                                context = context,
                                viewModel = viewModel,
                                localSongs = localSongs,
                                albumNames = albumNames,
                                sortOrder = sortOrder,
                                onSortOrderChange = { sortOrder = it },
                                isRefreshing = isRefreshing,
                                onRefresh = onRefreshAction,
                                currentSong = currentSong,
                                playbackIsPlaying = playbackIsPlaying,
                                artworkUrls = artworkUrls,
                                reducedMotion = reducedMotion,
                                onSongLongClick = onSongLongClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    songCount: Int,
    albumCount: Int,
    playlistCount: Int,
    onSortClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 22.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(colors.primary, Color.Transparent)
                            )
                        )
                )
                Text(
                    text = stringResource(R.string.library_eyebrow).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.2.sp,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.tab_library),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp,
                lineHeight = 38.sp,
                letterSpacing = (-1).sp,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            val songsText = pluralStringResource(R.plurals.playlist_song_count, songCount, songCount)
            val albumsText = pluralStringResource(R.plurals.library_album_count, albumCount, albumCount)
            val playlistsText = pluralStringResource(R.plurals.library_playlist_count, playlistCount, playlistCount)
            Text(
                text = "$songsText · $albumsText · $playlistsText",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
        Surface(
            onClick = onSortClick,
            shape = CircleShape,
            color = colors.surfaceContainerHigh,
            tonalElevation = 2.dp,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = stringResource(R.string.library_action_sort_cd),
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun LibraryTabs(
    selected: LibraryTab,
    reducedMotion: Boolean,
    onSelect: (LibraryTab) -> Unit
) {
    val tabs = LibraryTab.entries
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val darkAccent2 = accentForWhiteText(colors.tertiary, colors.background, colors.scrim)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
            .height(46.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainer.copy(alpha = 0.88f))
            .padding(5.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val segmentWidth = maxWidth / tabs.size.toFloat()
            val targetIndex = tabs.indexOf(selected).coerceAtLeast(0)
            val animatedX by animateDpAsState(
                targetValue = segmentWidth * targetIndex.toFloat(),
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else 420,
                    easing = FastOutSlowInEasing
                ),
                label = "libraryTabThumb"
            )
            Box(
                modifier = Modifier
                    .offset(x = animatedX)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(darkAccent, darkAccent2)))
            )
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable { onSelect(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(tab.labelRes),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
