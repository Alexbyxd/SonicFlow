package com.alexbyxd.sonicflow.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.lyrics.LyricLine
import com.alexbyxd.sonicflow.data.lyrics.LyricsResult
import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import com.alexbyxd.sonicflow.model.SongItem

/**
 * Lyrics layer of the direction-A player. Rendered inside the player's stage
 * (no full-screen background or header of its own), reusing the existing
 * loading/error/provider-selector states and the karaoke/static lyrics
 * composables. The player supplies the dimmed artwork backdrop.
 */
@Composable
internal fun FullScreenLyricsOverlay(
    currentSong: SongItem?,
    parsedLyrics: ParsedLyrics?,
    syncedLyrics: List<LyricLine>?,
    plainLyrics: String?,
    isLoading: Boolean,
    lyricsError: Throwable?,
    currentPositionProvider: () -> Int,
    contentColor: Color,
    contentSecondary: Color,
    dynamicAccentColor: Color,
    reducedMotion: Boolean,
    onRetryLyrics: () -> Unit,
    onFetchLyrics: () -> Unit,
    onSeekTo: (Int) -> Unit,
    providerResults: Map<String, LyricsResult>,
    selectedProvider: String?,
    translatedLyrics: ParsedLyrics? = null,
    isShowingTranslation: Boolean = false,
    translationNotice: String? = null,
    isTranslating: Boolean = false,
    translationNoticeIsError: Boolean = false,
    lyricStatusCaption: String? = null,
    modifier: Modifier = Modifier
) {
    val fallbackParsed = remember(syncedLyrics) {
        syncedLyrics?.takeIf { it.isNotEmpty() }?.let { lines ->
            ParsedLyrics(
                lines = lines,
                isSynced = true,
                isWordByWord = lines.any { it.isWordByWord && it.words.isNotEmpty() }
            )
        }
    }
    val resolved = parsedLyrics ?: fallbackParsed
    val showTranslation = isShowingTranslation && translatedLyrics != null

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when {
            resolved != null && !resolved.isEmpty -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    LyricsStatusHeader(
                        lyricStatusCaption = lyricStatusCaption,
                        translationNotice = translationNotice,
                        isTranslating = isTranslating,
                        translationNoticeIsError = translationNoticeIsError,
                        accentColor = dynamicAccentColor,
                        contentColor = contentColor,
                        contentSecondary = contentSecondary,
                        reducedMotion = reducedMotion
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        if (resolved.isUntimed) {
                            StaticLyricsCompose(
                                lines = resolved.lines.map { it.content },
                                translations = if (showTranslation) {
                                    alignedTranslationContents(resolved, translatedLyrics)
                                } else {
                                    null
                                },
                                contentColor = contentColor,
                                contentSecondary = contentSecondary,
                                reducedMotion = reducedMotion,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            SyncedLyricsCompose(
                                parsed = resolved,
                                translation = if (showTranslation) translatedLyrics else null,
                                currentPositionProvider = currentPositionProvider,
                                onSeekTo = onSeekTo,
                                contentColor = contentColor,
                                contentSecondary = contentSecondary,
                                accentColor = dynamicAccentColor,
                                reducedMotion = reducedMotion,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            !plainLyrics.isNullOrBlank() -> {
                val originalLines = plainLyrics.lines()
                val translatedLines = if (showTranslation) {
                    translatedLyrics.lines
                        .map { it.content }
                        .takeIf { it.size == originalLines.size }
                } else {
                    null
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    LyricsStatusHeader(
                        lyricStatusCaption = lyricStatusCaption,
                        translationNotice = translationNotice,
                        isTranslating = isTranslating,
                        translationNoticeIsError = translationNoticeIsError,
                        accentColor = dynamicAccentColor,
                        contentColor = contentColor,
                        contentSecondary = contentSecondary,
                        reducedMotion = reducedMotion
                    )
                    StaticLyricsCompose(
                        lines = originalLines,
                        translations = translatedLines,
                        contentColor = contentColor,
                        contentSecondary = contentSecondary,
                        reducedMotion = reducedMotion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }

            isLoading -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    LyricsStatusHeader(
                        lyricStatusCaption = lyricStatusCaption,
                        translationNotice = translationNotice,
                        isTranslating = isTranslating,
                        translationNoticeIsError = translationNoticeIsError,
                        accentColor = dynamicAccentColor,
                        contentColor = contentColor,
                        contentSecondary = contentSecondary,
                        reducedMotion = reducedMotion
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        LyricsLoadingState()
                    }
                }
            }

            lyricsError != null -> {
                LyricsErrorState(
                    message = lyricsError.message ?: stringResource(R.string.lyrics_not_found),
                    onRetry = onRetryLyrics
                )
            }

            else -> {
                LyricsErrorState(
                    message = stringResource(R.string.lyrics_not_loaded),
                    onRetry = onFetchLyrics
                )
            }
        }
    }
}

@Composable
private fun LyricsStatusHeader(
    lyricStatusCaption: String?,
    translationNotice: String?,
    isTranslating: Boolean,
    translationNoticeIsError: Boolean,
    accentColor: Color,
    contentColor: Color,
    contentSecondary: Color,
    reducedMotion: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // S21: the lyric-state caption is the single status line right above the
        // lyrics block (it absorbed the old untimed notice inside the static list).
        if (!lyricStatusCaption.isNullOrBlank()) {
            Text(
                text = lyricStatusCaption,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = contentSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp)
            )
        }
        val statusVisible = isTranslating || !translationNotice.isNullOrBlank()
        AnimatedVisibility(
            visible = statusVisible,
            enter = fadeIn(tween(if (reducedMotion) 0 else 200)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(
                    targetState = if (isTranslating) {
                        TRANSLATING_STATUS_KEY
                    } else {
                        translationNotice.orEmpty()
                    },
                    animationSpec = tween(if (reducedMotion) 0 else 240),
                    label = "TranslationStatus"
                ) { state ->
                    when {
                        state == TRANSLATING_STATUS_KEY -> TranslatingStatusPill(
                            label = translationNotice
                                ?: stringResource(R.string.lyrics_translate_busy),
                            accentColor = accentColor,
                            contentColor = contentColor,
                            reducedMotion = reducedMotion
                        )
                        state.isNotBlank() -> Text(
                            text = state,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (translationNoticeIsError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                contentSecondary
                            },
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    CircleShape
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsProvidersSheet(
    onDismissRequest: () -> Unit,
    providerResults: Map<String, LyricsResult>,
    selectedProvider: String?,
    onProviderSelected: (String) -> Unit,
    onRefindClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            ProvidersSelector(
                providerResults = providerResults,
                selectedProvider = selectedProvider,
                onProviderSelected = onProviderSelected,
                onRefindClick = onRefindClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ProvidersSelector(
    providerResults: Map<String, LyricsResult>,
    selectedProvider: String?,
    onProviderSelected: (String) -> Unit,
    onRefindClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val knownProviders = listOf(
        "SyncLRC",
        "Apple Music",
        "Spotify",
        "Musixmatch",
        "LRCLIB",
        "YouTube (Paxsenix)"
    )

    val visibleProviders = knownProviders.filter { provider ->
        val result = providerResults[provider]
        val hasFinished = providerResults.containsKey(provider)
        val hasData = result != null && result.hasLyrics() && result.confidence >= 0f
        !hasFinished || hasData || selectedProvider == provider
    }

    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surfaceContainer = MaterialTheme.colorScheme.surfaceContainer
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.lyrics_sources_title),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = onSurfaceVariant,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            visibleProviders.forEachIndexed { index, provider ->
                val result = providerResults[provider]
                val hasData = result != null && result.hasLyrics() && result.confidence >= 0f
                val isSelected = selectedProvider == provider || (
                    selectedProvider == null && hasData && result == providerResults.values
                        .filter { it.confidence >= 0f }
                        .maxWithOrNull(
                            compareBy<LyricsResult> { it.providerName == "SyncLRC" }
                                .thenBy { it.confidence }
                        )
                    )

                val displayName = when (provider) {
                    "EmbeddedID3" -> stringResource(R.string.lyrics_provider_embedded)
                    else -> provider
                }

                val supportingText = when {
                    result == null -> stringResource(R.string.lyrics_provider_searching)
                    !result.hasLyrics() -> stringResource(R.string.lyrics_provider_no_lyrics)
                    result.isWordByWord -> stringResource(R.string.lyrics_provider_karaoke)
                    result.isSynced -> stringResource(R.string.lyrics_provider_synced)
                    else -> stringResource(R.string.lyrics_provider_plain)
                }

                val shape = getSegmentedShape(index = index, count = visibleProviders.size)
                val itemBgColor = if (isSelected) primaryContainer else surfaceContainer
                val itemContentColor = if (isSelected) onPrimaryContainer else onSurface

                ListItem(
                    selected = isSelected,
                    onClick = { if (hasData) onProviderSelected(provider) },
                    supportingContent = {
                        Text(
                            text = supportingText,
                            color = if (isSelected) onPrimaryContainer else onSurfaceVariant
                        )
                    },
                    leadingContent = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_lyrics),
                            contentDescription = provider,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    trailingContent = {
                        if (isSelected) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_check),
                                contentDescription = stringResource(R.string.lyrics_provider_selected),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = itemBgColor,
                        selectedContainerColor = itemBgColor,
                        contentColor = itemContentColor,
                        selectedContentColor = itemContentColor,
                        leadingContentColor = itemContentColor,
                        selectedLeadingContentColor = itemContentColor,
                        trailingContentColor = itemContentColor,
                        selectedTrailingContentColor = itemContentColor,
                        supportingContentColor = if (isSelected) onPrimaryContainer else onSurfaceVariant,
                        selectedSupportingContentColor = onPrimaryContainer,
                        disabledContainerColor = itemBgColor,
                        disabledContentColor = itemContentColor,
                        disabledLeadingContentColor = itemContentColor,
                        disabledTrailingContentColor = itemContentColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                ) {
                    Text(
                        text = displayName,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onRefindClick,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = primary,
                contentColor = onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_refresh),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.lyrics_provider_search_again),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = onPrimary
                )
            }
        }
    }
}

private fun alignedTranslationContents(
    source: ParsedLyrics,
    translation: ParsedLyrics?
): List<String>? {
    val translatedLines = translation?.lines ?: return null
    if (translatedLines.size != source.lines.size) return null
    return translatedLines.map { it.content }
}

private fun getSegmentedShape(index: Int, count: Int): androidx.compose.ui.graphics.Shape {
    val outer = 24.dp
    val inner = 4.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

private const val TRANSLATING_STATUS_KEY = "\u0000translating"
