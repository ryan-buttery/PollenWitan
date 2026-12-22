package com.ryan.pollenwitan.ui.screens

import android.content.Context
import com.ryan.pollenwitan.R
import com.ryan.pollenwitan.data.local.DoseHistoryEntity
import com.ryan.pollenwitan.data.repository.*
import com.ryan.pollenwitan.domain.calibration.*
import com.ryan.pollenwitan.domain.model.*
import com.ryan.pollenwitan.ui.theme.localizedName
import com.ryan.pollenwitan.ui.theme.toLabel
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

internal fun htmlText(value: String) = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

internal fun weeklyScores(entries: List<SymptomDiaryEntry>) = entries.filter { it.ratings.isNotEmpty() }
    .groupBy { it.date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    .toSortedMap().mapValues { (_, days) -> days.map { day -> day.ratings.map { it.severity }.average() } }

internal suspend fun Context.allergyReport(profile: UserProfile, from: LocalDate, to: LocalDate): String {
    val entries = SymptomDiaryRepository(this).getHistory(profile.id, from, to).first()
    val doses = DoseTrackingRepository(this).getHistoryForDateRange(profile.id, from, to).first()
    val medicines = MedicineRepository(this).getMedicines().first()
    return renderReport(profile, from, to, entries, doses, medicines, ::getString,
        { it.localizedName(this) }, { it.toLabel(this) })
}

internal fun renderReport(
    profile: UserProfile, from: LocalDate, to: LocalDate,
    history: List<SymptomDiaryEntry>, confirmations: List<DoseHistoryEntity>, medicines: List<Medicine>,
    text: (Int) -> String, pollen: (PollenType) -> String, severity: (SeverityLevel) -> String
): String = buildString {
    val entries = history.filter { it.profileId == profile.id && it.date in from..to }
    val doses = confirmations.filter {
        it.profileId == profile.id && it.confirmed && it.date in from.toString()..to.toString()
    }
    fun tag(name: String, value: String) { append("<$name>" + htmlText(value) + "</$name>") }
    fun section(title: Int, lines: List<String>) {
        tag("h2", text(title))
        if (lines.isEmpty()) tag("p", text(R.string.report_empty))
        else {
            append("<ul>")
            lines.forEach { tag("li", it) }
            append("</ul>")
        }
    }
    append("""<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">""")
    tag("title", text(R.string.report_title))
    append("""<style>body{max-width:48rem;margin:auto;padding:1rem;font:16px/1.5 sans-serif;
        color:#173829;background:white;overflow-wrap:anywhere}h2{font-size:1.15rem;border-bottom:1px solid #99bdaa}
        table{width:100%;border-collapse:collapse}th,td{text-align:left;padding:.4rem}
        tr:nth-child(odd){background:#e8f4ec}tr,h2{break-inside:avoid}h2{break-after:avoid}</style>""")
    tag("h1", text(R.string.report_title) + " · " + profile.displayName)
    tag("p", "$from — $to")
    tag("p", text(R.string.profile_list_asthma_suffix) + " · " +
        text(if (profile.hasAsthma) R.string.report_yes else R.string.report_no))
    section(R.string.report_thresholds, profile.trackedAllergens.map { (type, t) ->
        pollen(type) + " · " + listOf(t.low, t.moderate, t.high, t.veryHigh).joinToString(" / ")
    })
    tag("h2", text(R.string.report_trends))
    val weeks = weeklyScores(entries)
    if (weeks.isEmpty()) tag("p", text(R.string.report_empty)) else {
        tag("p", text(R.string.report_explain))
        val averages = weeks.mapValues { it.value.average() }
        if (averages.size > 1) {
            tag("p", text(R.string.report_best) + " · " + averages.minBy { it.value }.key +
                " / " + text(R.string.report_worst) + " · " + averages.maxBy { it.value }.key)
        }
        append("<table><tr>")
        listOf(R.string.report_week, R.string.report_days, R.string.report_mean).forEach { tag("th", text(it)) }
        append("</tr>")
        weeks.forEach { (monday, scores) ->
            append("<tr>")
            tag("td", monday.toString())
            tag("td", scores.size.toString())
            tag("td", "%.2f".format(scores.average()))
            append("</tr>")
        }
        append("</table>")
    }
    val byMedicine = doses.groupBy { it.medicineId }
    val schedules = profile.medicineAssignments.associateBy { it.medicineId }
    section(R.string.report_meds, (schedules.keys + byMedicine.keys).map { id ->
        val records = byMedicine[id].orEmpty()
        val name = medicines.find { it.id == id }?.name ?: records.firstOrNull()?.medicineName ?: "—"
        val expected = schedules[id]?.let { it.timesPerDay * (to.toEpochDay() - from.toEpochDay() + 1) }
        name + " · " + records.size + (expected?.let { " / ~$it" } ?: "")
    })
    tag("p", text(R.string.report_schedule))
    section(R.string.report_calibration, calibrateDiary(profile, entries, doses).flatMap { it.suggestions }.map {
        val level = when (it.level) {
            "moderate" -> SeverityLevel.Moderate
            "high" -> SeverityLevel.High
            else -> SeverityLevel.VeryHigh
        }
        pollen(it.pollenType) + " · " + severity(level) + " · " + it.currentValue + " → " + it.suggestedValue
    })
    val discovery = analyzeDiary(profile, entries, doses)
    section(R.string.report_correlations, discovery.results.filter {
        discovery.overallDataStatus == DataStatus.SUFFICIENT && it.dataStatus == DataStatus.SUFFICIENT
    }.map {
        val confidence = when (it.confidence) {
            Confidence.LOW -> R.string.calibration_confidence_low
            Confidence.MODERATE -> R.string.calibration_confidence_moderate
            Confidence.HIGH -> R.string.calibration_confidence_high
        }
        pollen(it.pollenType) + " · " + "%.2f".format(it.correlationScore) + " · " + text(confidence)
    })
    tag("p", text(R.string.report_note))
}
