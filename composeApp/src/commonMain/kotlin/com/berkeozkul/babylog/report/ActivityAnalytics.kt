package com.berkeozkul.babylog.report

import com.berkeozkul.babylog.db.Event
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

data class ActivityDay(
    val date: LocalDate,
    val sleepMin: Int,
    val sleepCount: Int,
    val feedCount: Int,
    val diaperCount: Int,
)

fun buildActivityDays(
    events: List<Event>,
    since: LocalDate,
    days: Int,
    parseSleepMinutes: (String?) -> Int,
): List<ActivityDay> {
    val byDay = events.groupBy { it.at.take(10) }
    return (0 until days).map { index ->
        val date = since.plus(index, DateTimeUnit.DAY)
        val list = byDay[date.toString()].orEmpty()
        ActivityDay(
            date = date,
            sleepMin = list.filter { it.type == "SLEEP" }.sumOf { parseSleepMinutes(it.detail) },
            sleepCount = list.count { it.type == "SLEEP" },
            feedCount = list.count { it.type == "FEED" || it.type == "NURSE" || it.type == "FOOD" },
            diaperCount = list.count { it.type == "DIAPER" },
        )
    }
}

fun trendPercent(values: List<Int>): Int? {
    if (values.size < 2) return null
    val midpoint = values.size / 2
    val previous = values.take(midpoint).average()
    val recent = values.drop(midpoint).average()
    if (previous == 0.0) return null
    return (((recent - previous) / previous) * 100).toInt()
}
