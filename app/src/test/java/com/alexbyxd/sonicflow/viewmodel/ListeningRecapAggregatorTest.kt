package com.alexbyxd.sonicflow.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ListeningRecapAggregatorTest {

    private val utc = TimeZone.getTimeZone("UTC")

    // Wednesday, 18 March 2026, 12:00 UTC. Current week: Mon 16 - Sun 22.
    private val now = time(2026, 3, 18, 12)

    private fun time(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun event(
        songId: String,
        title: String = "Song $songId",
        artist: String = "Artist $songId",
        at: Long,
        durationMs: Long = 60_000L,
        hourOfDay: Int = Calendar.getInstance(utc).apply { timeInMillis = at }.get(Calendar.HOUR_OF_DAY),
        thumbnailUrl: String? = null,
        albumId: Long? = null
    ) = RecapEvent(
        songId = songId,
        title = title,
        artist = artist,
        durationMs = durationMs,
        timestamp = at,
        hourOfDay = hourOfDay,
        thumbnailUrl = thumbnailUrl,
        albumId = albumId
    )

    private fun aggregate(
        events: List<RecapEvent>,
        period: RecapPeriod,
        nowMillis: Long = now
    ) = ListeningRecapAggregator.aggregate(events, period, nowMillis, utc)

    @Test
    fun `today week and month windows filter minutes by calendar period`() {
        val events = listOf(
            event("today", at = time(2026, 3, 18, 10), durationMs = 2 * 60_000L),
            event("week", at = time(2026, 3, 16, 10), durationMs = 3 * 60_000L),
            event("month", at = time(2026, 3, 5, 10), durationMs = 5 * 60_000L),
            event("old", at = time(2026, 2, 20, 10), durationMs = 7 * 60_000L)
        )

        val today = aggregate(events, RecapPeriod.TODAY)
        val week = aggregate(events, RecapPeriod.WEEK)
        val month = aggregate(events, RecapPeriod.MONTH)

        assertEquals(2L, today.periodMinutes)
        assertEquals(5L, week.periodMinutes)
        assertEquals(10L, month.periodMinutes)

        assertEquals(2L, month.minutesToday)
        assertEquals(5L, month.minutesWeek)
        assertEquals(10L, month.minutesMonth)

        assertEquals("Artist today", today.topArtist?.artist)
        assertEquals("Artist week", week.topArtist?.artist)
        assertEquals("Artist month", month.topArtist?.artist)
    }

    @Test
    fun `weekly activity has seven days with played today and empty states`() {
        val events = listOf(
            event("mon", at = time(2026, 3, 16, 9)),
            event("tue", at = time(2026, 3, 17, 9)),
            event("today", at = time(2026, 3, 18, 9)),
            event("last-sunday", at = time(2026, 3, 15, 9))
        )

        val days = aggregate(events, RecapPeriod.WEEK).weekDays

        assertEquals(7, days.size)
        assertTrue(days[0].hasPlays) // Monday
        assertTrue(days[1].hasPlays) // Tuesday
        assertTrue(days[2].hasPlays) // Wednesday (today)
        assertTrue(days[2].isToday)
        assertFalse(days[0].isToday)
        assertFalse(days[3].hasPlays) // Thursday
        assertFalse(days[6].hasPlays) // Sunday
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), days.map { it.dayIndex })
    }

    @Test
    fun `streak counts consecutive calendar days with plays`() {
        val events = listOf(
            event("d0", at = time(2026, 3, 18, 9)),
            event("d1", at = time(2026, 3, 17, 9)),
            event("d2", at = time(2026, 3, 16, 9)),
            event("broken", at = time(2026, 3, 14, 9))
        )

        assertEquals(3, aggregate(events, RecapPeriod.MONTH).streakDays)
    }

    @Test
    fun `hour histogram has 24 buckets and reports the peak hour with its count`() {
        val events = listOf(
            event("a", at = time(2026, 3, 18, 21)),
            event("b", at = time(2026, 3, 17, 21)),
            event("c", at = time(2026, 3, 16, 21)),
            event("d", at = time(2026, 3, 18, 10)),
            event("e", at = time(2026, 3, 18, 10)),
            event("f", at = time(2026, 3, 18, 3))
        )

        val histogram = aggregate(events, RecapPeriod.MONTH).hourHistogram

        assertEquals(24, histogram.buckets.size)
        assertEquals(3, histogram.buckets[21])
        assertEquals(2, histogram.buckets[10])
        assertEquals(1, histogram.buckets[3])
        assertEquals(21, histogram.peakHour)
        assertEquals(3, histogram.peakCount)
    }

    @Test
    fun `loop contains songs played twice or more and once contains exactly one play`() {
        val events = listOf(
            event("a", at = time(2026, 3, 18, 9)),
            event("a", at = time(2026, 3, 17, 9)),
            event("a", at = time(2026, 3, 16, 9)),
            event("b", at = time(2026, 3, 18, 8)),
            event("b", at = time(2026, 3, 17, 8)),
            event("c", at = time(2026, 3, 18, 7)),
            event("d", at = time(2026, 3, 16, 7))
        )

        val recap = aggregate(events, RecapPeriod.MONTH)

        assertEquals(listOf("a", "b"), recap.loopSongs.map { it.songId })
        assertEquals(listOf(3, 2), recap.loopSongs.map { it.playCount })
        assertEquals(setOf("c", "d"), recap.onceSongs.map { it.songId }.toSet())
        assertTrue(recap.onceSongs.all { it.playCount == 1 })
    }

    @Test
    fun `new artists are those whose first play falls inside the selected period`() {
        val events = listOf(
            event("old1", artist = "Old", at = time(2026, 2, 10, 9)),
            event("old2", artist = "Old", at = time(2026, 3, 10, 9)),
            event("n1", artist = "New early", at = time(2026, 3, 5, 9)),
            event("n2", artist = "New recent", at = time(2026, 3, 17, 9)),
            event("today", artist = "New today", at = time(2026, 3, 18, 9))
        )

        val month = aggregate(events, RecapPeriod.MONTH)
        val week = aggregate(events, RecapPeriod.WEEK)
        val today = aggregate(events, RecapPeriod.TODAY)

        assertFalse(month.newArtists.any { it.artist == "Old" })
        assertTrue(month.newArtists.any { it.artist == "New early" })
        assertTrue(month.newArtists.any { it.artist == "New recent" })
        assertTrue(month.newArtists.any { it.artist == "New today" })

        assertFalse(week.newArtists.any { it.artist == "New early" })
        assertTrue(week.newArtists.any { it.artist == "New recent" })
        assertTrue(week.newArtists.any { it.artist == "New today" })

        assertEquals(listOf("New today"), today.newArtists.map { it.artist })
    }

    @Test
    fun `recent songs are distinct and carry localizable relative time keys`() {
        val events = listOf(
            event("s1", title = "Today song", at = time(2026, 3, 18, 8)),
            event("s1", title = "Today song", at = time(2026, 3, 18, 10)),
            event("s2", title = "Yesterday song", at = time(2026, 3, 17, 20)),
            event("s3", title = "Three days ago", at = time(2026, 3, 15, 10)),
            event("old", title = "Old song", at = time(2026, 2, 1, 10))
        )

        val recent = aggregate(events, RecapPeriod.MONTH).recentSongs

        assertEquals(listOf("s1", "s2", "s3"), recent.map { it.songId })
        assertEquals("today", recent[0].relativeTimeKey)
        assertEquals(0, recent[0].daysAgo)
        assertEquals(time(2026, 3, 18, 10), recent[0].lastPlayedAt)
        assertEquals("yesterday", recent[1].relativeTimeKey)
        assertEquals(1, recent[1].daysAgo)
        assertEquals("days_ago", recent[2].relativeTimeKey)
        assertEquals(3, recent[2].daysAgo)
    }

    @Test
    fun `top artist reports plays minutes distinct songs and growth against previous equal period`() {
        val events = listOf(
            event("a1", artist = "Top", at = time(2026, 3, 18, 9), durationMs = 2 * 60_000L),
            event("a2", artist = "Top", at = time(2026, 3, 17, 9), durationMs = 60_000L),
            event("a1", artist = "Top", at = time(2026, 3, 16, 9), durationMs = 60_000L),
            event("b1", artist = "Other", at = time(2026, 3, 18, 8), durationMs = 60_000L),
            // Previous equal-length window for March 2026 (31 days) starts Jan 29.
            event("a1", artist = "Top", at = time(2026, 2, 10, 9), durationMs = 60_000L),
            event("a2", artist = "Top", at = time(2026, 2, 11, 9), durationMs = 60_000L)
        )

        val top = aggregate(events, RecapPeriod.MONTH).topArtist!!

        assertEquals("Top", top.artist)
        assertEquals(3, top.playCount)
        assertEquals(4L, top.totalMinutes)
        assertEquals(2, top.distinctSongCount)
        assertEquals(50, top.growthPercent)
    }

    @Test
    fun `top albums keep album id play count and last known thumbnail`() {
        val events = listOf(
            event("s1", at = time(2026, 3, 18, 9), albumId = 10, thumbnailUrl = "new.jpg"),
            event("s2", at = time(2026, 3, 17, 9), albumId = 10, thumbnailUrl = "old.jpg"),
            event("s3", at = time(2026, 3, 18, 8), albumId = 20, thumbnailUrl = null)
        )

        val albums = aggregate(events, RecapPeriod.MONTH).topAlbums

        assertEquals(listOf(10L, 20L), albums.map { it.albumId })
        assertEquals(listOf(2, 1), albums.map { it.playCount })
        assertEquals("new.jpg", albums[0].thumbnailUrl)
        assertNull(albums[1].thumbnailUrl)
    }

    @Test
    fun `empty history produces a safe empty aggregation`() {
        val recap = aggregate(emptyList(), RecapPeriod.MONTH)

        assertEquals(0L, recap.minutesToday)
        assertEquals(0L, recap.minutesWeek)
        assertEquals(0L, recap.minutesMonth)
        assertEquals(7, recap.weekDays.size)
        assertTrue(recap.weekDays.all { !it.hasPlays })
        assertTrue(recap.weekDays[2].isToday)
        assertEquals(0, recap.streakDays)
        assertNull(recap.topArtist)
        assertEquals(24, recap.hourHistogram.buckets.size)
        assertTrue(recap.hourHistogram.buckets.all { it == 0 })
        assertNull(recap.hourHistogram.peakHour)
        assertEquals(0, recap.hourHistogram.peakCount)
        assertTrue(recap.topAlbums.isEmpty())
        assertTrue(recap.loopSongs.isEmpty())
        assertTrue(recap.onceSongs.isEmpty())
        assertTrue(recap.newArtists.isEmpty())
        assertTrue(recap.recentSongs.isEmpty())
    }
}
