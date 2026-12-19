package com.ryan.pollenwitan.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.ryan.pollenwitan.domain.model.PollenType
import java.time.LocalDate

data class NotificationPrefs(
    val morningBriefingEnabled: Boolean = true,
    val morningBriefingHour: Int = 7,
    val thresholdAlertsEnabled: Boolean = true,
    val compoundRiskAlertsEnabled: Boolean = true,
    val preSeasonAlertsEnabled: Boolean = true,
    val symptomReminderEnabled: Boolean = true,
    val symptomReminderHour: Int = 20,
    val missedDoseEscalationEnabled: Boolean = true,
    val missedDoseWindowMinutes: Int = 120,
    val leadMinutes: Int = 90
)

private val Context.notificationPrefsDataStore by preferencesDataStore(name = "notification_prefs")

class NotificationPrefsRepository(
    private val context: Context
) {

    private val dataStore get() = context.notificationPrefsDataStore

    private object Keys {
        val MORNING_ENABLED = booleanPreferencesKey("morning_briefing_enabled")
        val LEAD = intPreferencesKey("briefing_lead")
        val MORNING_HOUR = intPreferencesKey("morning_briefing_hour")
        val THRESHOLD_ENABLED = booleanPreferencesKey("threshold_alerts_enabled")
        val COMPOUND_ENABLED = booleanPreferencesKey("compound_risk_enabled")
        val LAST_BRIEFING_DATE = stringPreferencesKey("last_briefing_date")
        val PRE_SEASON_ENABLED = booleanPreferencesKey("pre_season_alerts_enabled")
        val SYMPTOM_REMINDER_ENABLED = booleanPreferencesKey("symptom_reminder_enabled")
        val SYMPTOM_REMINDER_HOUR = intPreferencesKey("symptom_reminder_hour")
        val MISSED_DOSE_ESCALATION_ENABLED = booleanPreferencesKey("missed_dose_escalation_enabled")
        val MISSED_DOSE_WINDOW_MINUTES = intPreferencesKey("missed_dose_window_minutes")
        fun preSeasonAlertYearKey(type: PollenType) =
            intPreferencesKey("preseason_alert_year_${type.name.lowercase()}")
    }

    fun getPrefs(): Flow<NotificationPrefs> = dataStore.data.map { prefs ->
        NotificationPrefs(
            morningBriefingEnabled = prefs[Keys.MORNING_ENABLED] ?: true,
            leadMinutes = prefs[Keys.LEAD] ?: 90,
            morningBriefingHour = prefs[Keys.MORNING_HOUR] ?: 7,
            thresholdAlertsEnabled = prefs[Keys.THRESHOLD_ENABLED] ?: true,
            compoundRiskAlertsEnabled = prefs[Keys.COMPOUND_ENABLED] ?: true,
            preSeasonAlertsEnabled = prefs[Keys.PRE_SEASON_ENABLED] ?: true,
            symptomReminderEnabled = prefs[Keys.SYMPTOM_REMINDER_ENABLED] ?: true,
            symptomReminderHour = prefs[Keys.SYMPTOM_REMINDER_HOUR] ?: 20,
            missedDoseEscalationEnabled = prefs[Keys.MISSED_DOSE_ESCALATION_ENABLED] ?: true,
            missedDoseWindowMinutes = prefs[Keys.MISSED_DOSE_WINDOW_MINUTES] ?: 120
        )
    }

    suspend fun setMorningBriefingEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.MORNING_ENABLED] = enabled }
    }

    suspend fun setMorningBriefingHour(hour: Int) {
        dataStore.edit { it[Keys.MORNING_HOUR] = hour }
    }

    suspend fun setThresholdAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.THRESHOLD_ENABLED] = enabled }
    }

    suspend fun setCompoundRiskAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.COMPOUND_ENABLED] = enabled }
    }

    suspend fun setLeadMinutes(minutes: Int) {
        dataStore.edit { it[Keys.LEAD] = minutes.coerceIn(30, 180) }
    }

    // The hourly check and a delayed worker can wake together. Claim a profile only once.
    suspend fun claimBriefing(id: String, date: LocalDate): Boolean {
        val key = stringPreferencesKey("briefed_$id")
        var claimed = false
        dataStore.edit {
            if (it[key] != date.toString() && it[Keys.LAST_BRIEFING_DATE] != date.toString()
                && it[Keys.MORNING_ENABLED] != false) {
                it[key] = date.toString()
                claimed = true
            }
        }
        return claimed
    }

    suspend fun setPreSeasonAlertsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PRE_SEASON_ENABLED] = enabled }
    }

    suspend fun getLastPreSeasonAlertYear(type: PollenType): Int? {
        return dataStore.data.first()[Keys.preSeasonAlertYearKey(type)]
    }

    suspend fun setLastPreSeasonAlertYear(type: PollenType, year: Int) {
        dataStore.edit { it[Keys.preSeasonAlertYearKey(type)] = year }
    }

    suspend fun setSymptomReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SYMPTOM_REMINDER_ENABLED] = enabled }
    }

    suspend fun setSymptomReminderHour(hour: Int) {
        dataStore.edit { it[Keys.SYMPTOM_REMINDER_HOUR] = hour }
    }

    suspend fun setMissedDoseEscalationEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.MISSED_DOSE_ESCALATION_ENABLED] = enabled }
    }

    suspend fun setMissedDoseWindowMinutes(minutes: Int) {
        dataStore.edit { it[Keys.MISSED_DOSE_WINDOW_MINUTES] = minutes }
    }
}
