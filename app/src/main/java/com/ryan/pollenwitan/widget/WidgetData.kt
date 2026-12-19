package com.ryan.pollenwitan.widget

import com.ryan.pollenwitan.domain.model.SeverityLevel

data class WidgetAllergenReading(
    val name: String,
    val abbreviation: String,
    val value: String,
    val peak: String,
    val severity: SeverityLevel?
)

data class PollenWidgetData(
    val message: String = "",
    val profileName: String = "",
    val locationName: String = "",
    val timestamp: String = "",
    val readings: List<WidgetAllergenReading> = emptyList(),
    val aqi: String = "",
    val medication: String = "",
    val weather: String = "",
    val stale: Boolean = false
)

enum class WidgetDetail { Compact, Standard, Expanded }

internal fun widgetDetail(width: Float, height: Float, scale: Float): WidgetDetail = when {
    width >= 265 * scale && height >= 260 * scale -> WidgetDetail.Expanded
    width >= 210 * scale && height >= 150 * scale -> WidgetDetail.Standard
    else -> WidgetDetail.Compact
}
