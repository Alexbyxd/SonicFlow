package com.alexbyxd.sonicflow.ui.library

/**
 * DATE_ADDED grouping headers, expressed as named buckets so the policy lives in
 * one pure function instead of inline epoch arithmetic inside the composable.
 */
internal enum class DateAddedBucket {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    THIS_MONTH,
    THIS_YEAR,
    OLDER
}

private const val SECONDS_PER_DAY = 60L * 60L * 24L

/**
 * DATE_ADDED bucket policy: whole days elapsed between [addedSeconds] and
 * [nowSeconds]. Day 0 is [DateAddedBucket.TODAY] (a future timestamp yields a
 * negative difference and is also today), day 1 is [DateAddedBucket.YESTERDAY],
 * days 2..6 [DateAddedBucket.THIS_WEEK], days 7..29 [DateAddedBucket.THIS_MONTH],
 * days 30..364 [DateAddedBucket.THIS_YEAR] and day 365 or later
 * [DateAddedBucket.OLDER].
 */
internal fun dateAddedBucket(addedSeconds: Long, nowSeconds: Long): DateAddedBucket {
    val days = (nowSeconds - addedSeconds) / SECONDS_PER_DAY
    return when {
        days < 1 -> DateAddedBucket.TODAY
        days < 2 -> DateAddedBucket.YESTERDAY
        days < 7 -> DateAddedBucket.THIS_WEEK
        days < 30 -> DateAddedBucket.THIS_MONTH
        days < 365 -> DateAddedBucket.THIS_YEAR
        else -> DateAddedBucket.OLDER
    }
}
