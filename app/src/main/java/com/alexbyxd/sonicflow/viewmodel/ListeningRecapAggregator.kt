package com.alexbyxd.sonicflow.viewmodel

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * T7 / S29 — pure Kotlin listening recap aggregation. It has no Android or
 * Compose dependencies so every rule can be exercised in plain JVM tests.
 */
enum class RecapPeriod { TODAY, WEEK, MONTH }

/** Relative time bucket of a recap entry, localized by the UI. */
enum class RecapRelativeTime { TODAY, YESTERDAY, DAYS_AGO }

/** One play event, already mapped from the database row (plus the album id). */
data class RecapEvent(
    val songId: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val timestamp: Long,
    val thumbnailUrl: String? = null,
    val albumId: Long? = null
)

data class RecapDay(
    /** 0 = Monday … 6 = Sunday of the current week. */
    val dayIndex: Int,
    val hasPlays: Boolean,
    val isToday: Boolean,
    val playCount: Int
)

data class RecapArtistStat(
    val artist: String,
    val playCount: Int,
    val totalMinutes: Long,
    val distinctSongCount: Int,
    /** Percentage change against the previous equal-length window; 100 when there is no baseline. */
    val growthPercent: Int,
    val thumbnailUrl: String?,
    /** Most recent song id of the artist, used by the UI to resolve its cover. */
    val songId: String? = null
)

data class RecapHourHistogram(
    val buckets: List<Int>,
    val peakHour: Int?,
    val peakCount: Int
)

data class RecapAlbumStat(
    val albumId: Long,
    val playCount: Int,
    val thumbnailUrl: String?,
    /** Filled by the ViewModel after resolving MediaStore.Audio.Albums; null in the pure layer. */
    val name: String? = null
)

data class RecapTrackStat(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val playCount: Int,
    val lastPlayedAt: Long
)

data class RecapNewArtist(
    val artist: String,
    val firstPlayedAt: Long,
    val daysAgo: Int,
    /** Localized by the UI; [daysAgo] carries the distance for [RecapRelativeTime.DAYS_AGO]. */
    val relativeTime: RecapRelativeTime,
    val thumbnailUrl: String?
)

data class RecapRecentSong(
    val songId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val lastPlayedAt: Long,
    val daysAgo: Int,
    /** Localized by the UI; [daysAgo] carries the distance for [RecapRelativeTime.DAYS_AGO]. */
    val relativeTime: RecapRelativeTime
)

data class RecapAggregation(
    val period: RecapPeriod,
    val minutesToday: Long,
    val minutesWeek: Long,
    val minutesMonth: Long,
    val weekDays: List<RecapDay>,
    /** Consecutive days with plays ending today or, when today has no plays, yesterday; any earlier gap ends it. */
    val streakDays: Int,
    val topArtist: RecapArtistStat?,
    val hourHistogram: RecapHourHistogram,
    val topAlbums: List<RecapAlbumStat>,
    val loopSongs: List<RecapTrackStat>,
    val onceSongs: List<RecapTrackStat>,
    val newArtists: List<RecapNewArtist>,
    val recentSongs: List<RecapRecentSong>,
    val periodPlayCount: Int,
    val periodMinutes: Long
)

object ListeningRecapAggregator {

    fun aggregate(
        events: List<RecapEvent>,
        period: RecapPeriod,
        now: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): RecapAggregation {
        val todayStart = startOfDay(now, timeZone)
        val weekStart = startOfWeek(now, timeZone)
        val monthStart = startOfMonth(now, timeZone)

        val selectedWindow = when (period) {
            RecapPeriod.TODAY -> PeriodWindow(todayStart, addDays(todayStart, 1, timeZone))
            RecapPeriod.WEEK -> PeriodWindow(weekStart, addDays(weekStart, 7, timeZone))
            RecapPeriod.MONTH -> PeriodWindow(monthStart, addMonths(monthStart, 1, timeZone))
        }
        val previousWindow = selectedWindow.previousEqualLength()

        val todayEvents = events.filter { it.timestamp in todayStart until addDays(todayStart, 1, timeZone) }
        val weekEvents = events.filter { it.timestamp in weekStart until addDays(weekStart, 7, timeZone) }
        val monthEvents = events.filter { it.timestamp in monthStart until addMonths(monthStart, 1, timeZone) }
        val periodEvents = events.filter { it.timestamp in selectedWindow.start until selectedWindow.endExclusive }
        val previousEvents = events.filter { it.timestamp in previousWindow.start until previousWindow.endExclusive }

        val dayCounts = events.groupingBy { dayKey(it.timestamp, timeZone) }.eachCount()
        val todayKey = dayKey(now, timeZone)
        val weekDays = (0..6).map { index ->
            val dayStart = addDays(weekStart, index, timeZone)
            val key = dayKey(dayStart, timeZone)
            RecapDay(
                dayIndex = index,
                hasPlays = (dayCounts[key] ?: 0) > 0,
                isToday = key == todayKey,
                playCount = dayCounts[key] ?: 0
            )
        }

        val streakDays = computeStreak(dayCounts, now, timeZone)
        val hourHistogram = buildHourHistogram(periodEvents, timeZone)
        val topArtist = buildTopArtist(periodEvents, previousEvents, events)
        val albums = buildTopAlbums(periodEvents)
        val tracks = buildTrackStats(periodEvents)
        val recentSongs = buildRecentSongs(periodEvents, now, timeZone)
        val newArtists = buildNewArtists(events, selectedWindow, now, timeZone)

        return RecapAggregation(
            period = period,
            minutesToday = totalMinutes(todayEvents),
            minutesWeek = totalMinutes(weekEvents),
            minutesMonth = totalMinutes(monthEvents),
            weekDays = weekDays,
            streakDays = streakDays,
            topArtist = topArtist,
            hourHistogram = hourHistogram,
            topAlbums = albums,
            loopSongs = tracks.filter { it.playCount >= 2 }
                .sortedWith(compareByDescending<RecapTrackStat> { it.playCount }
                    .thenByDescending { it.lastPlayedAt }
                    .thenBy { it.title }),
            onceSongs = tracks.filter { it.playCount == 1 }
                .sortedWith(compareByDescending<RecapTrackStat> { it.lastPlayedAt }
                    .thenBy { it.title }
                    .thenBy { it.songId }),
            newArtists = newArtists,
            recentSongs = recentSongs,
            periodPlayCount = periodEvents.size,
            periodMinutes = totalMinutes(periodEvents)
        )
    }

    private data class PeriodWindow(val start: Long, val endExclusive: Long) {
        fun previousEqualLength(): PeriodWindow {
            val length = endExclusive - start
            return PeriodWindow(start - length, start)
        }
    }

    private fun totalMinutes(events: List<RecapEvent>): Long =
        events.sumOf { it.durationMs.coerceAtLeast(0L) } / 60_000L

    private fun buildHourHistogram(
        events: List<RecapEvent>,
        timeZone: TimeZone
    ): RecapHourHistogram {
        val buckets = MutableList(24) { 0 }
        for (event in events) {
            val hour = Calendar.getInstance(timeZone).apply { timeInMillis = event.timestamp }
                .get(Calendar.HOUR_OF_DAY)
            buckets[hour]++
        }
        val peakCount = buckets.maxOrNull() ?: 0
        val peakHour = if (peakCount > 0) buckets.indexOf(peakCount) else null
        return RecapHourHistogram(buckets = buckets, peakHour = peakHour, peakCount = peakCount)
    }

    /**
     * Latest event in [events] carrying a non-blank thumbnail URL.
     *
     * When no event in [events] has a usable cover and [fallback] is passed, the search
     * continues in [fallback], which is the broader history scope (for example all history
     * when the selected period has no cover for the artist).
     */
    private fun latestCoverUrl(
        events: List<RecapEvent>,
        fallback: List<RecapEvent> = emptyList()
    ): String? =
        events.sortedByDescending { it.timestamp }
            .firstOrNull { !it.thumbnailUrl.isNullOrBlank() }
            ?.thumbnailUrl
            ?: fallback.sortedByDescending { it.timestamp }
                .firstOrNull { !it.thumbnailUrl.isNullOrBlank() }
                ?.thumbnailUrl

    private fun buildTopArtist(
        periodEvents: List<RecapEvent>,
        previousEvents: List<RecapEvent>,
        allEvents: List<RecapEvent>
    ): RecapArtistStat? {
        if (periodEvents.isEmpty()) return null
        val previousCounts = previousEvents.groupingBy { it.artist }.eachCount()
        return periodEvents.groupBy { it.artist }
            .map { (artist, artistEvents) ->
                val playCount = artistEvents.size
                val previous = previousCounts[artist] ?: 0
                val coverUrl = latestCoverUrl(
                    artistEvents,
                    fallback = allEvents.filter { it.artist == artist }
                )
                val latest = artistEvents.maxByOrNull { it.timestamp }
                RecapArtistStat(
                    artist = artist,
                    playCount = playCount,
                    totalMinutes = totalMinutes(artistEvents),
                    distinctSongCount = artistEvents.map { it.songId }.distinct().size,
                    growthPercent = growthPercent(playCount, previous),
                    thumbnailUrl = coverUrl,
                    songId = latest?.songId
                )
            }
            .sortedWith(
                compareByDescending<RecapArtistStat> { it.playCount }
                    .thenByDescending { it.totalMinutes }
                    .thenByDescending { it.distinctSongCount }
                    .thenBy { it.artist }
            )
            .firstOrNull()
    }

    private fun growthPercent(current: Int, previous: Int): Int = when {
        previous == 0 -> if (current == 0) 0 else 100
        else -> ((current - previous) * 100.0 / previous).roundToInt()
    }

    private fun buildTopAlbums(periodEvents: List<RecapEvent>): List<RecapAlbumStat> =
        periodEvents.filter { (it.albumId ?: 0L) > 0L }
            .groupBy { it.albumId!! }
            .map { (albumId, events) ->
                RecapAlbumStat(
                    albumId = albumId,
                    playCount = events.size,
                    thumbnailUrl = latestCoverUrl(events)
                )
            }
            .sortedWith(
                compareByDescending<RecapAlbumStat> { it.playCount }
                    .thenBy { it.albumId }
            )

    private fun buildTrackStats(periodEvents: List<RecapEvent>): List<RecapTrackStat> =
        periodEvents.groupBy { it.songId }
            .map { (songId, events) ->
                val latest = events.maxByOrNull { it.timestamp }!!
                RecapTrackStat(
                    songId = songId,
                    title = latest.title,
                    artist = latest.artist,
                    thumbnailUrl = latestCoverUrl(events),
                    playCount = events.size,
                    lastPlayedAt = latest.timestamp
                )
            }

    private fun buildRecentSongs(
        periodEvents: List<RecapEvent>,
        now: Long,
        timeZone: TimeZone
    ): List<RecapRecentSong> =
        periodEvents.groupBy { it.songId }
            .map { (songId, events) ->
                val latest = events.maxByOrNull { it.timestamp }!!
                val (relativeTime, daysAgo) = relativeTime(latest.timestamp, now, timeZone)
                RecapRecentSong(
                    songId = songId,
                    title = latest.title,
                    artist = latest.artist,
                    thumbnailUrl = latestCoverUrl(events),
                    lastPlayedAt = latest.timestamp,
                    daysAgo = daysAgo,
                    relativeTime = relativeTime
                )
            }
            .sortedWith(compareByDescending<RecapRecentSong> { it.lastPlayedAt }.thenBy { it.title })

    private fun buildNewArtists(
        allEvents: List<RecapEvent>,
        window: PeriodWindow,
        now: Long,
        timeZone: TimeZone
    ): List<RecapNewArtist> {
        if (allEvents.isEmpty()) return emptyList()
        return allEvents.groupBy { it.artist }
            .mapNotNull { (artist, events) ->
                val firstPlayedAt = events.minOf { it.timestamp }
                if (firstPlayedAt < window.start || firstPlayedAt >= window.endExclusive) {
                    return@mapNotNull null
                }
                val (relativeTime, daysAgo) = relativeTime(firstPlayedAt, now, timeZone)
                RecapNewArtist(
                    artist = artist,
                    firstPlayedAt = firstPlayedAt,
                    daysAgo = daysAgo,
                    relativeTime = relativeTime,
                    thumbnailUrl = latestCoverUrl(events)
                )
            }
            .sortedWith(compareByDescending<RecapNewArtist> { it.firstPlayedAt }.thenBy { it.artist })
    }

    /**
     * Counts consecutive days with plays ending today.
     *
     * A play-free current day is tolerated: when today has no plays the count starts at
     * yesterday, so a streak that ended yesterday still counts. Any earlier gap ends it.
     */
    private fun computeStreak(dayCounts: Map<Int, Int>, now: Long, timeZone: TimeZone): Int {
        var cursor = startOfDay(now, timeZone)
        if ((dayCounts[dayKey(cursor, timeZone)] ?: 0) == 0) {
            cursor = addDays(cursor, -1, timeZone)
        }
        var streak = 0
        while ((dayCounts[dayKey(cursor, timeZone)] ?: 0) > 0) {
            streak++
            cursor = addDays(cursor, -1, timeZone)
        }
        return streak
    }

    private fun relativeTime(
        timestamp: Long,
        now: Long,
        timeZone: TimeZone
    ): Pair<RecapRelativeTime, Int> {
        val start = startOfDay(timestamp, timeZone)
        val today = startOfDay(now, timeZone)
        val days = daysBetween(start, today, timeZone)
        return when {
            days <= 0 -> RecapRelativeTime.TODAY to 0
            days == 1 -> RecapRelativeTime.YESTERDAY to 1
            else -> RecapRelativeTime.DAYS_AGO to days
        }
    }

    private fun daysBetween(earlierStart: Long, laterStart: Long, timeZone: TimeZone): Int {
        if (laterStart <= earlierStart) return 0
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = earlierStart }
        var days = 0
        while (calendar.timeInMillis < laterStart) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            days++
        }
        return days
    }

    private fun startOfDay(timestamp: Long, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun startOfWeek(timestamp: Long, timeZone: TimeZone): Long {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = startOfDay(timestamp, timeZone) }
        // Calendar.SUNDAY = 1 … Calendar.SATURDAY = 7. Weeks start on Monday.
        val daysFromMonday = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
        calendar.add(Calendar.DAY_OF_YEAR, -daysFromMonday)
        return calendar.timeInMillis
    }

    private fun startOfMonth(timestamp: Long, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = timestamp
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun addDays(timestamp: Long, days: Int, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = timestamp
            add(Calendar.DAY_OF_YEAR, days)
        }.timeInMillis

    private fun addMonths(timestamp: Long, months: Int, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = timestamp
            add(Calendar.MONTH, months)
        }.timeInMillis

    private fun dayKey(timestamp: Long, timeZone: TimeZone): Int {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = timestamp }
        return calendar.get(Calendar.YEAR) * 1000 + calendar.get(Calendar.DAY_OF_YEAR)
    }
}
