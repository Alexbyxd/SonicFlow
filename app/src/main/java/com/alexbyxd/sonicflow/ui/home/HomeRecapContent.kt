package com.alexbyxd.sonicflow.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.ui.accentForWhiteText
import com.alexbyxd.sonicflow.ui.player.rememberReducedMotion
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import com.alexbyxd.sonicflow.viewmodel.RecapPeriod
import kotlinx.coroutines.flow.map

private sealed interface RecapLoadState {
    data object Loading : RecapLoadState
    data object Empty : RecapLoadState
    data class Ready(val data: PlayerSharedViewModel.ListeningRecap) : RecapLoadState
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeRecapContent(
    nestedScrollConnection: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    viewModel: PlayerSharedViewModel,
    onOpenLibrary: () -> Unit = {}
) {
    val recapState by remember(viewModel) {
        viewModel.listeningRecapFlow.map { recap ->
            if (recap == null) RecapLoadState.Empty else RecapLoadState.Ready(recap)
        }
    }.collectAsStateWithLifecycle(initialValue = RecapLoadState.Loading)
    val selectedPeriod by viewModel.selectedRecapPeriod.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()

    when (val state = recapState) {
        RecapLoadState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        RecapLoadState.Empty -> {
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
        is RecapLoadState.Ready -> {
            val data = state.data
            val reducedMotion = rememberReducedMotion()
            val colors = MaterialTheme.colorScheme

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.22f),
                                    colors.tertiary.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(nestedScrollConnection),
                    contentPadding = PaddingValues(bottom = 160.dp)
                ) {
                    item { RecapHeader(selectedPeriod) }
                    item {
                        RecapPeriodSelector(
                            selected = selectedPeriod,
                            reducedMotion = reducedMotion,
                            onSelect = viewModel::setRecapPeriod
                        )
                    }
                    item { ActivityCard(data, reducedMotion, cardIndex = 0) }
                    item { TopArtistCard(data, selectedPeriod, reducedMotion, cardIndex = 1) }
                    item { HoursCard(data, reducedMotion, cardIndex = 2) }
                    if (data.topAlbums.isNotEmpty()) {
                        item { TopAlbumsCard(data.topAlbums, reducedMotion, cardIndex = 3) }
                    }
                    item { LoopOnceCard(data, reducedMotion, cardIndex = 4) }
                    item { NewArtistsCard(data, selectedPeriod, reducedMotion, cardIndex = 5) }
                    item {
                        val queue = remember(data.recentSongs) {
                            data.recentSongs.mapNotNull(::recentSongItem)
                        }
                        ListenAgainCard(
                            data = data,
                            currentSong = currentSong,
                            reducedMotion = reducedMotion,
                            cardIndex = 6,
                            onPlay = { song ->
                                val mediaId = song.songId.toLongOrNull()
                                val tapped = queue.firstOrNull { it.id == mediaId }
                                if (tapped != null) {
                                    viewModel.setSongList(queue)
                                    viewModel.playSong(tapped)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapHeader(period: RecapPeriod) {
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
                    text = stringResource(R.string.tab_home).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.2.sp,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.library_tab_recap),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 36.sp,
                lineHeight = 38.sp,
                letterSpacing = (-1).sp,
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            val subtitleRes = when (period) {
                RecapPeriod.TODAY -> R.string.recap_subtitle_today
                RecapPeriod.WEEK -> R.string.recap_subtitle_week
                RecapPeriod.MONTH -> R.string.recap_subtitle_month
            }
            Text(
                text = stringResource(subtitleRes),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
        Surface(
            shape = CircleShape,
            color = colors.surfaceContainerHigh,
            tonalElevation = 2.dp,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = stringResource(R.string.recap_stats_cd),
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun RecapPeriodSelector(
    selected: RecapPeriod,
    reducedMotion: Boolean,
    onSelect: (RecapPeriod) -> Unit
) {
    val periods = listOf(RecapPeriod.TODAY, RecapPeriod.WEEK, RecapPeriod.MONTH)
    val colors = MaterialTheme.colorScheme
    val darkAccent = accentForWhiteText(colors.primary, colors.background, colors.scrim)
    val darkAccent2 = accentForWhiteText(colors.tertiary, colors.background, colors.scrim)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(48.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainer)
            .padding(4.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val segmentWidth = maxWidth / periods.size.toFloat()
            val targetIndex = periods.indexOf(selected).coerceAtLeast(0)
            val animatedX by animateDpAsState(
                targetValue = segmentWidth * targetIndex.toFloat(),
                animationSpec = tween(
                    durationMillis = if (reducedMotion) 0 else 420,
                    easing = FastOutSlowInEasing
                ),
                label = "recapSegment"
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
                periods.forEach { period ->
                    val isSelected = period == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable { onSelect(period) },
                        contentAlignment = Alignment.Center
                    ) {
                        val labelRes = when (period) {
                            RecapPeriod.TODAY -> R.string.library_group_today
                            RecapPeriod.WEEK -> R.string.recap_period_week
                            RecapPeriod.MONTH -> R.string.recap_period_month
                        }
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
