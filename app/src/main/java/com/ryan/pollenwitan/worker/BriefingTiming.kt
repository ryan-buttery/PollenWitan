package com.ryan.pollenwitan.worker

import com.ryan.pollenwitan.domain.model.*
import java.time.LocalDate
import java.time.LocalDateTime

internal object BriefingTiming {
    fun trigger(
        date: LocalDate, hour: Int, leadMinutes: Int, profile: UserProfile,
        readings: List<HourlyReading>
    ): LocalDateTime {
        val earliest = date.atTime(hour, 0)
        val hours = readings.filter { it.hour.toLocalDate() == date }.sortedBy { it.hour }
        // Compare peaks relative to each personal high threshold. Prefer the earlier peak on ties.
        val peak = profile.trackedAllergens.mapNotNull { (type, threshold) ->
            val series = hours.mapNotNull { reading ->
                reading.pollenReadings.find { it.type == type }?.let { reading.hour to it.value }
            }
            if (series.size < 2 || series.minOf { it.second } == series.maxOf { it.second }) return@mapNotNull null
            val top = series.maxBy { it.second }
            if (top.second <= 0) return@mapNotNull null
            top.first to top.second / threshold.high.coerceAtLeast(0.01)
        }.sortedBy { it.first }.maxByOrNull { it.second } ?: return earliest
        return maxOf(earliest, peak.first.minusMinutes(leadMinutes.coerceIn(30, 180).toLong()))
    }
}
