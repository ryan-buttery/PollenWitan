package com.ryan.pollenwitan.widget

import android.content.Context
import android.graphics.Paint
import androidx.compose.runtime.*
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import com.ryan.pollenwitan.ui.theme.toLabel
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ryan.pollenwitan.MainActivity
import com.ryan.pollenwitan.R

class PollenWidget : GlanceAppWidget() {
    // Exact keeps the actual width on pre-Android 12 launchers too.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val version = WidgetDataProvider.generation.value
        val initial = WidgetDataProvider.fetch(context)
        provideContent {
            val data by produceState(initial) {
                WidgetDataProvider.generation.collect {
                    if (it != version) value = WidgetDataProvider.fetch(context)
                }
            }
            WidgetContent(data, context)
        }
    }
}

@Composable
@androidx.glance.GlanceComposable
private fun WidgetLayout.Line(text: String, modifier: GlanceModifier = GlanceModifier, bold: Boolean = false) {
    Text(text, modifier.padding(vertical = lineInsetDp.dp), style = TextStyle(
        color = ColorProvider(if (bold) Color(0xFFBDFFBE) else Color(0xFFF2FFF2)),
        fontSize = ((if (bold) 14 else 13) + extraTextSp).sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    ), maxLines = 1)
}

@Composable
@androidx.glance.GlanceComposable
private fun WidgetContent(data: PollenWidgetData, context: Context) {
    val size = LocalSize.current
    val scale = context.resources.configuration.fontScale.coerceAtLeast(1f)
    val layout = data.layoutFor(size.width.value, size.height.value, scale)
    val contentWidth = (size.width.value - 16) / scale
    // Measure the actual localised label and values before falling back to an abbreviation.
    val paint = remember(layout.extraTextSp) { Paint().apply { textSize = 13f + layout.extraTextSp } }
    fun readingText(item: WidgetAllergenReading): String {
        val values = " " + item.value + if (layout.detail == WidgetDetail.Expanded) " / " + item.peak else ""
        val full = item.name + values
        return if (paint.measureText(full) + 6 <= contentWidth / layout.columns) full
            else item.abbreviation + values
    }
    val expanded = layout.detail == WidgetDetail.Expanded
    val launch = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val highest = data.readings.firstOrNull()
    val summary = highest?.severity?.toLabel(context) ?: context.getString(R.string.widget_no_data)
    val incomplete = data.readings.any { it.severity == null }
    val stale = if (data.stale) context.getString(R.string.widget_stale) + " · " else ""
    Box(GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(Color(0xCC0A1F0A))
        .clickable(actionStartActivity(launch)).padding(horizontal = 8.dp, vertical = WIDGET_VERTICAL_INSET.dp),
        contentAlignment = Alignment.CenterStart) {
        Column(GlanceModifier.fillMaxWidth()) {
            if (layout.detail == WidgetDetail.Compact) {
                if (highest?.severity == null || incomplete) {
                    Text(data.message.ifEmpty { context.getString(R.string.widget_no_data) }, style = TextStyle(
                        color = ColorProvider(Color.White), fontSize = 13.sp), maxLines = 2)
                } else {
                    layout.Line(if (data.stale) context.getString(R.string.widget_stale) else summary, bold = true)
                    layout.Line(if (data.stale) data.timestamp else readingText(highest) +
                        if (contentWidth > 220) " · " + data.locationName else "")
                }
            } else {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    layout.Line(data.profileName, GlanceModifier.defaultWeight(), true)
                    layout.Line("↻ " + context.getString(R.string.widget_refresh),
                        GlanceModifier.clickable(actionRunCallback<WidgetRefreshAction>()).padding(REFRESH_INSET.dp))
                }
                if (highest == null) {
                    layout.Line(data.message)
                } else {
                    layout.Line(data.locationName, GlanceModifier.fillMaxWidth())
                    val status = if (incomplete) context.getString(R.string.widget_no_data) else summary
                    val updated = stale + data.timestamp + " · " + data.aqi
                    if (layout.inlineStatus) {
                        layout.Line("$updated · $status", bold = true)
                    } else {
                        layout.Line(updated, bold = true)
                        layout.Line(status + if (expanded) " · " + context.getString(R.string.widget_now_peak) else "")
                    }
                    Column(GlanceModifier.fillMaxWidth()) {
                        val columns = layout.columns
                        data.readings.chunked(columns).forEach { row ->
                            Row(GlanceModifier.fillMaxWidth()) {
                                row.forEach { item ->
                                    layout.Line(readingText(item), GlanceModifier.defaultWeight())
                                }
                            }
                        }
                    }
                    if (expanded && data.medication.isNotEmpty()) layout.Line(data.medication)
                    if (expanded && data.weather.isNotEmpty()) layout.Line(data.weather)
                }
            }
        }
    }
}
