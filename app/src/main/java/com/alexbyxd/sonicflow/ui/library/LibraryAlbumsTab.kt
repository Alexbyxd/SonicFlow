package com.alexbyxd.sonicflow.ui.library

import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.accentForWhiteText
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.ui.artworkInitial
import com.alexbyxd.sonicflow.ui.blendColors
import com.alexbyxd.sonicflow.viewmodel.CatalogAlbum
import com.alexbyxd.sonicflow.viewmodel.CatalogArtist
import com.alexbyxd.sonicflow.viewmodel.CatalogSong

internal enum class AlbumView {
    ALBUMS,
    ARTISTS
}

private val AlbumView.labelRes: Int
    @StringRes
    get() = when (this) {
        AlbumView.ALBUMS -> R.string.library_tab_albums
        AlbumView.ARTISTS -> R.string.library_tab_artists
    }

// Vinyl and sleeve press tuning, named by visual role.
private const val VINYL_ROTATION_DEGREES = 360f
private const val VINYL_ROTATION_DURATION_MS = 16000
private const val VINYL_PRESS_SCALE = 1.03f
private const val VINYL_PRESS_ROTATION_DEGREES = 28f
private const val SLEEVE_PRESS_SCALE = 0.97f
private const val SLEEVE_PRESS_SHIFT_FRACTION = -0.10f
private const val PRESS_ANIMATION_DURATION_MS = 360
private const val VINYL_OFFSET_X_FRACTION = 0.30f
private val VINYL_OFFSET_X = 9.dp
private const val VINYL_OFFSET_Y_FRACTION = 0.15f
private const val VINYL_DIAMETER_FRACTION = 0.70f
private const val VINYL_GROOVE_COUNT = 5
private const val VINYL_GROOVE_START_FRACTION = 0.30f
private const val VINYL_GROOVE_STEP_FRACTION = 0.12f
private const val VINYL_GROOVE_ALPHA = 0.10f
private const val VINYL_LABEL_FRACTION = 0.34f
private const val VINYL_LABEL_ALPHA = 0.85f
private const val VINYL_LABEL_RING_FRACTION = 0.12f
private const val VINYL_LABEL_RING_ALPHA = 0.75f
private const val VINYL_CENTER_HOLE_FRACTION = 0.04f
private const val SWITCH_SELECTED_BLEND_FRACTION = 0.30f

@Composable
internal fun AlbumsTabContent(
    albums: List<CatalogAlbum>,
    artists: List<CatalogArtist>,
    songsById: Map<Long, SongItem>,
    artworkUrls: Map<Long, String>,
    albumView: AlbumView,
    reducedMotion: Boolean,
    onAlbumViewChange: (AlbumView) -> Unit,
    onPlaySongs: (List<CatalogSong>) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(albumView.labelRes).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp,
                color = colors.onSurfaceVariant
            )
            AlbumViewSwitch(
                selected = albumView,
                onSelect = onAlbumViewChange
            )
        }

        if (albumView == AlbumView.ALBUMS) {
            if (albums.isEmpty()) {
                AlbumTabEmptyState(R.string.library_albums_empty)
            } else {
                AlbumGrid {
                    gridItems(albums, key = { it.albumId }) { album ->
                        val coverSong = album.coverSongId?.let { songsById[it] }
                        AlbumTile(
                            album = album,
                            coverSong = coverSong,
                            artworkUrl = coverSong?.let { artworkUrls[it.id] },
                            reducedMotion = reducedMotion,
                            onPlay = { onPlaySongs(album.songs) }
                        )
                    }
                }
            }
        } else {
            if (artists.isEmpty()) {
                AlbumTabEmptyState(R.string.library_artists_empty)
            } else {
                AlbumGrid {
                    gridItems(artists, key = { it.name }) { artist ->
                        val coverSong = artist.coverSongId?.let { songsById[it] }
                        ArtistTile(
                            artist = artist,
                            coverSong = coverSong,
                            artworkUrl = coverSong?.let { artworkUrls[it.id] },
                            onPlay = { onPlaySongs(artist.songs) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.AlbumTabEmptyState(@StringRes messageRes: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(messageRes),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ColumnScope.AlbumGrid(content: LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 160.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

@Composable
private fun AlbumViewSwitch(
    selected: AlbumView,
    onSelect: (AlbumView) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val views = AlbumView.entries
    val switchLabel = stringResource(R.string.library_album_switch_cd)
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .padding(4.dp)
            .semantics { contentDescription = switchLabel },
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        views.forEach { view ->
            val isSelected = view == selected
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            blendColors(colors.surfaceContainer, colors.primary, SWITCH_SELECTED_BLEND_FRACTION)
                        } else {
                            Color.Transparent
                        }
                    )
                    .clickable { onSelect(view) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(view.labelRes),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AlbumTile(
    album: CatalogAlbum,
    coverSong: SongItem?,
    artworkUrl: String?,
    reducedMotion: Boolean,
    onPlay: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val darkAccent2 = accentForWhiteText(colors.tertiary, colors.background, colors.scrim)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val idleRotation = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "albumVinyl")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = VINYL_ROTATION_DEGREES,
            animationSpec = infiniteRepeatable(
                tween(VINYL_ROTATION_DURATION_MS, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "albumVinylAngle"
        )
        value
    }
    val shiftFraction by animateFloatAsState(
        targetValue = if (reducedMotion) 0f else if (pressed) SLEEVE_PRESS_SHIFT_FRACTION else 0f,
        animationSpec = tween(if (reducedMotion) 0 else PRESS_ANIMATION_DURATION_MS, easing = FastOutSlowInEasing),
        label = "albumSleeveShift"
    )
    val coverScale by animateFloatAsState(
        targetValue = if (reducedMotion) 1f else if (pressed) SLEEVE_PRESS_SCALE else 1f,
        animationSpec = tween(if (reducedMotion) 0 else PRESS_ANIMATION_DURATION_MS, easing = FastOutSlowInEasing),
        label = "albumSleeveScale"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(colors.surfaceContainer, RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onPlay
                )
        ) {
            val width = maxWidth
            val height = maxHeight
            // Vinyl peeks from behind the sleeve and spins slowly while idle.
            Box(
                modifier = Modifier
                    .offset(x = width * VINYL_OFFSET_X_FRACTION + VINYL_OFFSET_X, y = height * VINYL_OFFSET_Y_FRACTION)
                    .size(width * VINYL_DIAMETER_FRACTION)
                    .graphicsLayer {
                        rotationZ = if (reducedMotion) 0f else idleRotation + if (pressed) VINYL_PRESS_ROTATION_DEGREES else 0f
                        val pressScale = if (reducedMotion) 1f else if (pressed) VINYL_PRESS_SCALE else 1f
                        scaleX = pressScale
                        scaleY = pressScale
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2f
                    drawCircle(color = colors.surfaceContainerHighest)
                    val grooveColor = colors.onSurface.copy(alpha = VINYL_GROOVE_ALPHA)
                    for (i in 1..VINYL_GROOVE_COUNT) {
                        drawCircle(
                            color = grooveColor,
                            radius = radius * (VINYL_GROOVE_START_FRACTION + i * VINYL_GROOVE_STEP_FRACTION),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                    drawCircle(color = colors.primary.copy(alpha = VINYL_LABEL_ALPHA), radius = radius * VINYL_LABEL_FRACTION)
                    drawCircle(color = colors.onPrimary.copy(alpha = VINYL_LABEL_RING_ALPHA), radius = radius * VINYL_LABEL_RING_FRACTION)
                    drawCircle(color = colors.background, radius = radius * VINYL_CENTER_HOLE_FRACTION)
                }
            }
            // Sleeve cover slides left on press, revealing the disc.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = width * shiftFraction)
                    .graphicsLayer {
                        scaleX = coverScale
                        scaleY = coverScale
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(colors.primaryContainer, colors.secondaryContainer, colors.surfaceContainerHigh)
                        )
                    )
            ) {
                if (coverSong != null) {
                    SongArtworkImage(
                        song = coverSong,
                        resolvedOnlineUrl = artworkUrl,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        decodeSizeDp = 200,
                        crossfade = false
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(colors.scrim.copy(alpha = 0.62f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = pluralStringResource(
                        R.plurals.playlist_song_count,
                        album.songCount,
                        album.songCount
                    ),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(darkAccent, darkAccent2)))
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.library_album_play_cd, album.name),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(11.dp))
        Text(
            text = album.name,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = album.artist.ifBlank { stringResource(R.string.artist_unknown) },
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = colors.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArtistTile(
    artist: CatalogArtist,
    coverSong: SongItem?,
    artworkUrl: String?,
    onPlay: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val artistLabel = artist.name.ifBlank { stringResource(R.string.artist_unknown) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onPlay)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(6.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(colors.primaryContainer, colors.secondaryContainer)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            if (coverSong != null) {
                SongArtworkImage(
                    song = coverSong,
                    resolvedOnlineUrl = artworkUrl,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = stringResource(R.string.library_artist_play_cd, artistLabel),
                    contentScale = ContentScale.Crop,
                    decodeSizeDp = 180,
                    crossfade = false
                )
            } else {
                Text(
                    text = artworkInitial(artist.name),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onPrimaryContainer
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = artistLabel,
            fontSize = 13.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = pluralStringResource(
                R.plurals.playlist_song_count,
                artist.songCount,
                artist.songCount
            ),
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}
