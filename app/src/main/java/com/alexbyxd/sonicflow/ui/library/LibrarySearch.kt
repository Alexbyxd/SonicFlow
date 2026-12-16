package com.alexbyxd.sonicflow.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.ui.blendColors
import com.alexbyxd.sonicflow.viewmodel.CatalogSearchHit
import com.alexbyxd.sonicflow.viewmodel.LibraryCatalog

@Composable
internal fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    resultCount: Int
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val containerColor = if (focused) {
        blendColors(colors.surfaceContainer, colors.primary, 0.16f)
    } else {
        colors.surfaceContainer.copy(alpha = 0.88f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp)
            .clip(CircleShape)
            .background(containerColor)
            .then(
                if (focused) Modifier.border(2.dp, colors.primary, CircleShape)
                else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = if (focused) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.library_search_placeholder),
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    color = colors.onSurface
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (query.isNotEmpty()) {
            val hint = if (resultCount == 0) {
                stringResource(R.string.library_search_no_results)
            } else {
                pluralStringResource(
                    R.plurals.library_search_result_count,
                    resultCount,
                    resultCount
                )
            }
            Text(
                text = hint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.library_search_clear_cd),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
internal fun SearchResultsContent(
    hits: List<CatalogSearchHit>,
    songsById: Map<Long, SongItem>,
    artworkUrls: Map<Long, String>,
    currentSong: SongItem?,
    onPlayHit: (CatalogSearchHit) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hits.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surfaceContainer.copy(alpha = 0.94f))
                        .padding(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.library_search_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(hits, key = { index, hit -> "${hit.song.id}#$index" }) { _, hit ->
                val song = songsById[hit.song.id]
                val isPlaying = currentSong?.id == hit.song.id
                SearchResultRow(
                    hit = hit,
                    song = song,
                    artworkUrl = song?.let { artworkUrls[it.id] },
                    isPlaying = isPlaying,
                    onClick = { onPlayHit(hit) }
                )
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    hit: CatalogSearchHit,
    song: SongItem?,
    artworkUrl: String?,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainer.copy(alpha = 0.94f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.surfaceContainerHigh)
        ) {
            if (song != null) {
                SongArtworkImage(
                    song = song,
                    resolvedOnlineUrl = artworkUrl,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    decodeSizeDp = 64,
                    crossfade = false
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = hit.song.title,
                fontSize = 12.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isPlaying) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatArtistAlbum(hit.song.artist, hit.albumName),
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = LibraryCatalog.formatDurationMs(hit.song.durationMs),
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}
