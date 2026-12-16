package com.alexbyxd.sonicflow.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.lyrics.LyricLine
import com.alexbyxd.sonicflow.data.lyrics.LyricsResult
import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.ui.artwork.SongArtworkImage
import com.alexbyxd.sonicflow.viewmodel.PlayerSharedViewModel
import com.alexbyxd.sonicflow.viewmodel.lyrics.LyricsTranslationState
import com.alexbyxd.sonicflow.viewmodel.lyrics.LyricsTranslationStatus
import kotlin.math.min

/**
 * Stateful wrapper for the FullPlayer UI component.
 * Decouples the UI component from ViewModel, Activity, and direct permission handling.
 */
@RequiresApi(Build.VERSION_CODES.Q)
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    viewModel: PlayerSharedViewModel,
    uiState: PlayerUiState,
    songList: List<SongItem>,
    accentColor: Color,
    context: Context,
    onCollapse: () -> Unit,
    onOpenEffects: () -> Unit = {},
    onEditCurrentSong: (SongItem) -> Unit = {},
    onOpenAbout: () -> Unit = {},
    dragModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    onArtworkSlotChanged: (Rect?) -> Unit = {}
) {
    val view = LocalView.current
    val hapticManager = viewModel.hapticManager
    val isLyricsModeEnabled by viewModel.isLyricsModeEnabled.collectAsStateWithLifecycle()
    val syncedLyrics by viewModel.syncedLyrics.collectAsStateWithLifecycle()
    val parsedLyrics by viewModel.parsedLyrics.collectAsStateWithLifecycle()
    val plainLyrics by viewModel.plainLyrics.collectAsStateWithLifecycle()
    val isLyricsLoading by viewModel.isLyricsLoading.collectAsStateWithLifecycle()
    val lyricsError by viewModel.lyricsError.collectAsStateWithLifecycle()
    val providerResults by viewModel.providerResults.collectAsStateWithLifecycle()
    val selectedProvider by viewModel.selectedProvider.collectAsStateWithLifecycle()
    val translationState by viewModel.lyricsTranslationState.collectAsStateWithLifecycle()
    val translatedLyrics by viewModel.translatedLyrics.collectAsStateWithLifecycle()
    val currentPositionState = viewModel.currentPosition.collectAsStateWithLifecycle()

    // Dynamically register the active Compose view hosting FullPlayer inside PlayerHapticManager.
    DisposableEffect(view, hapticManager) {
        hapticManager?.attachView(view)
        onDispose {
            hapticManager?.detachView()
        }
    }

    FullPlayer(
        viewModel = viewModel,
        uiState = uiState,
        songList = songList,
        accentColor = accentColor,
        isLyricsModeEnabled = isLyricsModeEnabled,
        syncedLyrics = syncedLyrics,
        parsedLyrics = parsedLyrics,
        plainLyrics = plainLyrics,
        isLyricsLoading = isLyricsLoading,
        lyricsError = lyricsError,
        providerResults = providerResults,
        selectedProvider = selectedProvider,
        translationState = translationState,
        translatedLyrics = translatedLyrics,
        onProviderSelected = { viewModel.selectLyricsProvider(it) },
        onTranslateClick = { viewModel.translateLyrics() },
        currentPositionProvider = { currentPositionState.value },
        onCollapse = onCollapse,
        onPlayPauseClick = {
            if (uiState.isPlaying) viewModel.pauseAudio() else viewModel.playAudio()
        },
        onPreviousClick = { viewModel.playPreviousSong() },
        onNextClick = { viewModel.playNextSong(force = true) },
        onOpenEffects = onOpenEffects,
        onEditCurrentSong = onEditCurrentSong,
        onOpenAbout = onOpenAbout,
        onLyricsModeChanged = { enabled -> viewModel.setLyricsModeEnabled(enabled) },
        onFetchLyrics = { viewModel.fetchLyricsForCurrentSong() },
        onRetryLyrics = { viewModel.retryLyrics() },
        onSeekTo = { position -> viewModel.seekTo(position) },
        onFavoriteClick = { viewModel.toggleFavorite() },
        dragModifier = dragModifier,
        modifier = modifier,
        onArtworkSlotChanged = onArtworkSlotChanged
    )
}

/**
 * Direction-A player: lyrics visible by default over a dimmed cover backdrop,
 * with a toggle to cover-only mode. The layout is adaptive: the artwork/lyrics
 * stage takes the remaining height (weight) so metadata, progress and controls
 * always stay on screen, even on short or squarish windows (S8).
 */
@RequiresApi(Build.VERSION_CODES.Q)
@SuppressLint("ConfigurationScreenWidthHeight")
@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class
)
@Composable
fun FullPlayer(
    viewModel: PlayerSharedViewModel,
    uiState: PlayerUiState,
    songList: List<SongItem>,
    accentColor: Color,
    isLyricsModeEnabled: Boolean,
    syncedLyrics: List<LyricLine>?,
    parsedLyrics: ParsedLyrics?,
    plainLyrics: String?,
    isLyricsLoading: Boolean,
    lyricsError: Throwable?,
    currentPositionProvider: () -> Int,
    onCollapse: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onOpenEffects: () -> Unit = {},
    onEditCurrentSong: (SongItem) -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onLyricsModeChanged: (Boolean) -> Unit,
    onFetchLyrics: () -> Unit,
    onRetryLyrics: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onFavoriteClick: () -> Unit,
    providerResults: Map<String, LyricsResult>,
    selectedProvider: String?,
    translationState: LyricsTranslationState,
    translatedLyrics: ParsedLyrics?,
    onProviderSelected: (String) -> Unit,
    onTranslateClick: () -> Unit,
    dragModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
    onArtworkSlotChanged: (Rect?) -> Unit = {}
) {
    val isDark = isSystemInDarkTheme()
    val colorScheme = MaterialTheme.colorScheme
    val contentColor = colorScheme.onSurface
    val contentSecondary = colorScheme.onSurfaceVariant
    val accentColorRole = colorScheme.primary
    val onAccentColor = colorScheme.onPrimary
    val surfaceColor = colorScheme.surface

    val haptic = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val reducedMotion = rememberReducedMotion()

    val isQueueExpanded by viewModel.isQueueExpanded.collectAsStateWithLifecycle()
    val isShuffleEnabled by viewModel.isShuffleEnabled.collectAsStateWithLifecycle()
    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val currentSongIndex by viewModel.currentSongIndex.collectAsStateWithLifecycle()
    val artworkUrls by viewModel.artworkUrls.collectAsStateWithLifecycle()

    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showProvidersSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    val sleepTimerMode by viewModel.sleepTimerMode.collectAsStateWithLifecycle()
    val sleepTimerEndTime by viewModel.sleepTimerEndTime.collectAsStateWithLifecycle()

    val currentSong = uiState.currentSong
    val currentSongId = currentSong?.id
    var lastLyricsFetchSongId by remember { mutableStateOf<Long?>(null) }

    BackHandler(enabled = isQueueExpanded) {
        viewModel.setQueueExpanded(false)
    }

    // Lyrics are visible by default; fetch them for the current song once.
    LaunchedEffect(currentSongId) {
        if (currentSongId == null) {
            lastLyricsFetchSongId = null
            return@LaunchedEffect
        }
        if (lastLyricsFetchSongId != currentSongId) {
            lastLyricsFetchSongId = currentSongId
            onFetchLyrics()
        }
    }

    val lyricsScrim by animateFloatAsState(
        targetValue = if (isLyricsModeEnabled) 1f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 320),
        label = "LyricsScrim"
    )
    // S15: the scrim sits above the blurred cover, not at 65-94% opacity on
    // top of it, so the backdrop actually reads while text keeps AA contrast.
    val backdropScrimBrush = remember(surfaceColor, lyricsScrim) {
        Brush.verticalGradient(
            0f to surfaceColor.copy(alpha = 0.46f * lyricsScrim),
            0.5f to surfaceColor.copy(alpha = 0.54f * lyricsScrim),
            1f to surfaceColor.copy(alpha = 0.76f * lyricsScrim)
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceColor)
            .then(if (isQueueExpanded || isLyricsModeEnabled) Modifier else dragModifier)
    ) {
        if (lyricsScrim > 0f) {
            BlurredArtworkBackdrop(
                song = uiState.currentSong,
                resolvedOnlineUrl = uiState.currentSong?.id?.let { artworkUrls[it] },
                accentColor = accentColorRole,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = lyricsScrim }
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(backdropScrimBrush)
            )
        }
        val compact = maxHeight < 640.dp
        val horizontalPadding = if (compact) 16.dp else 20.dp
        val verticalPadding = if (compact) 6.dp else 10.dp
        val headerHeight = if (compact) 46.dp else 54.dp
        val headerCoverSize = if (compact) 38.dp else 44.dp
        val controlRowHeight = if (compact) 56.dp else 64.dp
        val controlIconSize = if (compact) 40.dp else 44.dp
        val secondaryControlSize = if (compact) 34.dp else 38.dp
        val transportControlSize = if (compact) 38.dp else 42.dp
        val smallGap = if (compact) 2.dp else 4.dp
        val headerTitleStyle = if (compact) {
            MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        } else {
            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        }
        val headerArtistStyle = if (compact) {
            MaterialTheme.typography.bodySmall
        } else {
            MaterialTheme.typography.bodyMedium
        }

        val isShowingTranslation = translationState.isShowingTranslation && translatedLyrics != null
        val isUntimedOriginal = parsedLyrics?.isUntimed == true ||
            (parsedLyrics == null && syncedLyrics.isNullOrEmpty())
        val translationNotice = when (translationState.status) {
            LyricsTranslationStatus.DOWNLOADING_MODEL ->
                stringResource(R.string.lyrics_translate_downloading_hint)
            LyricsTranslationStatus.TRANSLATING -> stringResource(R.string.lyrics_translate_busy)
            LyricsTranslationStatus.ALREADY_IN_LANGUAGE -> stringResource(R.string.lyrics_translate_already)
            LyricsTranslationStatus.FAILED -> stringResource(R.string.lyrics_translate_failed)
            LyricsTranslationStatus.TRANSLATED -> if (isShowingTranslation && !isUntimedOriginal) {
                stringResource(R.string.lyrics_translated_line_synced)
            } else {
                null
            }
            LyricsTranslationStatus.IDLE -> null
        }
        val lyricStatusCaption = when (
            resolveLyricStatusCaption(
                parsed = parsedLyrics,
                hasSyncedLines = !syncedLyrics.isNullOrEmpty(),
                hasPlainLyrics = !plainLyrics.isNullOrBlank(),
                isLoading = isLyricsLoading
            )
        ) {
            LyricStatusCaption.UNTIMED -> stringResource(R.string.lyrics_status_static)
            LyricStatusCaption.SYNCED -> stringResource(R.string.lyrics_status_synced)
            LyricStatusCaption.LOADING -> stringResource(R.string.lyrics_status_loading)
            LyricStatusCaption.NONE -> null
        }
        val hasOriginalLyrics = parsedLyrics?.isEmpty == false ||
            !syncedLyrics.isNullOrEmpty() ||
            !plainLyrics.isNullOrBlank()
        val onShareClick: () -> Unit = {
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(
                    Intent.EXTRA_TEXT,
                    context.getString(
                        R.string.player_share_text,
                        uiState.currentSong?.title.orEmpty(),
                        uiState.currentSong?.artist.orEmpty()
                    )
                )
                type = "text/plain"
            }
            context.startActivity(
                Intent.createChooser(shareIntent, context.getString(R.string.player_share_track))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header: small cover, title, artist, sources and close.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(headerHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SongArtworkImage(
                    song = uiState.currentSong,
                    resolvedOnlineUrl = uiState.currentSong?.id?.let { artworkUrls[it] },
                    modifier = Modifier
                        .size(headerCoverSize)
                        .clip(RoundedCornerShape(10.dp)),
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(if (compact) 10.dp else 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.currentSong?.title ?: stringResource(R.string.player_unknown_title),
                        style = headerTitleStyle,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = uiState.currentSong?.artist ?: stringResource(R.string.player_unknown_artist),
                        style = headerArtistStyle,
                        color = contentSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.player_more_options),
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        PlayerOverflowOrder.forEach { item ->
                            when (item) {
                                PlayerOverflowItem.LYRICS_SOURCES -> DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_lyrics_sources)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_lyrics),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showProvidersSheet = true
                                    }
                                )
                                PlayerOverflowItem.EQUALIZER -> DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_chip_equalizer)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Equalizer,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenEffects()
                                    }
                                )
                                PlayerOverflowItem.SLEEP_TIMER -> DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_menu_sleep_timer)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_timer),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showSleepTimerDialog = true
                                    }
                                )
                                PlayerOverflowItem.EDIT_TAGS -> DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_chip_edit_tags)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    enabled = currentSong != null,
                                    onClick = {
                                        showOverflowMenu = false
                                        currentSong?.let(onEditCurrentSong)
                                    }
                                )
                                PlayerOverflowItem.SHARE -> DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_chip_share)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_share),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onShareClick()
                                    }
                                )
                                PlayerOverflowItem.APP_DETAILS -> DropdownMenuItem(
                                    text = { Text(stringResource(R.string.player_menu_app_details)) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_info),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenAbout()
                                    }
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_keyboard_arrow_down),
                        contentDescription = stringResource(R.string.player_collapse),
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(smallGap))

            // Adaptive stage: remaining height drives lyrics or the square cover slot.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (isLyricsModeEnabled) {
                    FullScreenLyricsOverlay(
                        currentSong = uiState.currentSong,
                        parsedLyrics = parsedLyrics,
                        syncedLyrics = syncedLyrics,
                        plainLyrics = plainLyrics,
                        isLoading = isLyricsLoading,
                        lyricsError = lyricsError,
                        currentPositionProvider = currentPositionProvider,
                        contentColor = contentColor,
                        contentSecondary = contentSecondary,
                        dynamicAccentColor = accentColorRole,
                        reducedMotion = reducedMotion,
                        onRetryLyrics = onRetryLyrics,
                        onFetchLyrics = onFetchLyrics,
                        onSeekTo = onSeekTo,
                        providerResults = providerResults,
                        selectedProvider = selectedProvider,
                        translatedLyrics = translatedLyrics,
                        isShowingTranslation = isShowingTranslation,
                        translationNotice = translationNotice,
                        isTranslating = translationState.status == LyricsTranslationStatus.TRANSLATING ||
                            translationState.status == LyricsTranslationStatus.DOWNLOADING_MODEL,
                        translationNoticeIsError = translationState.status == LyricsTranslationStatus.FAILED,
                        lyricStatusCaption = lyricStatusCaption,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        val side = min(maxWidth.value, maxHeight.value).coerceAtLeast(0f).dp
                        Box(
                            modifier = Modifier
                                .size(side)
                                .onGloballyPositioned { coords ->
                                    onArtworkSlotChanged(coords.boundsInRoot())
                                }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(smallGap))

            // Compact chips row: lyrics toggle is first so it is always reachable.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val lyricsToggleDescription = stringResource(
                    if (isLyricsModeEnabled) R.string.player_hide_lyrics else R.string.player_show_lyrics
                )
                PlayerChipOrder.forEach { chip ->
                    when (chip) {
                        PlayerChipKind.LYRICS -> PillChip(
                            icon = painterResource(id = R.drawable.ic_lyrics),
                            label = stringResource(R.string.player_chip_lyrics),
                            isSelected = isLyricsModeEnabled,
                            onClick = {
                                val turningOn = !isLyricsModeEnabled
                                onLyricsModeChanged(turningOn)
                                if (turningOn && parsedLyrics == null && syncedLyrics.isNullOrEmpty() &&
                                    plainLyrics.isNullOrBlank() && !isLyricsLoading
                                ) {
                                    onFetchLyrics()
                                }
                            },
                            contentColor = contentColor,
                            accentColor = accentColorRole,
                            isDark = isDark,
                            modifier = Modifier.semantics {
                                contentDescription = lyricsToggleDescription
                            }
                        )
                        PlayerChipKind.LIKE -> PillChip(
                            icon = painterResource(
                                id = if (uiState.isCurrentSongFavorite) R.drawable.ic_thumbup else R.drawable.ic_outline_thumbup
                            ),
                            label = stringResource(R.string.player_chip_like),
                            isSelected = uiState.isCurrentSongFavorite,
                            onClick = onFavoriteClick,
                            contentColor = contentColor,
                            accentColor = accentColorRole,
                            isDark = isDark
                        )
                        PlayerChipKind.QUEUE -> PillChip(
                            icon = painterResource(id = R.drawable.ic_queue_music),
                            label = stringResource(R.string.player_chip_queue),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.setQueueExpanded(true)
                            },
                            contentColor = contentColor,
                            accentColor = accentColorRole,
                            isDark = isDark
                        )
                        PlayerChipKind.EQUALIZER -> PillChip(
                            icon = Icons.Rounded.Equalizer,
                            label = stringResource(R.string.player_chip_equalizer),
                            onClick = onOpenEffects,
                            contentColor = contentColor,
                            accentColor = accentColorRole,
                            isDark = isDark
                        )
                        PlayerChipKind.EDIT_TAGS -> PillChip(
                            icon = Icons.Rounded.Edit,
                            label = stringResource(R.string.player_chip_edit_tags),
                            enabled = currentSong != null,
                            onClick = { currentSong?.let(onEditCurrentSong) },
                            contentColor = contentColor,
                            accentColor = accentColorRole,
                            isDark = isDark
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(smallGap))

            // Progress with elapsed and total times.
            WavySliderWithLabels(
                currentPositionProvider = currentPositionProvider,
                duration = uiState.duration,
                isPlaying = uiState.isPlaying,
                onSeekTo = onSeekTo,
                dynamicAccentColor = accentColorRole,
                contentColor = contentColor,
                contentSecondary = contentSecondary,
                isDark = isDark,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(smallGap))

            // Bottom bar: circular translate left, transport + large play/pause, share right.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(controlRowHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TranslateActionButton(
                    translationState = translationState,
                    hasLyrics = hasOriginalLyrics,
                    onClick = onTranslateClick,
                    accentColor = accentColorRole,
                    onAccentColor = onAccentColor,
                    contentColor = contentColor,
                    buttonSize = controlIconSize,
                    reducedMotion = reducedMotion
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)
                ) {
                    ControlIconButton(
                        iconRes = R.drawable.ic_shuffle,
                        contentDescription = stringResource(R.string.player_shuffle),
                        onClick = { viewModel.toggleShuffle() },
                        tint = if (isShuffleEnabled) accentColorRole else contentSecondary,
                        containerColor = Color.Transparent,
                        buttonSize = secondaryControlSize
                    )
                    ControlIconButton(
                        iconRes = R.drawable.ic_skip_previous,
                        contentDescription = stringResource(R.string.player_previous),
                        onClick = onPreviousClick,
                        tint = contentColor,
                        containerColor = colorScheme.surfaceContainerHigh,
                        buttonSize = transportControlSize
                    )
                    PlayPauseButton(
                        isPlaying = uiState.isPlaying,
                        onClick = onPlayPauseClick,
                        containerColor = accentColorRole,
                        contentColor = onAccentColor,
                        buttonSize = controlRowHeight
                    )
                    ControlIconButton(
                        iconRes = R.drawable.ic_skip_next,
                        contentDescription = stringResource(R.string.player_next),
                        onClick = onNextClick,
                        tint = contentColor,
                        containerColor = colorScheme.surfaceContainerHigh,
                        buttonSize = transportControlSize
                    )
                    ControlIconButton(
                        iconRes = if (repeatMode == PlayerSharedViewModel.REPEAT_ONE) {
                            R.drawable.ic_repeat_one
                        } else {
                            R.drawable.ic_repeat
                        },
                        contentDescription = stringResource(R.string.player_repeat),
                        onClick = { viewModel.toggleLoopMode() },
                        tint = if (repeatMode != PlayerSharedViewModel.REPEAT_OFF) {
                            accentColorRole
                        } else {
                            contentSecondary
                        },
                        containerColor = Color.Transparent,
                        buttonSize = secondaryControlSize
                    )
                }
                ControlIconButton(
                    iconRes = R.drawable.ic_share,
                    contentDescription = stringResource(R.string.player_chip_share),
                    onClick = onShareClick,
                    tint = contentColor,
                    containerColor = colorScheme.surfaceContainerHigh,
                    buttonSize = controlIconSize
                )
            }
        }

        // --- CUSTOM EMBEDDED SLIDING PLAY QUEUE ---
        SlidingQueueDrawer(
            isQueueExpanded = isQueueExpanded,
            onQueueExpandedChange = { viewModel.setQueueExpanded(it) },
            songList = songList,
            currentSongIndex = currentSongIndex,
            artworkUrls = artworkUrls,
            isShuffleEnabled = isShuffleEnabled,
            repeatMode = repeatMode,
            sleepTimerMode = sleepTimerMode,
            onReorderQueue = { from, to -> viewModel.reorderQueue(from, to) },
            onPlaySongAtIndex = { index -> viewModel.playSongAtIndex(index) },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onToggleLoopMode = { viewModel.toggleLoopMode() },
            onShowSleepTimerDialog = { showSleepTimerDialog = true },
            playerBackgroundColor = uiState.playerBackgroundColor,
            dynamicAccentColor = accentColorRole,
            isDark = isDark
        )

        if (showSleepTimerDialog) {
            SleepTimerBottomSheet(
                onDismissRequest = { showSleepTimerDialog = false },
                sleepTimerEndTime = sleepTimerEndTime,
                sleepTimerMode = sleepTimerMode,
                onStartTimer = { mins -> viewModel.startCustomSleepTimer(mins) },
                onCancelTimer = { viewModel.cancelSleepTimer() },
                onSetEndOfSong = { enable ->
                    if (enable) {
                        viewModel.setSleepTimerMode(PlayerSharedViewModel.SleepTimerMode.END_OF_SONG)
                    } else {
                        viewModel.cancelSleepTimer()
                    }
                }
            )
        }

        if (showProvidersSheet) {
            LyricsProvidersSheet(
                onDismissRequest = { showProvidersSheet = false },
                providerResults = providerResults,
                selectedProvider = selectedProvider,
                onProviderSelected = onProviderSelected,
                onRefindClick = onRetryLyrics
            )
        }
    }
}

private enum class TranslateButtonVisual {
    TRANSLATING,
    TRANSLATED_ACTIVE,
    TRANSLATED_IDLE,
    ALREADY_IN_LANGUAGE,
    FAILED,
    IDLE
}

@Composable
private fun TranslateActionButton(
    translationState: LyricsTranslationState,
    hasLyrics: Boolean,
    onClick: () -> Unit,
    accentColor: Color,
    onAccentColor: Color,
    contentColor: Color,
    buttonSize: Dp,
    reducedMotion: Boolean
) {
    val status = translationState.status
    val isActive = status == LyricsTranslationStatus.TRANSLATED && translationState.isShowingTranslation
    val containerColor = when {
        isActive -> accentColor
        status == LyricsTranslationStatus.TRANSLATING ||
            status == LyricsTranslationStatus.DOWNLOADING_MODEL -> accentColor.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val tint = when {
        isActive -> onAccentColor
        status == LyricsTranslationStatus.FAILED -> MaterialTheme.colorScheme.error
        status == LyricsTranslationStatus.TRANSLATING ||
            status == LyricsTranslationStatus.DOWNLOADING_MODEL -> accentColor
        else -> contentColor
    }
    val enabled = hasLyrics &&
        status != LyricsTranslationStatus.TRANSLATING &&
        status != LyricsTranslationStatus.DOWNLOADING_MODEL &&
        status != LyricsTranslationStatus.ALREADY_IN_LANGUAGE
    val description = when (status) {
        LyricsTranslationStatus.DOWNLOADING_MODEL ->
            stringResource(R.string.lyrics_translate_downloading_model)
        LyricsTranslationStatus.TRANSLATING -> stringResource(R.string.lyrics_translate_busy)
        LyricsTranslationStatus.TRANSLATED -> stringResource(
            if (translationState.isShowingTranslation) {
                R.string.lyrics_translate_show_original
            } else {
                R.string.lyrics_translate_show_again
            }
        )
        LyricsTranslationStatus.ALREADY_IN_LANGUAGE -> stringResource(R.string.lyrics_translate_already)
        LyricsTranslationStatus.FAILED -> stringResource(R.string.lyrics_translate_failed)
        LyricsTranslationStatus.IDLE -> stringResource(R.string.player_chip_translate)
    }
    val visual = when {
        status == LyricsTranslationStatus.TRANSLATING ||
            status == LyricsTranslationStatus.DOWNLOADING_MODEL -> TranslateButtonVisual.TRANSLATING
        status == LyricsTranslationStatus.ALREADY_IN_LANGUAGE -> TranslateButtonVisual.ALREADY_IN_LANGUAGE
        status == LyricsTranslationStatus.FAILED -> TranslateButtonVisual.FAILED
        status == LyricsTranslationStatus.TRANSLATED && translationState.isShowingTranslation ->
            TranslateButtonVisual.TRANSLATED_ACTIVE
        status == LyricsTranslationStatus.TRANSLATED -> TranslateButtonVisual.TRANSLATED_IDLE
        else -> TranslateButtonVisual.IDLE
    }

    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Crossfade(
            targetState = visual,
            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
            label = "TranslateButtonVisual",
            modifier = Modifier.fillMaxSize()
        ) { state ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when (state) {
                    TranslateButtonVisual.TRANSLATING -> {
                        if (reducedMotion) {
                            // Static ring arc when motion is reduced.
                            CircularProgressIndicator(
                                progress = { 0.68f },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp),
                                strokeWidth = 2.5.dp,
                                color = accentColor,
                                trackColor = accentColor.copy(alpha = 0.16f)
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp),
                                strokeWidth = 2.5.dp,
                                color = accentColor,
                                trackColor = accentColor.copy(alpha = 0.16f)
                            )
                        }
                        TranslatingIcon(
                            tint = tint,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.size(buttonSize * 0.42f)
                        )
                    }
                    else -> Icon(
                        painter = painterResource(
                            id = if (state == TranslateButtonVisual.ALREADY_IN_LANGUAGE) {
                                R.drawable.ic_check
                            } else {
                                R.drawable.ic_translate
                            }
                        ),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(buttonSize * 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlIconButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color,
    containerColor: Color,
    buttonSize: Dp
) {
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(buttonSize * 0.55f)
        )
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    buttonSize: Dp
) {
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(
                id = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
            ),
            contentDescription = if (isPlaying) {
                stringResource(R.string.player_pause)
            } else {
                stringResource(R.string.player_play)
            },
            tint = contentColor,
            modifier = Modifier.size(buttonSize * 0.52f)
        )
    }
}
