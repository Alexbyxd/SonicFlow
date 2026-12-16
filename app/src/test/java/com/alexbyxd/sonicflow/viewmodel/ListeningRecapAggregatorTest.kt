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

    private fun timeIn(
        zone: TimeZone,
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 12,
        minute: Int = 0
    ): Long =
        Calendar.getInstance(zone).apply {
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
        thumbnailUrl: String? = null,
        albumId: Long? = null
    ) = RecapEvent(
        songId = songId,
        title = title,
        artist = artist,
        durationMs = durationMs,
        timestamp = at,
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
    fun `streak keeps counting yesterday when today has no plays`() {
        val events = listOf(
            event("yesterday", at = time(2026, 3, 17, 9)),
            event("day-before-yesterday", at = time(2026, 3, 16, 9))
        )

        val recap = aggregate(events, RecapPeriod.MONTH)

        assertFalse(recap.weekDays[2].hasPlays) // Wednesday (today) is play-free
        assertEquals(2, recap.streakDays)
    }

    @Test
    fun `streak ends at a gap before yesterday when today has no plays`() {
        val events = listOf(
            event("yesterday", at = time(2026, 3, 17, 9)),
            event("three-days-ago", at = time(2026, 3, 15, 9))
        )

        assertEquals(1, aggregate(events, RecapPeriod.MONTH).streakDays)
    }

    @Test
    fun `streak ends at a gap between today and an earlier day`() {
        val events = listOf(
            event("today", at = time(2026, 3, 18, 9)),
            event("day-before-yesterday", at = time(2026, 3, 16, 9))
        )

        assertEquals(1, aggregate(events, RecapPeriod.MONTH).streakDays)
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
    fun `hour histogram derives the hour from timestamp using the aggregator timezone`() {
        val buenosAires = TimeZone.getTimeZone("America/Argentina/Buenos_Aires")
        // 2026-03-18 02:00 UTC is 2026-03-17 23:00 in Buenos Aires (UTC-3).
        val event = event("a", at = time(2026, 3, 18, 2))

        val utcRecap = ListeningRecapAggregator.aggregate(listOf(event), RecapPeriod.MONTH, now, utc)
        val localRecap =
            ListeningRecapAggregator.aggregate(listOf(event), RecapPeriod.MONTH, now, buenosAires)

        assertEquals(1, utcRecap.hourHistogram.buckets[2])
        assertEquals(2, utcRecap.hourHistogram.peakHour)
        assertEquals(1, localRecap.hourHistogram.buckets[23])
        assertEquals(23, localRecap.hourHistogram.peakHour)
    }

    @Test
    fun `hour histogram places a timestamp at local midnight in local hour zero`() {
        val buenosAires = TimeZone.getTimeZone("America/Argentina/Buenos_Aires")
        // 2026-03-18 03:00 UTC is 2026-03-18 00:00 in Buenos Aires (UTC-3).
        val event = event("a", at = time(2026, 3, 18, 3, 0))

        val utcRecap = ListeningRecapAggregator.aggregate(listOf(event), RecapPeriod.MONTH, now, utc)
        val localRecap =
            ListeningRecapAggregator.aggregate(listOf(event), RecapPeriod.MONTH, now, buenosAires)

        assertEquals(1, utcRecap.hourHistogram.buckets[3])
        assertEquals(3, utcRecap.hourHistogram.peakHour)
        assertEquals(1, localRecap.hourHistogram.buckets[0])
        assertEquals(0, localRecap.hourHistogram.buckets[3])
        assertEquals(0, localRecap.hourHistogram.peakHour)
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
    fun `recent songs are distinct and carry typed relative time buckets`() {
        val events = listOf(
            event("s1", title = "Today song", at = time(2026, 3, 18, 8)),
            event("s1", title = "Today song", at = time(2026, 3, 18, 10)),
            event("s2", title = "Yesterday song", at = time(2026, 3, 17, 20)),
            event("s3", title = "Three days ago", at = time(2026, 3, 15, 10)),
            event("old", title = "Old song", at = time(2026, 2, 1, 10))
        )

        val recent = aggregate(events, RecapPeriod.MONTH).recentSongs

        assertEquals(listOf("s1", "s2", "s3"), recent.map { it.songId })
        assertEquals(RecapRelativeTime.TODAY, recent[0].relativeTime)
        assertEquals(0, recent[0].daysAgo)
        assertEquals(time(2026, 3, 18, 10), recent[0].lastPlayedAt)
        assertEquals(RecapRelativeTime.YESTERDAY, recent[1].relativeTime)
        assertEquals(1, recent[1].daysAgo)
        assertEquals(RecapRelativeTime.DAYS_AGO, recent[2].relativeTime)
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

    @Test
    fun `once songs keep a deterministic order when last played timestamps match`() {
        val first = event("1", title = "Alpha", at = time(2026, 3, 18, 9))
        val second = event("2", title = "Beta", at = time(2026, 3, 18, 9))
        val third = event("3", title = "Beta", at = time(2026, 3, 18, 9))

        val forward = aggregate(listOf(first, second, third), RecapPeriod.MONTH)
            .onceSongs.map { it.songId }
        val reversed = aggregate(listOf(third, second, first), RecapPeriod.MONTH)
            .onceSongs.map { it.songId }

        assertEquals(listOf("1", "2", "3"), forward)
        assertEquals(forward, reversed)
    }

    @Test
    fun `non UTC offset zone uses local calendar days for today and relative time`() {
        val buenosAires = TimeZone.getTimeZone("America/Argentina/Buenos_Aires")
        // 2026-03-18 02:00 UTC is 2026-03-17 23:00 in Buenos Aires (UTC-3).
        val nowUtc = time(2026, 3, 18, 2)
        // 2026-03-17 23:00 UTC is 2026-03-17 20:00 in Buenos Aires.
        val events = listOf(
            event("local-today", at = time(2026, 3, 17, 23), durationMs = 2 * 60_000L)
        )

        val local = ListeningRecapAggregator.aggregate(events, RecapPeriod.MONTH, nowUtc, buenosAires)
        val utcRecap = aggregate(events, RecapPeriod.MONTH, nowMillis = nowUtc)

        assertEquals(2L, local.minutesToday)
        assertEquals(0L, utcRecap.minutesToday)
        assertEquals(RecapRelativeTime.TODAY, local.recentSongs.single().relativeTime)
        assertEquals(0, local.recentSongs.single().daysAgo)
        assertEquals(RecapRelativeTime.YESTERDAY, utcRecap.recentSongs.single().relativeTime)
        assertEquals(1, utcRecap.recentSongs.single().daysAgo)
        // 2026-03-17 is Tuesday: Monday-start week index 1 vs Wednesday index 2 in UTC.
        assertTrue(local.weekDays[1].isToday)
        assertTrue(local.weekDays[1].hasPlays)
        assertFalse(local.weekDays[2].isToday)
        assertTrue(utcRecap.weekDays[2].isToday)
        assertEquals(1, local.streakDays)
    }

    @Test
    fun `DST spring forward keeps local calendar days and relative time across the transition`() {
        val newYork = TimeZone.getTimeZone("America/New_York")
        // 2026-03-08 12:00 local, after the 02:00 -> 03:00 spring-forward.
        val nowLocal = timeIn(newYork, 2026, 3, 8, 12)
        val beforeMidnight = timeIn(newYork, 2026, 3, 7, 23, 30)
        val afterMidnight = timeIn(newYork, 2026, 3, 8, 0, 30)
        val afterJump = timeIn(newYork, 2026, 3, 8, 3, 30)
        val events = listOf(
            event("before-midnight", at = beforeMidnight, durationMs = 60_000L),
            event("after-midnight", at = afterMidnight, durationMs = 2 * 60_000L),
            event("after-jump", at = afterJump, durationMs = 3 * 60_000L)
        )

        val recap = ListeningRecapAggregator.aggregate(events, RecapPeriod.WEEK, nowLocal, newYork)

        assertEquals(5L, recap.minutesToday) // 2 + 3 minutes on Sunday 8 March local
        assertEquals(6L, recap.periodMinutes)
        assertEquals(2, recap.streakDays) // Saturday 7 and Sunday 8 across the 23-hour day
        // Monday-start week Mon 2 - Sun 8: index 5 = Saturday, index 6 = Sunday/today.
        assertTrue(recap.weekDays[6].isToday)
        assertTrue(recap.weekDays[6].hasPlays)
        assertTrue(recap.weekDays[5].hasPlays)
        assertEquals(2, recap.weekDays[6].playCount)
        assertEquals(1, recap.weekDays[5].playCount)

        val byId = recap.recentSongs.associateBy { it.songId }
        assertEquals(RecapRelativeTime.TODAY, byId.getValue("after-midnight").relativeTime)
        assertEquals(RecapRelativeTime.TODAY, byId.getValue("after-jump").relativeTime)
        assertEquals(RecapRelativeTime.YESTERDAY, byId.getValue("before-midnight").relativeTime)
        assertEquals(1, byId.getValue("before-midnight").daysAgo)

        val utcRecap = aggregate(events, RecapPeriod.WEEK, nowMillis = nowLocal)
        assertEquals(
            RecapRelativeTime.TODAY,
            utcRecap.recentSongs.associateBy { it.songId }.getValue("before-midnight").relativeTime
        )
    }
}
