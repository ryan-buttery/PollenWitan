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

internal const val WIDGET_VERTICAL_INSET = 4
internal const val REFRESH_INSET = 6

internal data class WidgetLayout(
    val detail: WidgetDetail,
    val columns: Int,
    val inlineStatus: Boolean,
    val extraTextSp: Int,
    val lineInsetDp: Int
)

internal fun PollenWidgetData.layoutFor(width: Float, height: Float, fontScale: Float): WidgetLayout {
    val scale = fontScale.coerceAtLeast(1f)
    val textWidth = width / scale
    val footerRows = listOf(medication, weather).count { it.isNotEmpty() }

    // Budget one padded Android TextView per line, plus the refresh target and outer insets.
    // Use the same column count here and when rendering so a wrapped row is always counted.
    fun fit(detail: WidgetDetail, columns: Int, inline: Boolean): WidgetLayout? {
        val compact = detail == WidgetDetail.Compact
        val rows = when {
            compact -> 2
            readings.isEmpty() -> 2
            else -> {
                val header = if (inline) 3 else 4
                val footer = if (detail == WidgetDetail.Expanded) footerRows else 0
                header + (readings.size + columns - 1) / columns + footer
            }
        }
        val fixed = 2 * WIDGET_VERTICAL_INSET + if (compact) 0 else 2 * REFRESH_INSET
        val spare = (height - fixed) / rows - 20 * scale
        if (!compact && spare < 0) return null

        // Tall launcher cells can afford slightly larger type and space between lines.
        val extra = if (textWidth >= 320 || (compact && textWidth >= 160)) {
            (spare / (2 * scale)).toInt().coerceIn(0, 2)
        } else 0
        val inset = ((spare - extra * 2 * scale) / 2).toInt().coerceIn(0, 4)
        return WidgetLayout(detail, columns, inline, extra, inset)
    }

    if (textWidth >= 265 && readings.isNotEmpty()) {
        fit(WidgetDetail.Expanded, if (textWidth >= 465) 3 else 2, false)?.let { return it }
    }
    if (textWidth >= 210) {
        val inline = textWidth >= 270 && !stale
        fit(WidgetDetail.Standard, if (textWidth >= 270) 3 else 2, inline)?.let { return it }
    }
    return checkNotNull(fit(WidgetDetail.Compact, 1, false))
}
