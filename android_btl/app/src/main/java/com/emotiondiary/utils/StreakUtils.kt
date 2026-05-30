package com.emotiondiary.utils

import com.emotiondiary.data.entity.DiaryEntry
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * StreakUtils — calculates consecutive diary-writing streaks from a list of entries.
 *
 * Rules:
 *  - One entry per calendar day is enough to "count" that day.
 *  - The current streak counts from today backwards (if there's an entry today)
 *    or from yesterday backwards (if today has no entry yet but streak is still alive).
 *  - A gap of >1 day resets the streak.
 */
object StreakUtils {

    data class StreakInfo(
        /** How many consecutive days the user has written (current running streak). */
        val currentStreak: Int,
        /** The longest streak ever recorded. */
        val longestStreak: Int,
        /** Total number of distinct days with at least one entry. */
        val totalDays: Int
    )

    /**
     * Compute streak info from a list of entries (any order).
     * Returns StreakInfo(0, 0, 0) if the list is empty.
     */
    fun compute(entries: List<DiaryEntry>): StreakInfo {
        if (entries.isEmpty()) return StreakInfo(0, 0, 0)

        // Collect unique day timestamps (midnight of each entry's date)
        val days = entries
            .map { toMidnight(it.date) }
            .toSortedSet(compareByDescending { it })  // newest first

        val totalDays = days.size
        val daysList = days.toList()  // sorted newest → oldest

        val todayMidnight = toMidnight(System.currentTimeMillis())
        val yesterdayMidnight = todayMidnight - TimeUnit.DAYS.toMillis(1)

        // Current streak: start from today or yesterday if today has no entry yet
        val startDay = when {
            daysList.first() == todayMidnight     -> todayMidnight
            daysList.first() == yesterdayMidnight -> yesterdayMidnight
            else                                   -> return StreakInfo(0, longestStreak(daysList), totalDays)
        }

        var current = 1
        var expected = startDay - TimeUnit.DAYS.toMillis(1)
        for (i in 1 until daysList.size) {
            if (daysList[i] == expected) {
                current++
                expected -= TimeUnit.DAYS.toMillis(1)
            } else {
                break
            }
        }

        return StreakInfo(current, longestStreak(daysList), totalDays)
    }

    private fun longestStreak(sortedDaysNewestFirst: List<Long>): Int {
        if (sortedDaysNewestFirst.isEmpty()) return 0
        var longest = 1
        var current = 1
        for (i in 1 until sortedDaysNewestFirst.size) {
            val expected = sortedDaysNewestFirst[i - 1] - TimeUnit.DAYS.toMillis(1)
            if (sortedDaysNewestFirst[i] == expected) {
                current++
                if (current > longest) longest = current
            } else {
                current = 1
            }
        }
        return longest
    }

    /** Returns the midnight (00:00:00.000) of the day containing [epochMs] in the device timezone. */
    private fun toMidnight(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
