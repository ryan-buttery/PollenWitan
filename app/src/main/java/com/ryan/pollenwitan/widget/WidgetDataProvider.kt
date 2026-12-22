package com.ryan.pollenwitan.widget

import android.content.Context
import com.ryan.pollenwitan.R
import com.ryan.pollenwitan.data.repository.*
import com.ryan.pollenwitan.domain.model.*
import com.ryan.pollenwitan.ui.theme.localizedAbbreviation
import com.ryan.pollenwitan.ui.theme.localizedName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object WidgetDataProvider {
    // Invalidate active Glance sessions as well as widgets whose sessions have ended.
    val generation = MutableStateFlow(0L)

    private suspend fun selection(context: Context): Pair<UserProfile, AppLocation>? {
        val repo = ProfileRepository(context)
        val profiles = repo.getProfiles().first()
        val id = repo.getWidgetProfileId().first().ifEmpty { repo.getSelectedProfileId().first() }
        val profile = profiles.find { it.id == id } ?: profiles.firstOrNull() ?: return null
        return profile to ProfileRepository.resolveLocation(profile, LocationRepository(context).getLocation().first())
    }

    suspend fun refresh(context: Context, force: Boolean = false) {
        selection(context)?.let { (_, location) ->
            AirQualityRepository(context).getCurrentConditions(location.latitude, location.longitude,
                forceRefresh = force, includeWeather = true)
        }
        generation.update { it + 1 }
    }

    // Layout changes only read Room. A resize must never send a location to the API.
    suspend fun fetch(context: Context): PollenWidgetData {
        fun empty(id: Int) = PollenWidgetData(message = context.getString(id))
        val (profile, location) = selection(context) ?: return empty(R.string.widget_no_profiles)
        if (profile.trackedAllergens.isEmpty()) return empty(R.string.widget_none_tracked)
        val repo = AirQualityRepository(context)
        val conditions = repo.getCurrentConditions(location.latitude, location.longitude,
            includeWeather = true, cacheOnly = true).getOrNull() ?: return empty(R.string.widget_no_data)
        val peaks = repo.getForecast(location.latitude, location.longitude, days = 1, cacheOnly = true)
            .getOrNull()?.find { it.date == conditions.timestamp.toLocalDate() }?.peakPollenReadings.orEmpty()
        val readings = conditions.pollenReadings.filter { it.type in profile.trackedAllergens }.map { reading ->
            val type = reading.type
            val peak = peaks.find { it.type == type && it.available }
            WidgetAllergenReading(
                type.localizedName(context), type.localizedAbbreviation(context),
                if (reading.available) "%.0f".format(reading.value) else "—",
                peak?.let { "%.0f".format(it.value) } ?: "—",
                if (reading.available) SeverityClassifier.pollenSeverity(reading.value,
                    profile.trackedAllergens.getValue(type)) else null
            )
        }.sortedByDescending { it.severity }
        val meds = profile.medicineAssignments
        val medication = if (meds.isEmpty()) "" else {
            val confirmations = DoseTrackingRepository(context).getConfirmations(profile.id).first()
            context.getString(R.string.widget_meds_status, confirmations.size, meds.sumOf { it.timesPerDay })
        }
        val weather = conditions.weather
        return PollenWidgetData(
            profileName = profile.displayName,
            locationName = location.displayName,
            readings = readings,
            timestamp = Instant.ofEpochMilli(conditions.fetchedAtMillis).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("HH:mm")),
            stale = System.currentTimeMillis() - conditions.fetchedAtMillis >= AirQualityRepository.CACHE_MAX_AGE_MS,
            aqi = if (conditions.aqiAvailable) "AQI " + conditions.europeanAqi else "AQI —",
            medication = medication,
            weather = listOfNotNull(
                weather?.windSpeedKmh?.let { context.getString(R.string.widget_wind, it) },
                weather?.precipitationProbabilityPercent?.let { context.getString(R.string.widget_rain, it) }
            ).joinToString(" · ")
        )
    }
}
