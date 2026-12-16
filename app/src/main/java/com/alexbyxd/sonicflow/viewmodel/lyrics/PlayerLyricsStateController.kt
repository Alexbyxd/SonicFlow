package com.alexbyxd.sonicflow.viewmodel.lyrics

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.lyrics.LrcParser
import com.alexbyxd.sonicflow.data.lyrics.LyricLine
import com.alexbyxd.sonicflow.data.lyrics.LyricsFetchMessage
import com.alexbyxd.sonicflow.data.lyrics.LyricsRepository
import com.alexbyxd.sonicflow.data.lyrics.LyricsResult
import com.alexbyxd.sonicflow.data.lyrics.LyricsState
import com.alexbyxd.sonicflow.data.lyrics.ParsedLyrics
import com.alexbyxd.sonicflow.data.lyrics.translate.LyricsTranslationResult
import com.alexbyxd.sonicflow.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Handles lyrics state, fetch, and retry flows for player view models.
 * Kotlin + StateFlow implementation for modern reactive architecture.
 */
class PlayerLyricsStateController(private val logTag: String) {
    private var activeLyricsSongId: Long? = null

    private val _syncedLyrics = MutableStateFlow<List<LyricLine>?>(null)
    val syncedLyrics: StateFlow<List<LyricLine>?> = _syncedLyrics.asStateFlow()

    /** Timing-explicit parse result shared with the karaoke player (T1/T3). */
    private val _parsedLyrics = MutableStateFlow<ParsedLyrics?>(null)
    val parsedLyrics: StateFlow<ParsedLyrics?> = _parsedLyrics.asStateFlow()

    private val _plainLyrics = MutableStateFlow<String?>(null)
    val plainLyrics: StateFlow<String?> = _plainLyrics.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<Throwable?>(null)
    val error: StateFlow<Throwable?> = _error.asStateFlow()

    // Lyrics are visible by default inside the player (S1).
    private val _isLyricsModeEnabled = MutableStateFlow(true)
    val isLyricsModeEnabled: StateFlow<Boolean> = _isLyricsModeEnabled.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsState.IDLE)
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)

    private val _providerResults = MutableStateFlow<Map<String, LyricsResult>>(emptyMap())
    val providerResults: StateFlow<Map<String, LyricsResult>> = _providerResults.asStateFlow()

    private val _selectedProvider = MutableStateFlow<String?>(null)
    val selectedProvider: StateFlow<String?> = _selectedProvider.asStateFlow()

    private val _translatedLyrics = MutableStateFlow<ParsedLyrics?>(null)
    val translatedLyrics: StateFlow<ParsedLyrics?> = _translatedLyrics.asStateFlow()

    private val _translationState = MutableStateFlow(LyricsTranslationState())
    val translationState: StateFlow<LyricsTranslationState> = _translationState.asStateFlow()

    val shouldShowLyrics: Boolean get() = _isLyricsModeEnabled.value

    fun setLyricsModeEnabled(enabled: Boolean) {
        _isLyricsModeEnabled.value = enabled
    }

    fun clearForSongChange(song: SongItem? = null) {
        activeLyricsSongId = song?.id
        _syncedLyrics.value = null
        _plainLyrics.value = null
        _parsedLyrics.value = null
        _error.value = null
        _isLoading.value = false
        _lyricsState.value = LyricsState.IDLE
        _statusMessage.value = null
        _providerResults.value = emptyMap()
        _selectedProvider.value = null
        resetTranslation()
    }

    fun fetchLyrics(context: Context, song: SongItem?) {
        if (song == null) return

        val repository = LyricsRepository.getInstance(context)
        activeLyricsSongId = song.id
        repository.cancelCurrent()

        // Reset state
        _lyricsState.value = LyricsState.IDLE
        _syncedLyrics.value = null
        _plainLyrics.value = null
        _parsedLyrics.value = null
        _error.value = null
        _providerResults.value = emptyMap()
        _selectedProvider.value = null
        resetTranslation()

        setLyricsState(LyricsState.FETCHING)
        _statusMessage.value = context.getString(R.string.lyrics_status_searching_for_lyrics)

        repository.fetchLyrics(
            song.title,
            song.artist,
            null,
            song.duration,
            song.path,
            createCallback(
                requestSongId = song.id,
                keepExistingLyricsOnNotFound = true,
                instrumentalMessageRes = R.string.lyrics_error_instrumental,
                logUpgrades = true,
                context = context.applicationContext
            )
        )
    }

    fun retryLyrics(context: Context, song: SongItem?) {
        if (song == null) return

        activeLyricsSongId = song.id

        // Reset state
        _syncedLyrics.value = null
        _plainLyrics.value = null
        _parsedLyrics.value = null
        _error.value = null
        _lyricsState.value = LyricsState.IDLE
        _providerResults.value = emptyMap()
        _selectedProvider.value = null
        resetTranslation()

        setLyricsState(LyricsState.FETCHING)
        _statusMessage.value = context.getString(R.string.lyrics_status_retrying_sources)

        LyricsRepository.getInstance(context).retryLyrics(
            song.title,
            song.artist,
            null,
            song.duration,
            song.path,
            createCallback(
                requestSongId = song.id,
                keepExistingLyricsOnNotFound = false,
                instrumentalMessageRes = R.string.lyrics_error_instrumental,
                logUpgrades = false,
                context = context.applicationContext
            )
        )
    }

    fun selectProvider(providerName: String) {
        val result = _providerResults.value[providerName]
        if (result != null && result.hasLyrics()) {
            resetTranslation()
            _selectedProvider.value = providerName
            applyLyricsResult(result)
            _lyricsState.value = LyricsState.SUCCESS
            _error.value = null
        }
    }

    /**
     * Handles a tap on the translate control:
     * - idle/failed with lyrics: returns the source lyric so the caller can translate it;
     * - translated: toggles between translated and original lyric without a request;
     * - translating/already in language: does nothing and returns `null`.
     */
    fun startTranslation(): ParsedLyrics? {
        val current = _translationState.value
        when (current.status) {
            LyricsTranslationStatus.TRANSLATING,
            LyricsTranslationStatus.DOWNLOADING_MODEL,
            LyricsTranslationStatus.ALREADY_IN_LANGUAGE -> return null
            LyricsTranslationStatus.TRANSLATED -> {
                if (_translatedLyrics.value != null) {
                    _translationState.value = current.copy(
                        isShowingTranslation = !current.isShowingTranslation
                    )
                    return null
                }
            }
            LyricsTranslationStatus.IDLE,
            LyricsTranslationStatus.FAILED -> Unit
        }
        val source = currentSourceLyrics() ?: return null
        _translationState.value = LyricsTranslationState(
            status = LyricsTranslationStatus.TRANSLATING
        )
        return source
    }

    /**
     * S28: mirrors the model download window reported by the translation
     * source so the player can show that a one-time download is happening.
     * Ignored when no translation is in flight or when the callback belongs
     * to a song that is no longer the active lyrics request.
     */
    fun setModelDownloading(songId: Long, downloading: Boolean) {
        if (!isActiveLyricsRequest(songId)) return
        val current = _translationState.value
        if (current.status != LyricsTranslationStatus.TRANSLATING &&
            current.status != LyricsTranslationStatus.DOWNLOADING_MODEL
        ) {
            return
        }
        val target = if (downloading) {
            LyricsTranslationStatus.DOWNLOADING_MODEL
        } else {
            LyricsTranslationStatus.TRANSLATING
        }
        if (current.status == target) return
        _translationState.value = current.copy(status = target)
    }

    fun finishTranslation(songId: Long, result: LyricsTranslationResult) {
        if (!isActiveLyricsRequest(songId)) return
        when (result) {
            is LyricsTranslationResult.Translated -> {
                _translatedLyrics.value = result.lyrics
                _translationState.value = LyricsTranslationState(
                    status = LyricsTranslationStatus.TRANSLATED,
                    isShowingTranslation = true,
                    sourceLanguage = result.sourceLanguage
                )
            }
            is LyricsTranslationResult.AlreadyInLanguage -> {
                _translatedLyrics.value = null
                _translationState.value = LyricsTranslationState(
                    status = LyricsTranslationStatus.ALREADY_IN_LANGUAGE,
                    isShowingTranslation = false,
                    sourceLanguage = result.language
                )
            }
            is LyricsTranslationResult.Failure -> {
                _translatedLyrics.value = null
                _translationState.value = LyricsTranslationState(
                    status = LyricsTranslationStatus.FAILED,
                    isShowingTranslation = false,
                    failureReason = result.reason
                )
            }
        }
    }

    private fun resetTranslation() {
        _translatedLyrics.value = null
        _translationState.value = LyricsTranslationState()
    }

    private fun currentSourceLyrics(): ParsedLyrics? {
        val parsed = _parsedLyrics.value
        if (parsed != null && !parsed.isEmpty) return parsed
        val synced = _syncedLyrics.value
        if (!synced.isNullOrEmpty()) {
            return ParsedLyrics(
                lines = synced,
                isSynced = true,
                isWordByWord = synced.any { it.isWordByWord && it.words.isNotEmpty() }
            )
        }
        val plain = _plainLyrics.value
        if (!plain.isNullOrBlank()) {
            return LrcParser.parseResult(plain).takeIf { !it.isEmpty }
        }
        return null
    }

    fun determineBestResult(results: Map<String, LyricsResult>): LyricsResult? {
        val candidates = results.values

        // First priority: Karaoke (word-by-word)
        val karaokeCandidates = candidates.filter { it.isWordByWord }
        if (karaokeCandidates.isNotEmpty()) {
            return karaokeCandidates.maxWithOrNull(
                compareBy<LyricsResult> { it.providerName == "SyncLRC" }
                    .thenBy { it.confidence }
            )
        }

        // Second priority: Synced
        val syncedCandidates = candidates.filter { it.isSynced }
        if (syncedCandidates.isNotEmpty()) {
            return syncedCandidates.maxByOrNull { it.confidence }
        }

        // Third priority: Plain lyrics
        val plainCandidates = candidates.filter { !it.isSynced && !it.isWordByWord && !it.isInstrumental }
        if (plainCandidates.isNotEmpty()) {
            return plainCandidates.maxByOrNull { it.confidence }
        }

        // Fourth priority: Instrumental
        return candidates.firstOrNull { it.isInstrumental }
    }

    private fun createCallback(
        requestSongId: Long,
        keepExistingLyricsOnNotFound: Boolean,
        @StringRes instrumentalMessageRes: Int,
        logUpgrades: Boolean,
        context: Context
    ): LyricsRepository.ExtendedLyricsCallback {
        return object : LyricsRepository.ExtendedLyricsCallback {
            override fun onLyricsFound(result: LyricsResult) {
                if (!isActiveLyricsRequest(requestSongId)) return

                if (_selectedProvider.value == null) {
                    applyLyricsResult(result)
                    _lyricsState.value = LyricsState.SUCCESS
                    _isLoading.value = false
                    _error.value = null
                    _statusMessage.value = context.getString(
                        R.string.lyrics_status_from_provider,
                        result.providerName
                    )
                }
            }

            override fun onLyricsUpgraded(betterResult: LyricsResult) {
                if (!isActiveLyricsRequest(requestSongId)) return

                val upgradedSynced = betterResult.syncedLyrics
                if (_selectedProvider.value == null && !upgradedSynced.isNullOrEmpty()) {
                    applySyncedLyrics(upgradedSynced)
                    _lyricsState.value = LyricsState.SUCCESS
                    if (logUpgrades) {
                        _statusMessage.value = context.getString(
                            R.string.lyrics_status_upgraded_from_provider,
                            betterResult.providerName
                        )
                        Log.d(logTag, "Lyrics upgraded to synced from ${betterResult.providerName}")
                    }
                }
            }

            override fun onLyricsNotFound(reason: String) {
                onLyricsNotFoundMessage(LyricsMessageResources.resourceIdForLegacyText(reason))
            }

            override fun onLyricsNotFound(reason: LyricsFetchMessage) {
                onLyricsNotFoundMessage(LyricsMessageResources.resourceIdFor(reason))
            }

            private fun onLyricsNotFoundMessage(@StringRes messageRes: Int) {
                if (!isActiveLyricsRequest(requestSongId)) return

                if (keepExistingLyricsOnNotFound && hasLyricsData()) return

                if (_syncedLyrics.value.isNullOrEmpty() && _plainLyrics.value.isNullOrEmpty()) {
                    _lyricsState.value = LyricsState.FAILED
                    _isLoading.value = false
                    _error.value = Exception(context.getString(messageRes))
                    _statusMessage.value = null
                }
            }

            override fun onInstrumental() {
                if (!isActiveLyricsRequest(requestSongId)) return

                if (_syncedLyrics.value.isNullOrEmpty() && _plainLyrics.value.isNullOrEmpty()) {
                    _lyricsState.value = LyricsState.FAILED
                    _isLoading.value = false
                    _error.value = Exception(context.getString(instrumentalMessageRes))
                    _statusMessage.value = null
                }
            }

            override fun onSearchStatus(message: String) {
                onLocalizedSearchStatus(LyricsMessageResources.resourceIdForLegacyText(message))
            }

            override fun onSearchStatus(message: LyricsFetchMessage) {
                onLocalizedSearchStatus(LyricsMessageResources.resourceIdFor(message))
            }

            private fun onLocalizedSearchStatus(@StringRes messageRes: Int) {
                if (!isActiveLyricsRequest(requestSongId)) return

                _statusMessage.value = context.getString(messageRes)
            }

            override fun onProviderResult(providerName: String, result: LyricsResult?) {
                if (!isActiveLyricsRequest(requestSongId)) return

                val currentMap = _providerResults.value.toMutableMap()
                if (result != null) {
                    currentMap[providerName] = result
                } else {
                    currentMap[providerName] = LyricsResult(providerName = providerName, confidence = -1f)
                }
                _providerResults.value = currentMap

                if (_selectedProvider.value == null) {
                    val best = determineBestResult(currentMap)
                    if (best != null && best.hasLyrics()) {
                        applyLyricsResult(best)
                        _lyricsState.value = LyricsState.SUCCESS
                        _error.value = null
                    } else if (best != null && best.isInstrumental) {
                        _syncedLyrics.value = null
                        _plainLyrics.value = null
                        _parsedLyrics.value = null
                        _lyricsState.value = LyricsState.FAILED
                        _error.value = Exception(context.getString(instrumentalMessageRes))
                    }
                }
            }
        }
    }

    private fun isActiveLyricsRequest(requestSongId: Long): Boolean {
        return activeLyricsSongId == requestSongId
    }

    private fun applySyncedLyrics(raw: String) {
        val parsed = LrcParser.parseResult(raw)
        if (parsed.isEmpty) {
            _parsedLyrics.value = null
            _syncedLyrics.value = null
            _plainLyrics.value = raw
            return
        }
        _parsedLyrics.value = parsed
        if (parsed.isSynced) {
            _syncedLyrics.value = parsed.lines
            _plainLyrics.value = null
        } else {
            // Content that looked synced but carried no real timestamps stays static (T1).
            _syncedLyrics.value = null
            _plainLyrics.value = raw
        }
    }

    private fun applyLyricsResult(result: LyricsResult) {
        resetTranslation()
        val rawSynced = result.syncedLyrics
        val rawPlain = result.plainLyrics
        if (!rawSynced.isNullOrEmpty()) {
            applySyncedLyrics(rawSynced)
        } else if (!rawPlain.isNullOrEmpty()) {
            val parsed = LrcParser.parseResult(rawPlain)
            _syncedLyrics.value = null
            _plainLyrics.value = rawPlain
            _parsedLyrics.value = parsed.takeIf { !it.isEmpty }
        }
    }

    private fun hasLyricsData(): Boolean {
        val synced = _syncedLyrics.value
        val plain = _plainLyrics.value
        return !synced.isNullOrEmpty() || !plain.isNullOrEmpty()
    }

    private fun setLyricsState(newState: LyricsState) {
        val current = _lyricsState.value
        if (!current.canTransitionTo(newState)) {
            Log.w(logTag, "Invalid lyrics state transition: $current -> $newState. Blocked.")
            return
        }
        _lyricsState.value = newState
        _isLoading.value = newState.isLoading
    }
}
