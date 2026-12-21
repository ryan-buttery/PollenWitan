package com.ryan.pollenwitan

import com.ryan.pollenwitan.data.remote.dto.HourlyData
import com.ryan.pollenwitan.data.repository.AirQualityRepository
import com.ryan.pollenwitan.domain.predictSymptoms
import com.ryan.pollenwitan.domain.model.*
import com.ryan.pollenwitan.ui.screens.*
import com.ryan.pollenwitan.widget.WidgetDetail
import com.ryan.pollenwitan.widget.layoutFor
import com.ryan.pollenwitan.widget.PollenWidgetData
import com.ryan.pollenwitan.widget.WidgetAllergenReading
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class Release13Test {
    private val date = LocalDate.of(2024, 3, 4)
    private val profile = UserProfile.Ryan
    private fun entry(daysAgo: Int, score: Int = 2, json: String = """{"Birch":10}""") =
        SymptomDiaryEntry(profile.id, date.minusDays(daysAgo.toLong()),
            listOf(SymptomRating("a", "a", score)), 0, json, 0, 0.0, 0.0)

    private val week = (1..7).map { entry(it) }
    private fun day(value: Double?) = AirQualityRepository.buildForecastDays(
        HourlyData(listOf(date.toString() + "T12:00"), birchPollen = listOf(value))
    ).single()

    @Test fun sevenDistinctRatedDaysWithinProfileRequired() {
        val six = week.take(6)
        assertNull(predictSymptoms(profile, day(10.0), six + six + entry(0) +
            entry(7).copy(profileId = "other") + entry(8).copy(ratings = emptyList())))
        assertEquals(7, predictSymptoms(profile, day(10.0), week)?.similarDays)
    }

    @Test fun includesToleranceBoundariesAndSkipsMissingData() {
        val entries = (1..5).map { entry(it, json = "{}") } +
            entry(6, 1, """{"Birch":8}""") + entry(7, 4, """{"Birch":12}""") +
            entry(8, 5, """{"Birch":12.01}""") + entry(9, json = "bad")
        val prediction = predictSymptoms(profile, day(10.0), entries)!!
        assertEquals(2, prediction.similarDays)
        assertEquals(2.5, prediction.score, 0.0)
        assertEquals(SeverityLevel.High, prediction.severity)
    }

    @Test fun missingIsDifferentFromZero() {
        val zeros = (1..7).map { entry(it, json = """{"Birch":0}""") }
        assertNull(predictSymptoms(profile, day(null), zeros))
        assertNull(predictSymptoms(profile, day(0.0), week))
        assertEquals(7, predictSymptoms(profile, day(0.0), zeros)?.similarDays)
        assertFalse(day(null).hourlyReadings.single().aqiAvailable)
    }

    @Test fun everyTrackedAllergenMustMatch() {
        val two = profile.copy(trackedAllergens = profile.trackedAllergens + UserProfile.Olga.trackedAllergens)
        assertNull(predictSymptoms(two, day(10.0), week))
        val both = AirQualityRepository.buildForecastDays(HourlyData(listOf("2024-03-04T00:00"),
            birchPollen = listOf(10.0), alderPollen = listOf(5.0))).single()
        assertNull(predictSymptoms(two, both, week))
        assertEquals(1, predictSymptoms(two, both, week + entry(8, 0, """{"Birch":10,"Alder":5}"""))?.similarDays)
    }

    @Test fun rollingYearIncludesThisSpringWhenViewedInWinter() {
        val today = LocalDate.of(2028, 12, 15)
        val (start, end) = TrendRange.TWELVE_MONTHS.dates(today)
        assertEquals(LocalDate.of(2027, 12, 16), start)
        assertEquals(today, end)
        assertTrue(LocalDate.of(2028, 2, 29) in start..end)
        assertTrue(LocalDate.of(2028, 5, 1) in start..end)
        assertEquals(366L, end.toEpochDay() - start.toEpochDay() + 1)
        assertEquals(2027, TrendRange.LAST_YEAR.dates(today).second.year)
    }

    @Test fun rollingYearIncludesTodayAndExcludesTheSameDateLastYear() {
        val today = LocalDate.of(2025, 1, 1)
        assertEquals(LocalDate.of(2024, 1, 2) to today, TrendRange.TWELVE_MONTHS.dates(today))
        val leapDay = LocalDate.of(2024, 2, 29)
        assertEquals(LocalDate.of(2023, 3, 1) to leapDay, TrendRange.TWELVE_MONTHS.dates(leapDay))
    }

    @Test fun previousCalendarYearIncludesLeapDay() {
        val (start, end) = TrendRange.LAST_YEAR.dates(date.plusYears(1))
        assertEquals(LocalDate.of(2024, 1, 1), start)
        assertEquals(LocalDate.of(2024, 12, 31), end)
        assertEquals(366L, end.toEpochDay() - start.toEpochDay() + 1)
        assertEquals(date.minusDays(29) to date, TrendRange.MONTH.dates(date))
    }

    @Test fun weeklyMeanWeightsDaysEquallyAndSplitsOnMonday() {
        val scores = weeklyScores(listOf(entry(0), entry(1, 0),
            entry(2).copy(ratings = listOf(SymptomRating("a","a",4), SymptomRating("b","b",2)))))
        assertEquals(2, scores.size)
        assertEquals(1.5, scores.getValue(date.minusWeeks(1)).average(), 0.0)
    }

    @Test fun reportEscapesNamesAndExcludesOtherProfilesDatesAndPrivateNotes() {
        val rows = listOf(entry(0, 2).copy(notes = "SECRET"), entry(1, 5), entry(0, 5).copy(profileId = "other"))
        val html = renderReport(profile.copy(displayName = "<script>&"), date, date,
            rows, emptyList(), emptyList(), { "label" }, { it.name }, { it.name })
        assertTrue(html.contains("&lt;script&gt;&amp;"))
        assertTrue(html.contains("<td>" + "%.2f".format(2.0) + "</td>"))
        assertFalse(html.contains("<script>"))
        assertFalse(html.contains("SECRET"))
        assertFalse(html.contains("https://"))
    }

    private fun widget(count: Int) = PollenWidgetData(
        readings = List(count) { WidgetAllergenReading("Birch", "Bi", "12", "24", SeverityLevel.Low) },
        medication = "Meds", weather = "Wind"
    )

    @Test fun threeReadingsFitShorterLauncherCellsAtFourAndFiveColumns() {
        val data = widget(3)
        for (width in listOf(290f, 368f)) {
            val short = data.layoutFor(width, 105f, 1f)
            assertEquals(WidgetDetail.Standard, short.detail)
            assertEquals(3, short.columns)
            assertTrue(short.inlineStatus)
            assertEquals(WidgetDetail.Expanded, data.layoutFor(width, 220f, 1f).detail)
        }
        assertEquals(WidgetDetail.Compact, data.layoutFor(140f, 105f, 1f).detail)
    }

    @Test fun expandedHeightCountsReadingsAndOnlyVisibleFooterRows() {
        val data = widget(6)
        assertEquals(WidgetDetail.Standard, data.layoutFor(360f, 180f, 1f).detail)
        assertEquals(WidgetDetail.Expanded, data.layoutFor(360f, 200f, 1f).detail)
        assertEquals(WidgetDetail.Expanded, data.copy(weather = "").layoutFor(360f, 180f, 1f).detail)
        assertEquals(WidgetDetail.Expanded, data.layoutFor(470f, 180f, 1f).detail)
    }

    @Test fun resizingUsesBothDimensionsAndTextScale() {
        val data = widget(6)
        assertEquals(WidgetDetail.Compact, data.layoutFor(120f, 280f, 1f).detail)
        assertEquals(WidgetDetail.Compact, data.layoutFor(380f, 70f, 1f).detail)
        assertEquals(WidgetDetail.Standard, data.layoutFor(260f, 280f, 1f).detail)
        assertEquals(WidgetDetail.Expanded, data.layoutFor(360f, 220f, 1f).detail)
        assertEquals(WidgetDetail.Standard, data.layoutFor(360f, 220f, 1.3f).detail)
        assertFalse(data.copy(stale = true).layoutFor(360f, 160f, 1f).inlineStatus)
    }
}
