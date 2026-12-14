package com.alexbyxd.sonicflow.ui.home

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.db.HistoryEventEntity
import com.alexbyxd.sonicflow.data.db.MusicDatabase
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.library.SongListItem
import com.alexbyxd.sonicflow.ui.library.scanLocalFiles
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel

private const val RECENT_LIMIT = 12

/**
 * Inicio tab: local listening history plus favourites.
 *
 * Both sections are read from the sources the rest of the app already writes:
 * the Room history table ([HistoryEventEntity]) and [com.alexbyxd.sonicflow.util.FavoritesManager]
 * through [PlayerSharedViewModel.favoriteSongIds]. The history query comes from the same
 * [MusicDatabase] singleton the ViewModel uses, because the ViewModel only exposes the
 * aggregated recap flow and not the timestamp-ordered events.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    viewModel: PlayerSharedViewModel,
    onOpenLibrary: () -> Unit = {}
) {
    val context = LocalContext.current
    val localSongs by viewModel.localSongs.collectAsStateWithLifecycle(emptyList())
    val favoriteIds by viewModel.favoriteSongIds.collectAsStateWithLifecycle(emptySet())
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val artworkUrls by viewModel.artworkUrls.collectAsStateWithLifecycle()

    val historyFlow = remember(context) {
        MusicDatabase.getDatabase(context).playlistDao().getAllHistoryEventsFlow()
    }
    val history by historyFlow.collectAsStateWithLifecycle(initialValue = emptyList<HistoryEventEntity>())

    LaunchedEffect(Unit) {
        viewModel.refreshFavorites()
        if (localSongs.isEmpty()) scanLocalFiles(context, viewModel)
    }

    val songsById = remember(localSongs) { localSongs.associateBy { it.id.toString() } }

    val recentSongs = remember(history, songsById) {
        history.asSequence()
            .mapNotNull { songsById[it.songId] }
            .distinctBy { it.id }
            .take(RECENT_LIMIT)
            .toList()
    }
    val favoriteSongs = remember(localSongs, favoriteIds) {
        localSongs.filter { favoriteIds.contains(it.id) }
    }

    val play: (List<SongItem>, SongItem) -> Unit = { queue, song ->
        viewModel.setSongList(queue)
        viewModel.playSong(song)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 160.dp, top = 8.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.tab_home),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }

                if (recentSongs.isEmpty() && favoriteSongs.isEmpty()) {
                    item {
                        HomeEmptyState(
                            hasMusic = localSongs.isNotEmpty(),
                            onOpenLibrary = onOpenLibrary
                        )
                    }
                }

                if (recentSongs.isNotEmpty()) {
                    item { HomeSectionHeader(stringResource(R.string.home_recently_played), Icons.Rounded.History) }
                    itemsIndexed(recentSongs, key = { _, song -> "recent_${song.id}" }) { index, song ->
                        SongListItem(
                            song = song,
                            isPlaying = currentSong?.id == song.id,
                            isFavorite = favoriteIds.contains(song.id),
                            artworkUrl = artworkUrls[song.id],
                            localIndex = index,
                            localCount = recentSongs.size,
                            onClick = { play(recentSongs, song) },
                            onLongClick = { play(recentSongs, song) }
                        )
                    }
                }

                if (favoriteSongs.isNotEmpty()) {
                    item { HomeSectionHeader(stringResource(R.string.home_favourites), Icons.Rounded.Favorite) }
                    itemsIndexed(favoriteSongs, key = { _, song -> "fav_${song.id}" }) { index, song ->
                        SongListItem(
                            song = song,
                            isPlaying = currentSong?.id == song.id,
                            isFavorite = true,
                            artworkUrl = artworkUrls[song.id],
                            localIndex = index,
                            localCount = favoriteSongs.size,
                            onClick = { play(favoriteSongs, song) },
                            onLongClick = { play(favoriteSongs, song) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSectionHeader(title: String, icon: ImageVector) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HomeEmptyState(hasMusic: Boolean, onOpenLibrary: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(
                    if (hasMusic) R.string.home_empty_title_played else R.string.home_empty_title_no_music
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (hasMusic) R.string.home_empty_body_played else R.string.home_empty_body_no_music
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onOpenLibrary,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(stringResource(R.string.home_open_library))
            }
        }
    }
}
