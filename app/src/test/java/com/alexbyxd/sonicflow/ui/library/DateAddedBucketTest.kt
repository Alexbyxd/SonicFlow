package com.alexbyxd.sonicflow.ui.library

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the DATE_ADDED grouping policy: whole days since the song was added,
 * with day 0 TODAY, day 1 YESTERDAY, days 2..6 THIS_WEEK, days 7..29
 * THIS_MONTH, days 30..364 THIS_YEAR and day 365+ OLDER.
 */
class DateAddedBucketTest {

    private val nowSeconds = 1_000_000_000L

    private fun bucketForAge(ageSeconds: Long): DateAddedBucket =
        dateAddedBucket(addedSeconds = nowSeconds - ageSeconds, nowSeconds = nowSeconds)

    @Test
    fun `today covers the first day including its last second`() {
        assertEquals(DateAddedBucket.TODAY, bucketForAge(0L))
        assertEquals(DateAddedBucket.TODAY, bucketForAge(86_399L))
    }

    @Test
    fun `future timestamps are treated as today`() {
        assertEquals(DateAddedBucket.TODAY, bucketForAge(-1L))
        assertEquals(DateAddedBucket.TODAY, bucketForAge(-86_400L))
    }

    @Test
    fun `yesterday covers day one`() {
        assertEquals(DateAddedBucket.YESTERDAY, bucketForAge(86_400L))
        assertEquals(DateAddedBucket.YESTERDAY, bucketForAge(172_799L))
    }

    @Test
    fun `this week covers days two to six`() {
        assertEquals(DateAddedBucket.THIS_WEEK, bucketForAge(172_800L))
        assertEquals(DateAddedBucket.THIS_WEEK, bucketForAge(7L * 86_400L - 1L))
    }

    @Test
    fun `this month covers days seven to twenty nine`() {
        assertEquals(DateAddedBucket.THIS_MONTH, bucketForAge(7L * 86_400L))
        assertEquals(DateAddedBucket.THIS_MONTH, bucketForAge(30L * 86_400L - 1L))
    }

    @Test
    fun `this year covers days thirty to three hundred sixty four`() {
        assertEquals(DateAddedBucket.THIS_YEAR, bucketForAge(30L * 86_400L))
        assertEquals(DateAddedBucket.THIS_YEAR, bucketForAge(365L * 86_400L - 1L))
    }

    @Test
    fun `older covers day three hundred sixty five and beyond`() {
        assertEquals(DateAddedBucket.OLDER, bucketForAge(365L * 86_400L))
        assertEquals(DateAddedBucket.OLDER, bucketForAge(1_000L * 86_400L))
    }
}
