package com.alexbyxd.sonicflow.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import com.alexbyxd.sonicflow.R
import com.alexbyxd.sonicflow.data.artwork.ArtworkLookup
import com.alexbyxd.sonicflow.data.artwork.ArtworkProvider
import com.alexbyxd.sonicflow.data.db.HistoryEventEntity
import com.alexbyxd.sonicflow.data.db.PlaylistDao
import com.alexbyxd.sonicflow.data.db.PlaylistEntity
import com.alexbyxd.sonicflow.data.lyrics.translate.LyricsTranslationProvider
import com.alexbyxd.sonicflow.data.lyrics.translate.TranslationLanguages
import com.alexbyxd.sonicflow.model.SongItem
import com.alexbyxd.sonicflow.model.toPlaylistSongEntity
import com.alexbyxd.sonicflow.service.AudioPlaybackService
import com.alexbyxd.sonicflow.ui.LanguageSettings
import com.alexbyxd.sonicflow.ui.color.CoverExtraction
import com.alexbyxd.sonicflow.ui.color.CoverPaletteExtractor
import com.alexbyxd.sonicflow.util.FavoritesManager
import com.alexbyxd.sonicflow.util.PlaybackStateManager
import com.alexbyxd.sonicflow.util.PlayerHapticManager
import com.alexbyxd.sonicflow.viewmodel.lyrics.PlayerLyricsStateController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Random
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Premium Kotlin-first ViewModel for SonicFlow.
 * Migrated from legacy Java/LiveData architecture to StateFlow + Coroutines.
 * Optimized for Material 3 Expressive and Media3 integration.
 */
@RequiresApi(Build.VERSION_CODES.Q)
@HiltViewModel
class PlayerSharedViewModel @Inject constructor(
    private val application: Application,
    private val playlistDao: PlaylistDao,
    private val artworkProvider: ArtworkProvider,
    private val translationProvider: LyricsTranslationProvider
) : AndroidViewModel(application) {
    
    val bgScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

    fun cleanupBgScope() {
        bgScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    // Local custom playlists backing flow (OuterTune style). Deliberately not a StateFlow:
    // a synthetic initial empty list would be indistinguishable from a genuinely empty
    // database, so collectors start from their own initial value instead.
    val localPlaylistsFlow: Flow<List<PlaylistEntity>> = playlistDao.getAllPlaylists()

    // Song library state. Declared before the recap flow because the recap
    // combines history events with the local song album ids.
    private val _localSongs = MutableStateFlow<List<SongItem>>(emptyList())
    val localSongs: StateFlow<List<SongItem>> = _localSongs.asStateFlow()

    // Album names for the Biblioteca Álbumes tab. localSongs only carries the
    // albumId, so names are resolved once from MediaStore.Audio.Albums through
    // the same helper the recap uses.
    val libraryAlbumNames: StateFlow<Map<Long, String>> = localSongs
        .map { songs ->
            val ids = songs.map { it.albumId }.filter { it > 0L }.distinct()
            if (ids.isEmpty()) emptyMap() else withContext(Dispatchers.IO) { queryAlbumNames(ids) }
        }
        .stateIn(bgScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // ========== PERSONAL LISTENING ANALYTICS & RECAP MODELS ==========

    data class TopSongStat(
        val songId: String,
        val title: String,
        val artist: String,
        val thumbnailUrl: String?,
        val count: Int
    )

    data class TopArtistStat(
        val artist: String,
        val count: Int,
        val thumbnailUrl: String?
    )

    data class ListeningRecap(
        val totalPlayCount: Int,
        val totalMinutes: Long,
        val topSongs: List<TopSongStat>,
        val topArtists: List<TopArtistStat>,
        val peakMood: String,
        val peakMoodDescription: String,
        val period: RecapPeriod,
        val minutesToday: Long,
        val minutesWeek: Long,
        val minutesMonth: Long,
        val weekDays: List<RecapDay>,
        val streakDays: Int,
        val topArtist: RecapArtistStat?,
        val hourHistogram: RecapHourHistogram,
        val topAlbums: List<RecapAlbumStat>,
        val loopSongs: List<RecapTrackStat>,
        val onceSongs: List<RecapTrackStat>,
        val newArtists: List<RecapNewArtist>,
        val recentSongs: List<RecapRecentSong>
    )

    private val _recapPeriod = MutableStateFlow(RecapPeriod.MONTH)
    val selectedRecapPeriod: StateFlow<RecapPeriod> = _recapPeriod.asStateFlow()

    fun setRecapPeriod(period: RecapPeriod) {
        _recapPeriod.value = period
    }

    // Reactive flow that live-aggregates history records off the main thread.
    // Album names are not stored in the database, so the top albums are looked
    // up in MediaStore.Audio.Albums on an IO thread and unresolved ones dropped.
    // Cold on purpose: a `stateIn` needs an initial value, and that synthetic
    // null would reach HomeRecapContent as the genuinely-empty state and flash
    // the empty CTA while history is still loading. Without it, a collected
    // null means the history flow really emitted no rows.
    val listeningRecapFlow: Flow<ListeningRecap?> = combine(
        playlistDao.getAllHistoryEventsFlow(),
        localSongs,
        _recapPeriod
    ) { events, songs, period -> Triple(events, songs, period) }
        .map { (events, songs, period) ->
            if (events.isEmpty()) return@map null

            val albumIdsBySong = songs.associate { it.id.toString() to it.albumId }
            val recapEvents = events.map { event ->
                RecapEvent(
                    songId = event.songId,
                    title = event.title,
                    artist = event.artist,
                    durationMs = event.duration,
                    timestamp = event.timestamp,
                    thumbnailUrl = event.thumbnailUrl,
                    albumId = albumIdsBySong[event.songId]?.takeIf { it > 0L }
                )
            }

            withContext(Dispatchers.Default) {
                val aggregation = ListeningRecapAggregator.aggregate(recapEvents, period)
                val resolvedAlbums = withContext(Dispatchers.IO) {
                    resolveAlbumNames(aggregation.topAlbums)
                }

                val topSongs = (aggregation.loopSongs + aggregation.onceSongs)
                    .sortedWith(
                        compareByDescending<RecapTrackStat> { it.playCount }
                            .thenByDescending { it.lastPlayedAt }
                    )
                    .map {
                        TopSongStat(
                            songId = it.songId,
                            title = it.title,
                            artist = it.artist,
                            thumbnailUrl = it.thumbnailUrl,
                            count = it.playCount
                        )
                    }

                // R3-001: keep the top-5 artist shelf by grouping the history
                val topArtists = recapEvents
                    .groupBy { it.artist }
                    .map { (artist, list) ->
                        TopArtistStat(
                            artist = artist,
                            count = list.size,
                            thumbnailUrl = list.firstOrNull { !it.thumbnailUrl.isNullOrEmpty() }?.thumbnailUrl
                        )
                    }
                    .sortedByDescending { it.count }
                    .take(5)

                val peakHour = aggregation.hourHistogram.peakHour ?: 12
                val (peakMood, peakMoodDescription) = when (peakHour) {
                    in 5..11 -> "Morning Spark" to "You find your energy in morning melodies."
                    in 12..16 -> "Afternoon Groove" to "Midday rhythms keep you focused and moving."
                    in 17..21 -> "Evening Harmony" to "Winding down with perfect sunset soundtracks."
                    else -> "Midnight Mystique" to "Late night is when your true music flow awakens."
                }

                ListeningRecap(
                    totalPlayCount = aggregation.periodPlayCount,
                    totalMinutes = aggregation.periodMinutes,
                    topSongs = topSongs,
                    topArtists = topArtists,
                    peakMood = peakMood,
                    peakMoodDescription = peakMoodDescription,
                    period = aggregation.period,
                    minutesToday = aggregation.minutesToday,
                    minutesWeek = aggregation.minutesWeek,
                    minutesMonth = aggregation.minutesMonth,
                    weekDays = aggregation.weekDays,
                    streakDays = aggregation.streakDays,
                    topArtist = aggregation.topArtist,
                    hourHistogram = aggregation.hourHistogram,
                    topAlbums = resolvedAlbums,
                    loopSongs = aggregation.loopSongs,
                    onceSongs = aggregation.onceSongs,
                    newArtists = aggregation.newArtists,
                    recentSongs = aggregation.recentSongs
                )
            }
        }

    /**
     * Resolves album ids to album names using MediaStore.Audio.Albums.
     * Runs from a Dispatchers.IO caller; albums without a readable name are
     * omitted so the UI can skip the Top albums card entirely.
     */
    private fun resolveAlbumNames(albums: List<RecapAlbumStat>): List<RecapAlbumStat> {
        if (albums.isEmpty()) return emptyList()
        val names = queryAlbumNames(albums.map { it.albumId }.distinct())
        return albums.mapNotNull { album ->
            val name = names[album.albumId] ?: return@mapNotNull null
            album.copy(name = name)
        }
    }

    /** Queries MediaStore.Audio.Albums for the given ids, omitting unnamed entries. */
    private fun queryAlbumNames(ids: List<Long>): Map<Long, String> {
        if (ids.isEmpty()) return emptyMap()
        val names = HashMap<Long, String>()
        ids.chunked(ALBUM_QUERY_CHUNK_SIZE).forEach { chunk ->
            val selection = "${android.provider.MediaStore.Audio.Albums._ID} IN (${chunk.joinToString(",") { "?" }})"
            val args = chunk.map { it.toString() }.toTypedArray()
            runCatching {
                application.contentResolver.query(
                    android.provider.MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI,
                    arrayOf(
                        android.provider.MediaStore.Audio.Albums._ID,
                        android.provider.MediaStore.Audio.Albums.ALBUM
                    ),
                    selection,
                    args,
                    null
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Albums._ID)
                    val albumCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Albums.ALBUM)
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(albumCol)?.trim()
                        if (!name.isNullOrEmpty()) names[cursor.getLong(idCol)] = name
                    }
                }
            }.onFailure {
                Log.w(TAG, "Could not resolve album names from MediaStore: ${it.message}")
            }
        }
        return names
    }

    private var trackHistoryJob: Job? = null

    private fun trackHistoryForSong(song: SongItem) {
        trackHistoryJob?.cancel()
        trackHistoryJob = bgScope.launch(Dispatchers.IO) {
            try {
                val prefs = appContext.getSharedPreferences("AppSettings", Context.MODE_PRIVATE)
                if (prefs.getBoolean("pause_history", false)) {
                    Log.d("PlayerSharedViewModel", "History tracking is paused, skipping local history logging for: ${song.title}")
                    return@launch
                }

                var accumulatedMs = 0L
                var insertedId: Long? = null
                
                while (true) {
                    delay(1000.milliseconds)
                    if (_isPlaying.value) {
                        accumulatedMs += 1000L
                        
                        if (accumulatedMs >= 2000L) {
                            val calendar = Calendar.getInstance()
                            val hour = calendar.get(Calendar.HOUR_OF_DAY)
                            
                            val historyEvent = HistoryEventEntity(
                                eventId = insertedId ?: 0L,
                                songId = song.id.toString(),
                                title = song.title,
                                artist = song.artist,
                                duration = accumulatedMs,
                                thumbnailUrl = song.thumbnailUrl ?: song.path,
                                timestamp = System.currentTimeMillis(),
                                hourOfDay = hour
                            )
                            val rowId = playlistDao.insertHistoryEvent(historyEvent)
                            if (insertedId == null) {
                                insertedId = rowId
                                Log.d("PlayerSharedViewModel", "Successfully logged initial play event for: ${song.title}")
                            } else {
                                Log.d("PlayerSharedViewModel", "Updated real-time listening duration for ${song.title} to: ${accumulatedMs / 1000}s")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("PlayerSharedViewModel", "Error logging history: ${e.message}")
            }
        }
    }

    fun createLocalPlaylist(title: String) {
        bgScope.launch(Dispatchers.IO) {
            playlistDao.insertPlaylist(PlaylistEntity(title = title))
        }
    }

    fun deleteLocalPlaylist(playlistId: Long) {
        bgScope.launch(Dispatchers.IO) {
            val playlist = playlistDao.getPlaylistById(playlistId)
            if (playlist != null) {
                playlistDao.deletePlaylist(playlist)
                playlistDao.deleteAllSongsInPlaylist(playlistId)
            }
        }
    }

    fun addSongToLocalPlaylist(playlistId: Long, song: SongItem) {
        bgScope.launch(Dispatchers.IO) {
            val count = playlistDao.getSongCountForPlaylistSync(playlistId)
            val entity = song.toPlaylistSongEntity(playlistId, count)
            playlistDao.insertPlaylistSong(entity)
        }
    }

    fun removeSongFromLocalPlaylist(playlistId: Long, songId: String) {
        bgScope.launch(Dispatchers.IO) {
            playlistDao.deletePlaylistSong(playlistId, songId)
        }
    }

    fun getSongsForLocalPlaylist(playlistId: Long) = playlistDao.getSongsForPlaylist(playlistId)

    private val appContext: Context get() = application.applicationContext

    companion object {
        private const val TAG = "PlayerSharedViewModel"
        private const val ARTWORK_PREFETCH_LIMIT = 60
        private const val ALBUM_QUERY_CHUNK_SIZE = 500
        
        const val REPEAT_OFF = 0
        const val REPEAT_ALL = 1
        const val REPEAT_ONE = 2
    }

    private val shuffleRandom = Random()
    private var favoritesManager: FavoritesManager? = null
    @SuppressLint("StaticFieldLeak")
    var audioService: AudioPlaybackService? = null
        set(value) {
            field = value
            _audioServiceState.value = value
            value?.setViewModel(this)
            
            if (value != null) {
                val activeMediaItem = value.player.currentMediaItem
                if (activeMediaItem != null) {
                    val activeSongId = activeMediaItem.mediaId.toLongOrNull()
                    if (activeSongId != null) {
                        val matchedSong = findSongById(activeSongId)
                        if (matchedSong != null && _currentSong.value != matchedSong) {
                            Log.d(TAG, "Service is already playing song: ${matchedSong.title}. Restoring view model state.")
                            _currentSongIndex.value = findSongIndexById(activeSongId)
                            _currentSong.value = matchedSong
                            _songUri.value = matchedSong.contentUri
                            _isPlaybackReady.value = true
                        }
                    }
                } else {
                    // Cold-start warm preloading: when the service connects, immediately
                    // load the restored playback song so pressing Play works instantly
                    val restoredSong = _currentSong.value
                    val restoredUri = _songUri.value
                    val restoredPos = _currentPosition.value.toLong()
                    if (restoredSong != null && restoredUri != null) {
                        if (value.getCurrentSourceUri() != restoredUri) {
                            Log.d(TAG, "Cold-start pre-loading restored song: ${restoredSong.title} at pos $restoredPos")
                            value.loadAudio(restoredUri, restoredPos)
                        } else {
                            Log.d(TAG, "Skipping cold-start pre-loading: song is already active in service")
                        }
                    }
                }
            }
        }

    fun restoreStateFrom(oldVm: PlayerSharedViewModel) {
        Log.d(TAG, "Restoring UI state from old ViewModel instance to prevent memory leak and state wipe.")
        _songList.value = oldVm._songList.value
        _localSongs.value = oldVm._localSongs.value
        _currentSongIndex.value = oldVm._currentSongIndex.value
        _currentSong.value = oldVm._currentSong.value
        _artworkUrls.value = oldVm._artworkUrls.value
        _songUri.value = oldVm._songUri.value
        _isPlaying.value = oldVm._isPlaying.value
        _currentPosition.value = oldVm._currentPosition.value
        _duration.value = oldVm._duration.value
        _isShuffleEnabled.value = oldVm._isShuffleEnabled.value
        _repeatMode.value = oldVm._repeatMode.value
        _isPlayerExpanded.value = oldVm._isPlayerExpanded.value
        _sleepTimerEndTime.value = oldVm._sleepTimerEndTime.value
        _sleepTimerMode.value = oldVm._sleepTimerMode.value
        lyricsController.setLyricsModeEnabled(oldVm.lyricsController.isLyricsModeEnabled.value)
        
        // Preserve any active sleep timer jobs
        this.sleepTimerJob = oldVm.sleepTimerJob
        
        // Ensure UI stays in sync with ExoPlayer if active
        _isPlaybackReady.value = oldVm._isPlaybackReady.value
    }
    var hapticManager: PlayerHapticManager? = null

    // ========== STATEFLOW DEFINITIONS ==========

    private val _songUri = MutableStateFlow<Uri?>(null)
    val songUri: StateFlow<Uri?> = _songUri.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0)
    val currentPosition: StateFlow<Int> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0)
    val duration: StateFlow<Int> = _duration.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _processingProgress = MutableStateFlow(0)
    val processingProgress: StateFlow<Int> = _processingProgress.asStateFlow()

    // Song Library Management
    private val _songList = MutableStateFlow<List<SongItem>>(emptyList())
    val songList: StateFlow<List<SongItem>> = _songList.asStateFlow()

    private val _isQueueExpanded = MutableStateFlow(false)
    val isQueueExpanded: StateFlow<Boolean> = _isQueueExpanded.asStateFlow()
    fun setQueueExpanded(expanded: Boolean) {
        _isQueueExpanded.value = expanded
    }

    // Dynamic blend color extracted from album art — drives the activity-level mini player background
    private val _miniPlayerBlendColor = MutableStateFlow(0)
    val miniPlayerBlendColor: StateFlow<Int> = _miniPlayerBlendColor.asStateFlow()

    private val _bottomNavTranslationY = MutableStateFlow(0f)
    val bottomNavTranslationY: StateFlow<Float> = _bottomNavTranslationY.asStateFlow()
    fun setBottomNavTranslationY(translation: Float) {
        _bottomNavTranslationY.value = translation
    }

    private val _bottomNavHeight = MutableStateFlow(0f)
    val bottomNavHeight: StateFlow<Float> = _bottomNavHeight.asStateFlow()
    fun setBottomNavHeight(height: Float) {
        _bottomNavHeight.value = height
    }

    private val _playerBackgroundColor = MutableStateFlow(0xFF0F0F0F.toInt())
    val playerBackgroundColor: StateFlow<Int> = _playerBackgroundColor.asStateFlow()

    private val _currentSongIndex = MutableStateFlow(-1)
    val currentSongIndex: StateFlow<Int> = _currentSongIndex.asStateFlow()

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _currentSongArtwork = MutableStateFlow<ByteArray?>(null)

    private val _shouldPromptEffects = MutableStateFlow(false)

    private val _effectsRefreshTrigger = MutableStateFlow(false)


    // Lyrics State (Delegated to Controller)
    val lyricsController = PlayerLyricsStateController(TAG)

    // Effects settings
    private val _is8DEnabled = MutableStateFlow(false)
    val is8DEnabled: StateFlow<Boolean> = _is8DEnabled.asStateFlow()

    private val _isBassEnabled = MutableStateFlow(false)
    val isBassEnabled: StateFlow<Boolean> = _isBassEnabled.asStateFlow()

    private val _isReverbEnabled = MutableStateFlow(false)
    val isReverbEnabled: StateFlow<Boolean> = _isReverbEnabled.asStateFlow()

    private val _reverbPreset = MutableStateFlow<Short>(0)
    val reverbPreset: StateFlow<Short> = _reverbPreset.asStateFlow()

    private val _speed8D = MutableStateFlow(0.2f)
    val speed8D: StateFlow<Float> = _speed8D.asStateFlow()

    private val _bassBoost = MutableStateFlow(0)
    val bassBoost: StateFlow<Int> = _bassBoost.asStateFlow()

    // 5-Band Equalizer
    private val _isEqualizerEnabled = MutableStateFlow(false)
    val isEqualizerEnabled: StateFlow<Boolean> = _isEqualizerEnabled.asStateFlow()

    private val _eqBand1 = MutableStateFlow(0) // 60Hz
    private val _eqBand2 = MutableStateFlow(0) // 230Hz
    private val _eqBand3 = MutableStateFlow(0) // 910Hz
    private val _eqBand4 = MutableStateFlow(0) // 3600Hz
    private val _eqBand5 = MutableStateFlow(0) // 14000Hz

    val eqBand1: StateFlow<Int> = _eqBand1.asStateFlow()
    val eqBand2: StateFlow<Int> = _eqBand2.asStateFlow()
    val eqBand3: StateFlow<Int> = _eqBand3.asStateFlow()
    val eqBand4: StateFlow<Int> = _eqBand4.asStateFlow()
    val eqBand5: StateFlow<Int> = _eqBand5.asStateFlow()

    // Loudness Enhancer
    private val _isLoudnessEnabled = MutableStateFlow(false)
    val isLoudnessEnabled: StateFlow<Boolean> = _isLoudnessEnabled.asStateFlow()

    private val _loudnessGain = MutableStateFlow(0) // 0-12 dB
    val loudnessGain: StateFlow<Int> = _loudnessGain.asStateFlow()

    // Balance (L/R)
    private val _balance = MutableStateFlow(0f) // -50.0 to +50.0
    val balance: StateFlow<Float> = _balance.asStateFlow()

    // Playback Speed
    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _isPitchMatched = MutableStateFlow(true)
    val isPitchMatched: StateFlow<Boolean> = _isPitchMatched.asStateFlow()

    // Shuffle & Repeat
    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(REPEAT_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _favoriteSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val favoriteSongIds: StateFlow<Set<Long>> = _favoriteSongIds.asStateFlow()

    // Favorites
    private val _isCurrentSongFavorite = MutableStateFlow(false)
    val isCurrentSongFavorite: StateFlow<Boolean> = _isCurrentSongFavorite.asStateFlow()

    // Resolved online artwork per song id. A separate observable is required because
    // SongItem equality is id-only, so re-assigning a song copy with artwork to a
    // StateFlow is conflated and never reaches the UI.
    private val _artworkUrls = MutableStateFlow<Map<Long, String>>(emptyMap())
    val artworkUrls: StateFlow<Map<Long, String>> = _artworkUrls.asStateFlow()

    // Haptics
    private val _isHapticsEnabled = MutableStateFlow(appContext.getSharedPreferences("AppSettings", Context.MODE_PRIVATE).getBoolean("haptics_enabled", false))
    val isHapticsEnabled: StateFlow<Boolean> = _isHapticsEnabled.asStateFlow()

    // Service Reference
    private val _audioServiceState = MutableStateFlow<AudioPlaybackService?>(null)
    val audioServiceState: StateFlow<AudioPlaybackService?> = _audioServiceState.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    fun setPlayerExpanded(expanded: Boolean) {
        _isPlayerExpanded.value = expanded
    }

    private val _playerExpansionFraction = MutableStateFlow(0f)
    val playerExpansionFraction: StateFlow<Float> = _playerExpansionFraction.asStateFlow()

    fun setPlayerExpansionFraction(fraction: Float) {
        _playerExpansionFraction.value = fraction
    }

    private val _isPlaybackReady = MutableStateFlow(false)
    val isPlaybackReady: StateFlow<Boolean> = _isPlaybackReady.asStateFlow()

    fun setPlaybackReady(ready: Boolean) {
        _isPlaybackReady.value = ready
    }

    // ========== SLEEP TIMER SYSTEM ==========
    enum class SleepTimerMode {
        OFF,
        END_OF_SONG,
        END_OF_QUEUE,
        CUSTOM
    }

    private val _sleepTimerMode = MutableStateFlow(SleepTimerMode.OFF)
    val sleepTimerMode: StateFlow<SleepTimerMode> = _sleepTimerMode.asStateFlow()

    private val _sleepTimerEndTime = MutableStateFlow(0L)
    val sleepTimerEndTime: StateFlow<Long> = _sleepTimerEndTime.asStateFlow()

    private var sleepTimerJob: Job? = null

    fun setSleepTimerMode(mode: SleepTimerMode) {
        _sleepTimerMode.value = mode
        if (mode != SleepTimerMode.CUSTOM) {
            sleepTimerJob?.cancel()
            sleepTimerJob = null
            _sleepTimerEndTime.value = 0L
        }
    }

    fun startCustomSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        _sleepTimerMode.value = SleepTimerMode.CUSTOM
        val endTime = System.currentTimeMillis() + (minutes * 60 * 1000L)
        _sleepTimerEndTime.value = endTime

        sleepTimerJob = bgScope.launch(Dispatchers.Main) {
            while (System.currentTimeMillis() < endTime) {
                delay(1000.milliseconds)
            }
            if (_sleepTimerMode.value == SleepTimerMode.CUSTOM) {
                pauseAudio()
                setSleepTimerMode(SleepTimerMode.OFF)
            }
        }
    }

    fun cancelSleepTimer() {
        setSleepTimerMode(SleepTimerMode.OFF)
    }

    // ========== ONLINE ARTWORK ==========

    private var historySongId: Long? = null

    /**
     * Online artwork is opt-in: with the setting off (the default) no title or artist
     * ever leaves the device, because the provider is never called.
     */
    private fun isOnlineArtworkEnabled(): Boolean =
        appContext.getSharedPreferences("AppSettings", Context.MODE_PRIVATE)
            .getBoolean("online_artwork_enabled", false)

    /**
     * Resolves the online artwork for the song that just started playing. The
     * lookup blocks, so it runs on IO; a miss stays cached in the provider and
     * simply leaves the icon fallback in place.
     */
    private fun resolveCurrentSongArtwork(song: SongItem) {
        if (!isOnlineArtworkEnabled()) return
        if (!song.artworkUrl.isNullOrBlank()) return
        bgScope.launch(Dispatchers.IO) {
            val url = artworkProvider.resolve(song.title, song.artist) ?: return@launch
            Log.d(TAG, "Artwork resolved for ${song.title}: $url")
            withContext(Dispatchers.Main) { applyResolvedArtwork(song.id, url) }
        }
    }

    /**
     * Resolves artwork for an already visible slice of the library in the
     * background and writes the URLs back into the in-memory songs, so scrolling
     * does not flash the placeholder. Cached misses are skipped instead of being
     * retried.
     */
    fun prefetchArtwork(songs: List<SongItem>, limit: Int = ARTWORK_PREFETCH_LIMIT) {
        if (!isOnlineArtworkEnabled()) return
        val targets = songs.asSequence()
            .filter { it.artworkUrl.isNullOrBlank() }
            .distinctBy { it.id }
            .take(limit)
            .toList()
        if (targets.isEmpty()) return
        Log.d(TAG, "Artwork prefetch: ${targets.size} song(s)")
        bgScope.launch(Dispatchers.IO) {
            for (song in targets) {
                // The preference can change while the loop runs: stop before the next
                // lookup instead of finishing a batch the user just opted out of.
                if (!isOnlineArtworkEnabled()) break
                val url = when (val cached = artworkProvider.peek(song.title, song.artist)) {
                    is ArtworkLookup.Found -> cached.url
                    ArtworkLookup.NotFound -> null
                    ArtworkLookup.Unknown -> artworkProvider.resolve(song.title, song.artist)
                } ?: continue
                Log.d(TAG, "Artwork prefetch hit for ${song.title}: $url")
                withContext(Dispatchers.Main) { applyResolvedArtwork(song.id, url) }
            }
        }
    }

    private fun applyResolvedArtwork(songId: Long, url: String) {
        // Store on the in-memory songs: the service, widgets and every non-Compose
        // consumer read artwork straight off the SongItem instance.
        _currentSong.value?.takeIf { it.id == songId }?.artworkUrl = url
        _localSongs.value.forEach { if (it.id == songId) it.artworkUrl = url }
        _songList.value.forEach { if (it.id == songId) it.artworkUrl = url }

        _artworkUrls.value = _artworkUrls.value + (songId to url)
        Log.d(TAG, "Artwork applied to song $songId")

        _currentSong.value?.takeIf { it.id == songId }?.let { current ->
            audioService?.setSongMetadataForSong(current)
            audioService?.updateWidgetState(_isPlaying.value)
        }
    }

    // ========== INITIALIZATION ==========

    init {
        initFavorites(appContext)
        loadLastPlaybackState()
        bgScope.launch(Dispatchers.Main) {
            currentSong.collect { song ->
                if (song != null) {
                    // Load embedded artwork bytes for legacy notification/artwork references
                    val embedded = withContext(Dispatchers.IO) { song.getEmbeddedPicture(appContext) }
                    _currentSongArtwork.value = embedded

                    // One decode of the cover feeds the player gradients and the
                    // app-wide artwork palette the theme reads (S1, S2).
                    when (val cover = CoverPaletteExtractor.extractAndPublish(appContext, song)) {
                        is CoverExtraction.Palette -> {
                            _miniPlayerBlendColor.value = cover.colors.accent
                            _playerBackgroundColor.value = cover.colors.background
                        }

                        CoverExtraction.NoCover -> {
                            val fallback = CoverPaletteExtractor.legacyFallbackColors()
                            _miniPlayerBlendColor.value = fallback.accent
                            _playerBackgroundColor.value = fallback.background
                        }

                        // A cover that cannot be decoded leaves the palette already
                        // on screen in place instead of flashing to the base theme.
                        CoverExtraction.Failed -> Unit
                    }

                    // Artwork state changes re-emit the same song id; only a real
                    // song change starts a new history record.
                    if (historySongId != song.id) {
                        historySongId = song.id
                        trackHistoryForSong(song)
                    }
                } else {
                    historySongId = null
                    _currentSongArtwork.value = null
                    _miniPlayerBlendColor.value = 0
                    _playerBackgroundColor.value = 0xFF0F0F0F.toInt()
                }
            }
        }
        bgScope.launch(Dispatchers.Main) {
            currentSong.collect { song -> song?.let(::resolveCurrentSongArtwork) }
        }
    }

    fun initFavorites(context: Context) {
        if (favoritesManager == null) {
            favoritesManager = FavoritesManager(context)
            refreshFavorites()
        }
    }

    fun refreshFavorites() {
        val ids = favoritesManager?.favoriteIds?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        _favoriteSongIds.value = ids
        _currentSong.value?.let { song ->
            val isFav = ids.contains(song.id)
            _isCurrentSongFavorite.value = isFav
        }
    }

    /**
     * Prime the player with its last persisted memory.
     */
    fun loadLastPlaybackState() {
        bgScope.launch(Dispatchers.IO) {
            val lastSong = PlaybackStateManager.getLastSong(appContext) ?: return@launch
            val lastQueue = PlaybackStateManager.getLastQueue(appContext)
            val lastIndex = PlaybackStateManager.getLastIndex(appContext)
            val lastPos = PlaybackStateManager.getLastPosition(appContext)

            Log.d(TAG, "Loading persisted playback state: ${lastSong.title} at pos $lastPos")

            withContext(Dispatchers.Main) {
                if (lastQueue.isNotEmpty()) {
                    _songList.value = ArrayList(lastQueue)
                    _currentSongIndex.value = lastIndex
                } else {
                    _songList.value = listOf(lastSong)
                    _currentSongIndex.value = 0
                }

                _currentSong.value = lastSong
                _duration.value = lastSong.duration.toInt()
                _currentPosition.value = lastPos.toInt()

                _songUri.value = lastSong.contentUri
            }
        }
    }

    fun savePlaybackState() {
        val song = _currentSong.value ?: return
        val queue = _songList.value
        val idx = _currentSongIndex.value
        val pos = _currentPosition.value

        PlaybackStateManager.saveState(
            appContext,
            song,
            pos.toLong(),
            queue,
            idx
        )
    }

    // ========== SERVICE & MANAGERS ==========


    val isProcessingFlow get() = isProcessing
    val processingProgressFlow get() = processingProgress
    val isEqualizerEnabledFlow get() = isEqualizerEnabled
    val isBassEnabledFlow get() = isBassEnabled
    val isReverbEnabledFlow get() = isReverbEnabled
    val isLoudnessEnabledFlow get() = isLoudnessEnabled
    val is8DEnabledFlow get() = is8DEnabled
    val bassBoostFlow get() = bassBoost
    val reverbPresetFlow get() = reverbPreset
    val loudnessGainFlow get() = loudnessGain
    val balanceFlow get() = balance
    val playbackSpeedFlow get() = playbackSpeed
    val isPitchMatchedFlow get() = isPitchMatched
    val eqBand1Flow get() = eqBand1
    val eqBand2Flow get() = eqBand2
    val eqBand3Flow get() = eqBand3
    val eqBand4Flow get() = eqBand4
    val eqBand5Flow get() = eqBand5
    val songListFlow get() = songList
    val currentSongIndexFlow get() = currentSongIndex
    val isCurrentSongFavoriteFlow get() = isCurrentSongFavorite
    
    // Lyrics delegated flows
    val syncedLyrics get() = lyricsController.syncedLyrics
    val parsedLyrics get() = lyricsController.parsedLyrics
    val plainLyrics get() = lyricsController.plainLyrics
    val isLyricsLoading get() = lyricsController.isLoading
    val lyricsError get() = lyricsController.error
    val isLyricsModeEnabled get() = lyricsController.isLyricsModeEnabled
    val providerResults get() = lyricsController.providerResults
    val selectedProvider get() = lyricsController.selectedProvider
    val translatedLyrics get() = lyricsController.translatedLyrics
    val lyricsTranslationState get() = lyricsController.translationState

    // ========== PLAYBACK CONTROLS ==========

    fun playAudio() {
        audioService?.play()
        PlayerHapticManager.triggerInteractionHaptic(appContext, "haptic_play_pause")
    }
    fun pauseAudio() {
        audioService?.pause()
        PlayerHapticManager.triggerInteractionHaptic(appContext, "haptic_play_pause")
    }
    fun seekTo(position: Int) = audioService?.seekTo(position)
    /**
     * Toggles the favourite of the song identified by [songId], not whichever
     * song happens to be playing.
     */
    fun toggleFavorite(songId: Long) {
        val manager = favoritesManager ?: return

        val newState = !manager.isFavorite(songId)
        manager.setFavorite(songId, newState)
        // Re-derive both the per-row ids the UI queries ([favoriteSongIds]) and the
        // current-song flag from the current song, so toggling another row leaves
        // the playing track's heart untouched.
        refreshFavorites()
        PlayerHapticManager.triggerInteractionHaptic(appContext, "haptic_favorite")

        audioService?.updateWidgetState(_isPlaying.value)
    }

    fun toggleFavorite() {
        val song = _currentSong.value ?: return
        toggleFavorite(song.id)
    }

    fun toggleLoopMode() {
        val nextMode = when (_repeatMode.value) {
            REPEAT_OFF -> REPEAT_ALL
            REPEAT_ALL -> REPEAT_ONE
            else -> REPEAT_OFF
        }
        _repeatMode.value = nextMode
    }

    fun setRepeatMode(mode: Int) {
        val normalizedMode = when (mode) {
            REPEAT_OFF, REPEAT_ALL, REPEAT_ONE -> mode
            else -> REPEAT_OFF
        }
        if (_repeatMode.value != normalizedMode) {
            _repeatMode.value = normalizedMode
        }
    }

    fun updateSongIndexOnly(index: Int) {
        _currentSongIndex.value = index
        if (index in _songList.value.indices) {
            val song = _songList.value[index]
            if (_currentSong.value?.id != song.id) {
                lyricsController.clearForSongChange(song)
            }
            _currentSong.value = song
        }
    }
    fun postIsProcessing(processing: Boolean) {
        _isProcessing.value = processing
    }

    fun triggerEffectsRefresh() {
        _effectsRefreshTrigger.value = !_effectsRefreshTrigger.value
    }
    
    fun retryLyrics() = lyricsController.retryLyrics(appContext, _currentSong.value)

    fun fetchLyrics() = lyricsController.fetchLyrics(appContext, _currentSong.value)

    fun fetchLyricsForCurrentSong() = fetchLyrics()

    fun setLyricsModeEnabled(enabled: Boolean) {
        lyricsController.setLyricsModeEnabled(enabled)
    }

    fun selectLyricsProvider(providerName: String) {
        lyricsController.selectProvider(providerName)
    }

    /**
     * Translates the current song's lyrics into the user's app language on
     * demand. The cache and language gate live in the translation provider;
     * a translated lyric is line-synced only because word timings cannot
     * survive a translation.
     */
    fun translateLyrics() {
        val song = _currentSong.value ?: return
        val source = lyricsController.startTranslation() ?: return
        val mode = LanguageSettings.currentMode(appContext)
        val systemTag = appContext.resources.configuration.locales[0].toLanguageTag()
        val targetLanguage = TranslationLanguages.targetFor(mode, systemTag)
        bgScope.launch(Dispatchers.IO) {
            val result = translationProvider.translate(
                songKey = song.id.toString(),
                lyrics = source,
                targetLanguage = targetLanguage,
                onModelDownload = { downloading ->
                    lyricsController.setModelDownloading(song.id, downloading)
                }
            )
            if (result is com.alexbyxd.sonicflow.data.lyrics.translate.LyricsTranslationResult.Failure) {
                Log.w(TAG, "Lyrics translation failed: ${result.reason} ${result.detail ?: ""}")
            }
            withContext(Dispatchers.Main) {
                lyricsController.finishTranslation(song.id, result)
            }
        }
    }

    fun clearLyricsTranslationCache() {
        translationProvider.clearCache()
    }


    fun setIsPlaying(playing: Boolean) {
        _isPlaying.value = playing
    }

    fun postIsPlaying(playing: Boolean) {
        _isPlaying.value = playing
    }

    fun setCurrentPosition(position: Int) {
        _currentPosition.value = position
    }

    fun setDuration(dur: Int) {
        _duration.value = dur
    }

    // ========== AUDIO EFFECTS ==========

    fun set8DEnabled(enabled: Boolean) {
        if (enabled && _isReverbEnabled.value) {
            setReverbEnabled(false)
        }
        _is8DEnabled.value = enabled
        audioService?.set8DEnabled(enabled)
    }

    fun setBassEnabled(enabled: Boolean) {
        _isBassEnabled.value = enabled
        audioService?.setBassEnabled(enabled)
    }

    fun setBassBoost(boost: Int) {
        _bassBoost.value = boost
        if (audioService != null) {
            if (_isEqualizerEnabled.value && boost > 0) {
                if (_eqBand1.value > 500) setEqBand1(500)
            }
            audioService?.setBassBoost(boost)
        }
    }

    fun setReverbEnabled(enabled: Boolean) {
        if (enabled && _is8DEnabled.value) {
            set8DEnabled(false)
        }
        _isReverbEnabled.value = enabled
        audioService?.setReverbEnabled(enabled)
    }

    fun setReverbPreset(preset: Int) {
        val shortPreset = preset.toShort()
        _reverbPreset.value = shortPreset
        audioService?.setReverbPreset(shortPreset)
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _isEqualizerEnabled.value = enabled
        if (audioService != null) {
            audioService?.setEqualizerEnabled(enabled)
            if (enabled && _isLoudnessEnabled.value) {
                if (_loudnessGain.value > 800) setLoudnessGain(600)
            }
        }
    }

    fun setEqBand1(gainDb: Int) { _eqBand1.value = gainDb; audioService?.setEqBandGain(0, gainDb) }
    fun setEqBand2(gainDb: Int) { _eqBand2.value = gainDb; audioService?.setEqBandGain(1, gainDb) }
    fun setEqBand3(gainDb: Int) { _eqBand3.value = gainDb; audioService?.setEqBandGain(2, gainDb) }
    fun setEqBand4(gainDb: Int) { _eqBand4.value = gainDb; audioService?.setEqBandGain(3, gainDb) }
    fun setEqBand5(gainDb: Int) { _eqBand5.value = gainDb; audioService?.setEqBandGain(4, gainDb) }

    fun setLoudnessEnabled(enabled: Boolean) {
        _isLoudnessEnabled.value = enabled
        audioService?.setLoudnessEnabled(enabled)
    }

    fun setLoudnessGain(gain: Int) {
        _loudnessGain.value = gain
        audioService?.setLoudnessGain(gain)
    }

    fun setBalance(balanceValue: Float) {
        _balance.value = balanceValue
        audioService?.setBalance(balanceValue)
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
        audioService?.setPlaybackSpeed(speed, _isPitchMatched.value)
    }

    fun setPitchMatched(enabled: Boolean) {
        _isPitchMatched.value = enabled
        audioService?.setPlaybackSpeed(_playbackSpeed.value, enabled)
    }

    // ========== LIBRARY MANAGEMENT ==========

    fun setSongList(songs: List<SongItem>) {
        _songList.value = songs
        Log.d(TAG, "Song list updated: ${songs.size} songs")
    }

    fun setLocalSongs(songs: List<SongItem>) {
        _localSongs.value = songs
        // A fresh scan is the natural moment to warm the covers for the first
        // screenful of songs without blocking the main thread.
        prefetchArtwork(songs)
    }

    fun setCurrentSong(song: SongItem?) {
        if (_currentSong.value?.id != song?.id) {
            lyricsController.clearForSongChange(song)
        }
        _currentSong.value = song
    }

    fun playSongAtIndex(index: Int) {
        val songs = _songList.value
        if (index !in songs.indices) {
            Log.w(TAG, "Invalid song index: $index")
            return
        }

        val song = songs[index]

        // Auto-reset 8D
        if (_currentSong.value?.id != song.id) {
            if (_is8DEnabled.value) {
                _is8DEnabled.value = false
                audioService?.set8DEnabled(false)
            }
        }

        _currentSongIndex.value = index
        if (_currentSong.value?.id != song.id) {
            lyricsController.clearForSongChange(song)
        }
        _currentSong.value = song
        _songUri.value = song.contentUri
        _isPlaybackReady.value = false

        if (hasActiveEffects()) {
            _shouldPromptEffects.value = true
        }

        _isCurrentSongFavorite.value = favoritesManager?.isFavorite(song.id) ?: false

        audioService?.let {
            // 1. Start playback immediately
            it.loadAndPlay(song.contentUri)
            
            // 2. Set metadata asynchronously (embedded → MediaStore → online cover)
            it.setSongMetadataForSong(song)
        } ?: run {
            // Service not yet bound — queue for when it connects
            Log.w(TAG, "AudioService not bound yet, song queued for cold-start loading")
        }
        
        savePlaybackState()
    }

    fun findSongById(songId: Long): SongItem? {
        val song = _songList.value.firstOrNull { it.id == songId }
            ?: _localSongs.value.firstOrNull { it.id == songId }
        if (song != null) return song

        val service = audioService ?: return null
        val item = service.player.currentMediaItem ?: return null
        val currentId = item.mediaId.toLongOrNull()
        if (currentId == songId) {
            val title = item.mediaMetadata.title?.toString() ?: appContext.getString(R.string.common_unknown)
            val artist = item.mediaMetadata.artist?.toString() ?: appContext.getString(R.string.artist_unknown)
            return SongItem(
                currentId,
                title,
                artist,
                -1L,
                item.localConfiguration?.uri?.path,
                service.player.duration,
                System.currentTimeMillis() / 1000
            )
        }
        return null
    }

    fun dismissPlayer() {
        _currentSong.value = null
        audioService?.dismissService()
    }

    fun playSong(song: SongItem?) {
        if (song == null) return
        val index = findSongIndexById(song.id)
        if (index != -1) {
            playSongAtIndex(index)
        } else {
            addToQueue(song)
            val newIndex = findSongIndexById(song.id)
            if (newIndex != -1) playSongAtIndex(newIndex)
        }
    }

    fun findSongIndexById(songId: Long): Int = _songList.value.indexOfFirst { it.id == songId }

    fun playNextSong(force: Boolean = false) {
        if (!force) {
            if (_sleepTimerMode.value == SleepTimerMode.END_OF_SONG) {
                pauseAudio()
                setSleepTimerMode(SleepTimerMode.OFF)
                return
            }
            if (_sleepTimerMode.value == SleepTimerMode.END_OF_QUEUE && _currentSongIndex.value == _songList.value.size - 1) {
                pauseAudio()
                setSleepTimerMode(SleepTimerMode.OFF)
                return
            }
        }
        val nextIndex = getNextSongIndex()
        if (nextIndex >= 0) {
            playSongAtIndex(nextIndex)
        } else {
            audioService?.pause()
        }
    }

    fun playPreviousSong() {
        val songs = _songList.value
        if (songs.isEmpty()) return

        // If current position is > 3 seconds, just restart the song
        val pos = _currentPosition.value
        if (pos > 3000) {
            audioService?.seekTo(0)
            return
        }

        val currentIdx = _currentSongIndex.value
        val mode = _repeatMode.value
        val shuffle = _isShuffleEnabled.value
        
        if (shuffle && songs.size > 1) {
            var prev = currentIdx
            while (prev == currentIdx) prev = shuffleRandom.nextInt(songs.size)
            playSongAtIndex(prev)
            return
        }
        
        val prevIndex = currentIdx - 1
        if (prevIndex < 0) {
            if (mode == REPEAT_ALL) {
                playSongAtIndex(songs.size - 1)
            } else {
                audioService?.seekTo(0)
            }
        } else {
            playSongAtIndex(prevIndex)
        }
    }

    fun getNextSongIndex(): Int {
        val songs = _songList.value
        if (songs.isEmpty()) return -1
        
        val currentIdx = _currentSongIndex.value
        val mode = _repeatMode.value
        val shuffle = _isShuffleEnabled.value

        if (mode == REPEAT_ONE) return if (currentIdx >= 0) currentIdx else 0
        if (shuffle && songs.size > 1) {
            var next = currentIdx
            while (next == currentIdx) next = shuffleRandom.nextInt(songs.size)
            return next
        }

        val next = currentIdx + 1
        return if (next >= songs.size) {
            if (mode == REPEAT_ALL) 0 else -1
        } else next
    }

    // ========== QUEUE MANAGEMENT ==========

    fun reorderQueue(fromIndex: Int, toIndex: Int) {
        val songs = _songList.value
        if (fromIndex !in songs.indices || toIndex !in songs.indices) return
        PlayerHapticManager.triggerInteractionHaptic(appContext, "haptic_queue")

        val newList = ArrayList(songs)
        val moved = newList.removeAt(fromIndex)
        newList.add(toIndex, moved)

        when (val currentIdx = _currentSongIndex.value) {
            fromIndex -> {
                _currentSongIndex.value = toIndex
            }
            in (fromIndex + 1)..toIndex -> {
                _currentSongIndex.value = currentIdx - 1
            }
            in toIndex..<fromIndex -> {
                _currentSongIndex.value = currentIdx + 1
            }
        }
        _songList.value = newList
        audioService?.refreshNativeQueue()
    }

    fun addToQueue(song: SongItem) {
        val newList = ArrayList(_songList.value)
        if (newList.none { it.id == song.id }) {
            newList.add(song)
            _songList.value = newList
            audioService?.refreshNativeQueue()
        }
    }

    fun addToQueueNext(song: SongItem) {
        val newList = ArrayList(_songList.value)
        newList.removeAll { it.id == song.id }
        
        val currentIdx = _currentSongIndex.value
        val insertIndex = (if (currentIdx < 0) -1 else currentIdx) + 1
        newList.add(insertIndex.coerceAtMost(newList.size), song)
        
        _songList.value = newList
        _currentSongIndex.value = findSongIndexById(_currentSong.value?.id ?: -1)
        audioService?.refreshNativeQueue()
    }

    // ========== UTILS ==========

    fun hasActiveEffects(): Boolean {
        return _is8DEnabled.value || _isBassEnabled.value || _isEqualizerEnabled.value || 
               _isLoudnessEnabled.value || _isReverbEnabled.value
    }

    fun setIsProcessing(processing: Boolean) { _isProcessing.value = processing }
    fun setProcessingProgress(progress: Int) { _processingProgress.value = progress }
    fun setHapticsEnabled(enabled: Boolean) {
        _isHapticsEnabled.value = enabled
        appContext.getSharedPreferences("AppSettings", Context.MODE_PRIVATE).edit {
            putBoolean("haptics_enabled", enabled)
        }
        hapticManager?.setHapticsEnabled(enabled)
    }
    fun setShuffleEnabled(enabled: Boolean) {
        if (_isShuffleEnabled.value != enabled) {
            _isShuffleEnabled.value = enabled
            audioService?.setShuffleModeEnabled(enabled)
        }
    }
    fun toggleShuffle() {
        setShuffleEnabled(!_isShuffleEnabled.value)
    }


    override fun onCleared() {
        super.onCleared()
        audioService = null
        _audioServiceState.value = null
    }
}
