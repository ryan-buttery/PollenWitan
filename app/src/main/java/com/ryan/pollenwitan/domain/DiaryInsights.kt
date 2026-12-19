package com.ryan.pollenwitan.domain

import com.ryan.pollenwitan.domain.model.*
import java.time.LocalDate
import kotlinx.serialization.json.Json

data class DiaryDay(val date: LocalDate, val score: Double)

data class WeekSummary(
    val days: Int, val average: Double, val best: DiaryDay, val worst: DiaryDay,
    val adherence: Int?, val highestPollen: PollenType?
)

data class MedicineComparison(
    val name: String, val recordedDays: Int, val otherDays: Int,
    val recordedMean: Double?, val otherMean: Double?
) {
    val percentChange: Double?
        get() = if (recordedMean != null && otherMean != null && otherMean > 0)
            100 * (recordedMean - otherMean) / otherMean else null
}

object DiaryInsights {
    private fun scores(entries: List<SymptomDiaryEntry>) = entries.filter { it.ratings.isNotEmpty() }
        .map { DiaryDay(it.date, it.ratings.map(SymptomRating::severity).average()) }

    fun compare(name: String, entries: List<SymptomDiaryEntry>, confirmed: Set<LocalDate>): MedicineComparison {
        val (taken, other) = scores(entries).partition { it.date in confirmed }
        val enough = taken.size >= 5 && other.size >= 5
        return MedicineComparison(name, taken.size, other.size,
            if (enough) taken.map { it.score }.average() else null,
            if (enough) other.map { it.score }.average() else null)
    }

    fun week(today: LocalDate, entries: List<SymptomDiaryEntry>, scheduled: Int,
             confirmed: Map<LocalDate, Int>): WeekSummary? {
        val range = today.minusDays(6)..today
        val recent = entries.filter { it.date in range }
        val days = scores(recent)
        if (days.isEmpty()) return null
        // Count only days with a diary or dose record, not pre-installation days.
        val observed = days.map { it.date }.toSet() + confirmed.keys.filter { it in range }
        val adherence = if (scheduled == 0) null else
            100 * observed.sumOf { (confirmed[it] ?: 0).coerceIn(0, scheduled) } / (scheduled * observed.size)
        val peak = recent.flatMap {
            runCatching { Json.decodeFromString<Map<String, Double>>(it.peakPollenJson) }
                .getOrDefault(emptyMap()).entries
        }.filter { it.value > 0 }.maxByOrNull { it.value }?.key
        return WeekSummary(days.size, days.map { it.score }.average(), days.minBy { it.score },
            days.maxBy { it.score }, adherence, PollenType.entries.find { it.name == peak })
    }
}
