package com.ryan.pollenwitan.domain.model

import java.time.LocalDate
import java.time.MonthDay

enum class SeasonStatus { OffSeason, PreSeason, InSeason }

data class PollenSeason(val start: MonthDay, val end: MonthDay) {
    fun preSeasonStart(year: Int): LocalDate = start.atYear(year).minusWeeks(4)

    fun statusOn(date: LocalDate): SeasonStatus {
        val startDate = start.atYear(date.year)
        return when {
            date in startDate..end.atYear(date.year) -> SeasonStatus.InSeason
            date in preSeasonStart(date.year)..<startDate -> SeasonStatus.PreSeason
            else -> SeasonStatus.OffSeason
        }
    }
}

object PollenSeasonCalendar {
    // Inclusive ends follow the last pollen interval in the OBAŚ Region II calendar (Poznań).
    // Olive uses the Mediterranean season because it is absent from the regional calendar.
    val seasons = mapOf(
        PollenType.Alder to PollenSeason(MonthDay.of(2, 15), MonthDay.of(3, 31)),
        PollenType.Birch to PollenSeason(MonthDay.of(4, 1), MonthDay.of(5, 10)),
        PollenType.Grass to PollenSeason(MonthDay.of(5, 15), MonthDay.of(9, 20)),
        PollenType.Olive to PollenSeason(MonthDay.of(5, 25), MonthDay.of(6, 30)),
        PollenType.Mugwort to PollenSeason(MonthDay.of(7, 15), MonthDay.of(10, 10)),
        PollenType.Ragweed to PollenSeason(MonthDay.of(8, 1), MonthDay.of(10, 10))
    )

    /**
     * Returns pollen types whose pre-season alert window includes [today].
     * The window is a 7-day range starting four weeks before the season start.
     * Only considers allergens in [trackedAllergens].
     */
    fun preSeasonAlerts(
        trackedAllergens: Set<PollenType>,
        today: LocalDate
    ): List<PollenType> {
        return trackedAllergens.filter { type ->
            val alertStart = seasons[type]?.preSeasonStart(today.year) ?: return@filter false
            val alertEnd = alertStart.plusDays(6)
            today in alertStart..alertEnd
        }
    }

    /**
     * Returns a formatted season start string (e.g. "April 1" or "1 kwietnia")
     * for display in notifications.
     */
    fun seasonStartDisplay(type: PollenType, today: LocalDate): String {
        val start = seasons[type]?.start ?: return ""
        val date = start.atYear(today.year)
        return java.time.format.DateTimeFormatter.ofPattern("MMMM d").format(date)
    }
}

// Illustrative monthly intensity within the reference seasons, not a live forecast.
fun PollenType.typicalIntensity(month: Int): Int {
    val profile = when (this) {
        PollenType.Alder ->   "023000000000"
        PollenType.Birch ->   "000310000000"
        PollenType.Grass ->   "000013321000"
        PollenType.Olive ->   "000013000000"
        PollenType.Mugwort -> "000000132100"
        PollenType.Ragweed -> "000000023100"
    }
    return profile[month - 1].digitToInt()
}
