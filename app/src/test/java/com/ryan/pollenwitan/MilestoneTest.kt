package com.ryan.pollenwitan

import com.ryan.pollenwitan.domain.DiaryInsights
import com.ryan.pollenwitan.domain.calibration.*
import com.ryan.pollenwitan.domain.model.*
import com.ryan.pollenwitan.ui.screens.visibleInsight
import com.ryan.pollenwitan.worker.BriefingTiming
import com.ryan.pollenwitan.worker.PollenCheckLogic
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MilestoneTest {
    private val today = LocalDate.of(2026, 12, 31)
    private fun entry(offset: Int, score: Int) = SymptomDiaryEntry(
        "profile", today.minusDays(offset.toLong()), listOf(SymptomRating("a", "a", score)),
        0, """{"Birch":1.0,"Grass":7.0}""", 1, 0.0, 0.0
    )

    @Test fun partialWeekUsesOnlyObservedDays() {
        val week = DiaryInsights.week(today, listOf(entry(0, 1), entry(6, 3), entry(7, 5)),
            2, mapOf(today to 2, today.minusDays(8) to 2))!!
        assertEquals(2, week.days)
        assertEquals(2.0, week.average, 0.001)
        assertEquals(today, week.best.date)
        assertEquals(today.minusDays(6), week.worst.date)
        assertEquals(50, week.adherence)
        assertEquals(PollenType.Grass, week.highestPollen)
    }

    @Test fun noDiaryAndNoSchedule() {
        assertNull(DiaryInsights.week(today, emptyList(), 1, mapOf(today to 1)))
        assertNull(DiaryInsights.week(today, listOf(entry(0, 0)), 0, emptyMap())!!.adherence)
    }

    @Test fun compareRequiresFiveInBothGroups() {
        val entries = (0..9).map { entry(it, if (it < 5) 1 else 2) }
        val dates = entries.take(5).map { it.date }.toSet()
        val comparison = DiaryInsights.compare("A", entries, dates)
        assertEquals(-50.0, comparison.percentChange!!, 0.001)
        assertEquals(5, comparison.recordedDays)
        assertNull(DiaryInsights.compare("B", entries, dates - today).recordedMean)
        assertNull(DiaryInsights.compare("A", entries.dropLast(1), dates).otherMean)
        assertNull(DiaryInsights.compare("A", (0..9).map { entry(it, 0) }, dates).percentChange)
    }

    @Test fun calendarCoversEverySeasonAndNoOtherMonths() {
        for (type in PollenType.entries) {
            val season = PollenSeasonCalendar.seasons.getValue(type)
            for (month in 1..12) {
                val active = month in season.start.monthValue..season.end.monthValue
                assertEquals(active, type.typicalIntensity(month) in 1..3)
            }
        }
    }

    @Test fun rotateOnlyStrongHighConfidenceInsights() {
        val hit = DiscoveryResult(PollenType.Birch, .7, Confidence.HIGH, 12, 45, DataStatus.SUFFICIENT)
        val results = listOf(hit.copy(confidence = Confidence.LOW), hit.copy(correlationScore = .4),
            hit, hit.copy(pollenType = PollenType.Grass))
        val analysis = DiscoveryAnalysis(results, 45, 14, DataStatus.SUFFICIENT)
        assertEquals(PollenType.Birch, analysis.visibleInsight(emptySet(), 0))
        assertEquals(PollenType.Grass, analysis.visibleInsight(emptySet(), 1))
        assertEquals(PollenType.Birch, analysis.visibleInsight(setOf("Grass"), 1))
        assertNull(analysis.visibleInsight(setOf("Grass", "Birch"), 1))
        assertNull(analysis.copy(results = results.take(2)).visibleInsight(emptySet(), 0))
        assertNull(analysis.copy(overallDataStatus = DataStatus.NO_DATA).visibleInsight(emptySet(), 0))
    }

    private fun reading(hour: Int, birch: Double, alder: Double = 0.0, date: LocalDate = today) =
        HourlyReading(date.atTime(hour, 0), listOf(
            PollenReading(PollenType.Birch, birch, SeverityLevel.Low),
            PollenReading(PollenType.Alder, alder, SeverityLevel.Low)
        ), 1, 0.0, 0.0, SeverityLevel.Low)

    @Test fun distinctProfilesAndLeadTimes() {
        val hours = listOf(reading(10, 10.0, 1.0), reading(16, 1.0, 15.0))
        assertEquals(today.atTime(8, 30), BriefingTiming.trigger(today, 7, 90, UserProfile.Ryan, hours))
        assertEquals(today.atTime(13, 0), BriefingTiming.trigger(today, 7, 180, UserProfile.Olga, hours))
    }

    @Test fun midnightAndEarliestHour() {
        val next = today.plusDays(1)
        val hours = listOf(reading(14, 110.0), reading(16, 1.0),
            reading(1, 100.0, date = next), reading(9, 12.0, date = next))
        assertEquals(next.atTime(7, 0), BriefingTiming.trigger(next, 7, 90, UserProfile.Ryan, hours))
        assertEquals(today.atTime(13, 30), BriefingTiming.trigger(today, 7, 30, UserProfile.Ryan, hours))
    }

    @Test fun allHourlySlotsHaveDistinctReminderIds() {
        val ids = mutableSetOf<Int>()
        for (profile in 0..2) for (med in 0..11) for (hour in 0..23) {
            assertTrue(ids.add(PollenCheckLogic.doseId(profile, med, hour)))
            assertTrue(ids.add(PollenCheckLogic.doseId(profile, med, hour, missed = true)))
        }
    }

    @Test fun missingOrFlatDataFallsBack() {
        for (hours in listOf(emptyList(), listOf(reading(12, 5.0), reading(16, 5.0)),
            listOf(reading(12, 0.0), reading(16, 0.0)))) {
            assertEquals(today.atTime(8, 0), BriefingTiming.trigger(today, 8, 90, UserProfile.Ryan, hours))
        }
    }
}
