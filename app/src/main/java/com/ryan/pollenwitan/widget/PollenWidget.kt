package com.ryan.pollenwitan.widget

import android.content.Context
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
private fun Line(text: String, modifier: GlanceModifier = GlanceModifier, bold: Boolean = false) {
    Text(text, modifier, style = TextStyle(
        color = ColorProvider(if (bold) Color(0xFFBDFFBE) else Color(0xFFF2FFF2)),
        fontSize = if (bold) 14.sp else 13.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    ), maxLines = 1)
}

@Composable
@androidx.glance.GlanceComposable
private fun WidgetContent(data: PollenWidgetData, context: Context) {
    val size = LocalSize.current
    val scale = context.resources.configuration.fontScale.coerceAtLeast(1f)
    val width = size.width.value / scale
    val detail = widgetDetail(size.width.value, size.height.value, scale)
    val expanded = detail == WidgetDetail.Expanded
    val launch = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val highest = data.readings.firstOrNull()
    val summary = highest?.severity?.toLabel(context) ?: context.getString(R.string.widget_no_data)
    val incomplete = data.readings.any { it.severity == null }
    val stale = if (data.stale) context.getString(R.string.widget_stale) + " · " else ""
    Box(GlanceModifier.fillMaxSize().cornerRadius(16.dp).background(Color(0xFF0A1F0A))
        .clickable(actionStartActivity(launch)).padding(8.dp), contentAlignment = Alignment.CenterStart) {
        Column(GlanceModifier.fillMaxWidth()) {
            if (detail == WidgetDetail.Compact) {
                if (highest?.severity == null || incomplete) {
                    Text(data.message.ifEmpty { context.getString(R.string.widget_no_data) }, style = TextStyle(
                        color = ColorProvider(Color.White), fontSize = 13.sp), maxLines = 2)
                } else {
                    Line(if (data.stale) context.getString(R.string.widget_stale) else summary, bold = true)
                    val name = if (width >= 135) highest.name else highest.abbreviation
                    Line(if (data.stale) data.timestamp else name + " " + highest.value +
                        if (width > 220) " · " + data.locationName else "")
                }
            } else {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Line(data.profileName, GlanceModifier.defaultWeight(), true)
                    Line("↻ " + context.getString(R.string.widget_refresh),
                        GlanceModifier.clickable(actionRunCallback<WidgetRefreshAction>()).padding(6.dp))
                }
                if (highest == null) {
                    Line(data.message)
                } else {
                    Line(data.locationName, GlanceModifier.fillMaxWidth())
                    Line(stale + data.timestamp + " · " + data.aqi, bold = true)
                    val status = if (incomplete) context.getString(R.string.widget_no_data) else summary
                    Line(status + if (expanded) " · " + context.getString(R.string.widget_now_peak) else "")
                    Column(GlanceModifier.fillMaxWidth()) {
                        val columns = if (width >= (if (expanded) 465 else 360)) 3 else 2
                        data.readings.chunked(columns).forEach { pair ->
                            Row(GlanceModifier.fillMaxWidth()) {
                                pair.forEach { item ->
                                    val name = if (width / columns >= (if (expanded) 155 else 120)) item.name else item.abbreviation
                                    Line(name + " " + item.value + if (expanded) " / " + item.peak else "",
                                        GlanceModifier.defaultWeight())
                                }
                            }
                        }
                    }
                    if (expanded && data.medication.isNotEmpty()) Line(data.medication)
                    if (expanded && data.weather.isNotEmpty()) Line(data.weather)
                }
            }
        }
    }
}
