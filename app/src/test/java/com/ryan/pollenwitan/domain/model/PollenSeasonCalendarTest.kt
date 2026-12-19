package com.ryan.pollenwitan.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PollenSeasonCalendarTest {
    private val seasons = PollenSeasonCalendar.seasons

    @Test
    fun `every pollen type is active through its last day only`() {
        assertEquals(PollenType.entries.toSet(), seasons.keys)
        seasons.forEach { (type, season) ->
            val start = season.start.atYear(2026)
            val end = season.end.atYear(2026)
            assertEquals(type.name, SeasonStatus.PreSeason, season.statusOn(start.minusDays(1)))
            assertEquals(type.name, SeasonStatus.InSeason, season.statusOn(start))
            assertEquals(type.name, SeasonStatus.InSeason, season.statusOn(end))
            assertEquals(type.name, SeasonStatus.OffSeason, season.statusOn(end.plusDays(1)))
        }
    }

    @Test
    fun `all types are off season in December and remain off at New Year`() {
        for (year in 2026..2028) {
            seasons.forEach { (type, season) ->
                assertEquals(type.name, SeasonStatus.OffSeason, season.statusOn(LocalDate.of(year, 12, 18)))
                assertEquals(type.name, SeasonStatus.OffSeason, season.statusOn(LocalDate.of(year + 1, 1, 1)))
            }
        }
    }

    @Test
    fun `alder ends as birch starts each spring`() {
        for (year in 2026..2028) {
            val aprilFirst = LocalDate.of(year, 4, 1)
            assertEquals(SeasonStatus.OffSeason, seasons.getValue(PollenType.Alder).statusOn(aprilFirst))
            assertEquals(SeasonStatus.InSeason, seasons.getValue(PollenType.Birch).statusOn(aprilFirst))
        }
    }

    @Test
    fun `only the first week of the four week pre-season triggers medication alerts`() {
        val birch = seasons.getValue(PollenType.Birch)
        val tracked = setOf(PollenType.Birch)
        val firstDay = LocalDate.of(2028, 3, 4)

        assertEquals(SeasonStatus.OffSeason, birch.statusOn(firstDay.minusDays(1)))
        assertEquals(SeasonStatus.PreSeason, birch.statusOn(firstDay))
        assertEquals(SeasonStatus.PreSeason, birch.statusOn(firstDay.plusDays(7)))

        fun alerts(offset: Long) = PollenSeasonCalendar.preSeasonAlerts(tracked, firstDay.plusDays(offset))
        assertEquals(emptyList<PollenType>(), alerts(-1))
        assertEquals(listOf(PollenType.Birch), alerts(0))
        assertEquals(listOf(PollenType.Birch), alerts(6))
        assertEquals(emptyList<PollenType>(), alerts(7))
    }
}
