package com.alexbyxd.sonicflow.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.lyrics.LyricLine
import com.alexbyxd.sonicflow.data.lyrics.LyricWord
import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import com.alexbyxd.sonicflow.ui.theme.GoogleSansFlexNonRounded

/**
 * Direction A karaoke lyrics list.
 *
 * Synced lines read as three states (S18): the active line is the brightest
 * text role and fills word by word with the artwork-theme accent when the
 * source carries word timings, the lines already sung are the dimmest and the
 * ones still to come sit in between. Untimed lyrics use [StaticLyricsCompose]
 * instead.
 */
private data class LyricDisplayLine(
    val line: LyricLine,
    val translation: String?
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SyncedLyricsCompose(
    parsed: ParsedLyrics,
    currentPositionProvider: () -> Int,
    onSeekTo: (Int) -> Unit,
    contentColor: Color,
    contentSecondary: Color,
    accentColor: Color,
    reducedMotion: Boolean,
    translation: ParsedLyrics? = null,
    modifier: Modifier = Modifier
) {
    // Interlude markers are only timing gaps, not sung text. When a translation
    // is present each original line keeps its translation in the same item so
    // the pair is laid out and scrolled as one block.
    val displayLines = remember(parsed.lines, translation?.lines) {
        val translatedLines = translation?.lines?.takeIf { it.size == parsed.lines.size }
        parsed.lines.mapIndexedNotNull { originalIndex, line ->
            if (line.isInterlude) {
                null
            } else {
                LyricDisplayLine(
                    line = line,
                    translation = translatedLines
                        ?.getOrNull(originalIndex)
                        ?.content
                        ?.takeIf { it.isNotBlank() }
                )
            }
        }
    }
    if (displayLines.isEmpty()) return

    val displayOriginalLines = remember(displayLines) { displayLines.map { it.line } }
    val listState = rememberLazyListState()

    val activeIndex by remember(displayLines) {
        derivedStateOf {
            binarySearchActiveIndex(displayOriginalLines, currentPositionProvider())
        }
    }

    // Follow the active line smoothly, unless the user reduced motion.
    androidx.compose.runtime.LaunchedEffect(activeIndex, reducedMotion, displayLines.size) {
        if (reducedMotion || activeIndex < 0) return@LaunchedEffect
        if (!listState.isScrollInProgress) {
            listState.animateScrollToItem(activeIndex.coerceIn(0, displayLines.lastIndex))
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val topPadding = (maxHeight * 0.34f).coerceIn(12.dp, 220.dp)
        val bottomPadding = (maxHeight * 0.46f).coerceIn(16.dp, 260.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.Start,
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = topPadding,
                bottom = bottomPadding
            )
        ) {
            itemsIndexed(
                items = displayLines,
                key = { index, item -> "${item.line.startTimeMs}_$index" }
            ) { index, item ->
                val line = item.line
                val nextLineStart = displayLines.getOrNull(index + 1)?.line?.startTimeMs
                LyricLineItem(
                    line = line,
                    translation = item.translation,
                    state = lyricLineState(index, activeIndex),
                    currentPositionProvider = currentPositionProvider,
                    nextLineStartMs = nextLineStart,
                    contentColor = contentColor,
                    contentSecondary = contentSecondary,
                    accentColor = accentColor,
                    reducedMotion = reducedMotion,
                    onClick = {
                        onSeekTo(
                            line.startTimeMs.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                        )
                    },
                    modifier = if (reducedMotion) Modifier else Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun LyricLineItem(
    line: LyricLine,
    translation: String?,
    state: LyricLineState,
    currentPositionProvider: () -> Int,
    nextLineStartMs: Long?,
    contentColor: Color,
    contentSecondary: Color,
    accentColor: Color,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // S18: past, active and upcoming lines are three different washes of the
    // theme's text colour (see LyricLinePalette), cross-faded between states.
    // S12: size, weight and padding are constant across the three states, so
    // the transition is colour only and the list never re-measures.
    val surfaceColor = MaterialTheme.colorScheme.surface
    val stateSpec = if (reducedMotion) {
        tween<Color>(durationMillis = 0)
    } else {
        tween(durationMillis = 420, easing = FastOutSlowInEasing)
    }
    val baseColor by animateColorAsState(
        targetValue = Color(
            LyricLinePalette.original(contentColor.toArgb(), surfaceColor.toArgb(), state)
        ),
        animationSpec = stateSpec,
        label = "LyricLineState"
    )
    val translationColor by animateColorAsState(
        targetValue = Color(
            LyricLinePalette.translation(contentSecondary.toArgb(), surfaceColor.toArgb(), state)
        ),
        animationSpec = stateSpec,
        label = "LyricTranslationState"
    )

    val isActive = state == LyricLineState.ACTIVE
    val originalWeight = if (translation != null) FontWeight.Bold else FontWeight.SemiBold
    val style = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = GoogleSansFlexNonRounded,
        fontSize = 20.sp,
        lineHeight = 27.sp,
        fontWeight = originalWeight,
        textAlign = TextAlign.Start,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )

    val isKaraokeLine = isActive && line.isWordByWord && line.words.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val originalText: @Composable () -> Unit = {
            if (isKaraokeLine) {
                // S19: the sweep chases the playback position without reading it
                // in composition — the animated value is consumed in the draw
                // phase only, so a playing karaoke line never recomposes (the
                // full player stays composed while the catalogue is on screen).
                val sweep = remember { Animatable(0f) }
                val positionState = rememberUpdatedState(currentPositionProvider)
                LaunchedEffect(isKaraokeLine, reducedMotion) {
                    if (!isKaraokeLine) return@LaunchedEffect
                    sweep.snapTo(positionState.value().toFloat())
                    snapshotFlow { positionState.value() }.collect { raw ->
                        val target = raw.toFloat()
                        if (reducedMotion) {
                            sweep.snapTo(target)
                        } else {
                            sweep.animateTo(
                                targetValue = target,
                                animationSpec = tween(durationMillis = 180, easing = LinearEasing)
                            )
                        }
                    }
                }
                KaraokeText(
                    text = line.content,
                    style = style,
                    baseColor = baseColor,
                    fillColor = accentColor,
                    words = line.words,
                    positionProvider = { sweep.value.toLong() },
                    lineStartMs = line.startTimeMs,
                    nextLineStartMs = nextLineStartMs,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = line.content,
                    style = style,
                    color = baseColor,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            originalText()
            AnimatedVisibility(
                visible = translation != null,
                enter = fadeIn(tween(if (reducedMotion) 0 else 220)),
                exit = fadeOut(tween(if (reducedMotion) 0 else 140))
            ) {
                val translationText = translation ?: return@AnimatedVisibility
                Text(
                    text = translationText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GoogleSansFlexNonRounded,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Start,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = translationColor,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun KaraokeText(
    text: String,
    style: TextStyle,
    baseColor: Color,
    fillColor: Color,
    words: List<LyricWord>,
    positionProvider: () -> Long,
    lineStartMs: Long,
    nextLineStartMs: Long?,
    modifier: Modifier = Modifier
) {
    var textLayout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val fillPath = remember { Path() }

    Box(modifier = modifier) {
        Text(
            text = text,
            style = style,
            color = baseColor,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
            onTextLayout = { textLayout = it }
        )
        Text(
            text = text,
            style = style,
            color = fillColor,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    val layout = textLayout ?: return@drawWithContent
                    buildFillPath(
                        path = fillPath,
                        layout = layout,
                        words = words,
                        positionMs = positionProvider(),
                        lineStartMs = lineStartMs,
                        nextLineStartMs = nextLineStartMs
                    )
                    clipPath(fillPath) {
                        this@drawWithContent.drawContent()
                    }
                }
        )
    }
}

private fun buildFillPath(
    path: Path,
    layout: TextLayoutResult,
    words: List<LyricWord>,
    positionMs: Long,
    lineStartMs: Long,
    nextLineStartMs: Long?
) {
    path.reset()
    val textLength = layout.layoutInput.text.length
    if (textLength == 0) return

    words.forEachIndexed { index, word ->
        val startChar = word.charRange.first.coerceIn(0, textLength - 1)
        val endChar = word.charRange.last.coerceIn(startChar, textLength - 1)
        val wordStart = word.absoluteStartTimeMs
        val wordEnd = effectiveWordEndMs(word, index, words, lineStartMs, nextLineStartMs)
        val progress = when {
            positionMs <= wordStart -> 0f
            positionMs >= wordEnd -> 1f
            else -> ((positionMs - wordStart).toFloat() / (wordEnd - wordStart).toFloat())
                .coerceIn(0f, 1f)
        }
        if (progress <= 0f) return@forEachIndexed

        val startLine = layout.getLineForOffset(startChar)
        val endLine = layout.getLineForOffset(endChar)

        for (lineIndex in startLine..endLine) {
            val lineStartChar = layout.getLineStart(lineIndex)
            val lineEndChar = (layout.getLineEnd(lineIndex) - 1).coerceAtLeast(lineStartChar)
            val segmentStart = maxOf(startChar, lineStartChar)
            val segmentEnd = minOf(endChar, lineEndChar)
            if (segmentEnd < segmentStart) continue

            val startBox = layout.getBoundingBox(segmentStart)
            val endBox = layout.getBoundingBox(segmentEnd)
            val left = startBox.left
            val fullRight = endBox.right
            if (fullRight <= left) continue

            val right = if (lineIndex < endLine || progress >= 1f) {
                fullRight
            } else {
                left + (fullRight - left) * progress
            }
            val top = minOf(startBox.top, endBox.top)
            val bottom = maxOf(startBox.bottom, endBox.bottom)
            if (right > left) {
                path.addRect(Rect(left, top, right, bottom))
            }
        }
    }
}

private fun effectiveWordEndMs(
    word: LyricWord,
    wordIndex: Int,
    words: List<LyricWord>,
    lineStartMs: Long,
    nextLineStartMs: Long?
): Long {
    val start = word.absoluteStartTimeMs
    val declaredEnd = word.endTimeMs
    if (isUsableEnd(start, declaredEnd)) return declaredEnd

    val nextWordStart = words.getOrNull(wordIndex + 1)?.absoluteStartTimeMs
    if (nextWordStart != null && isUsableEnd(start, nextWordStart)) return nextWordStart
    if (nextLineStartMs != null && isUsableEnd(start, nextLineStartMs)) return nextLineStartMs
    if (lineStartMs + 800L > start) return maxOf(start + 400L, lineStartMs + 800L)
    return start + 800L
}

/**
 * A duration is usable only when it is finite and short enough to be a real
 * word/line span. `Long.MAX_VALUE` is the parser's open-ended marker and must
 * never become a huge sweep duration.
 */
private fun isUsableEnd(startMs: Long, endMs: Long): Boolean {
    if (endMs <= startMs || endMs == Long.MAX_VALUE) return false
    val delta = endMs - startMs
    return delta in 1L..60_000L
}

private data class StaticLyricRow(
    val original: String,
    val translation: String?
)

@Composable
internal fun StaticLyricsCompose(
    lines: List<String>,
    contentColor: Color,
    contentSecondary: Color,
    translations: List<String>? = null,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val visibleRows = remember(lines, translations) {
        val alignedTranslations = translations?.takeIf { it.size == lines.size }
        lines.mapIndexedNotNull { index, line ->
            if (line.isBlank()) {
                null
            } else {
                StaticLyricRow(
                    original = line,
                    translation = alignedTranslations
                        ?.getOrNull(index)
                        ?.takeIf { it.isNotBlank() }
                )
            }
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.lyrics_status_static),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentSecondary,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visibleRows) { row ->
                if (row.translation == null) {
                    Text(
                        text = row.original,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = GoogleSansFlexNonRounded,
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Start
                        ),
                        color = contentColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = row.original,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = GoogleSansFlexNonRounded,
                                fontSize = 21.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Start
                            ),
                            color = contentColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(tween(if (reducedMotion) 0 else 220))
                        ) {
                            Text(
                                text = row.translation,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = GoogleSansFlexNonRounded,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.Normal,
                                    textAlign = TextAlign.Start
                                ),
                                color = contentSecondary.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LyricsErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry) {
            Text(stringResource(R.string.lyrics_retry), color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
internal fun LyricsLoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

private fun binarySearchActiveIndex(
    lines: List<LyricLine>,
    currentPosition: Int
): Int {
    if (lines.isEmpty()) return -1

    var lo = 0
    var hi = lines.lastIndex
    var result = -1

    while (lo <= hi) {
        val mid = (lo + hi) / 2
        val itemStartTime = lines[mid].startTimeMs

        when {
            itemStartTime <= currentPosition -> {
                result = mid
                lo = mid + 1
            }
            else -> hi = mid - 1
        }
    }

    return result
}
