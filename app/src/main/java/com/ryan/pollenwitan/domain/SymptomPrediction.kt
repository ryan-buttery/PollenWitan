package com.ryan.pollenwitan.domain

import com.ryan.pollenwitan.domain.model.*
import kotlinx.serialization.json.Json

data class SymptomPrediction(val score: Double, val similarDays: Int) {
    val severity get() = when {
        score < 1.5 -> SeverityLevel.Low
        score < 2.5 -> SeverityLevel.Moderate
        score < 3.5 -> SeverityLevel.High
        else -> SeverityLevel.VeryHigh
    }
}

fun predictSymptoms(
    profile: UserProfile,
    tomorrow: ForecastDay,
    history: List<SymptomDiaryEntry>
): SymptomPrediction? {
    val targets = profile.trackedAllergens.keys.associate { type ->
        val peak = tomorrow.peakPollenReadings.find { it.type == type && it.available } ?: return null
        type.name to peak.value
    }
    if (targets.isEmpty()) return null
    val days = history.filter {
        it.profileId == profile.id && it.date < tomorrow.date && it.ratings.isNotEmpty()
    }.distinctBy { it.date }
    if (days.size < 7) return null
    val scores = days.mapNotNull { day ->
        val levels = runCatching { Json.decodeFromString<Map<String, Double>>(day.peakPollenJson) }
            .getOrNull() ?: return@mapNotNull null
        if (!targets.all { (name, value) ->
                val recorded = levels[name] ?: return@all false
                recorded in (value * 0.8)..(value * 1.2)
            }) return@mapNotNull null
        day.ratings.map { it.severity }.average()
    }
    return if (scores.isEmpty()) null else SymptomPrediction(scores.average(), scores.size)
}
