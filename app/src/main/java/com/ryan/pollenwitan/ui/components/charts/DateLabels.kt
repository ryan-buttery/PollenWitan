package com.ryan.pollenwitan.ui.components.charts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// Space ticks evenly, including both endpoints, rather than appending a crowded last tick.
internal fun dateIndices(count: Int, available: Float, spacing: Float): List<Int> {
    if (count <= 0 || available < 0 || spacing <= 0) return emptyList()
    if (count == 1) return listOf(0)
    val intervals = count - 1
    val stride = kotlin.math.ceil(spacing * intervals / available.coerceAtLeast(1f)).toInt().coerceAtLeast(1)
    val ticks = intervals / stride
    if (ticks == 0) return listOf(0)
    return (0..ticks).map { (it.toFloat() * intervals / ticks).roundToInt() }
}

internal fun DrawScope.drawDateLabels(
    dates: List<LocalDate>,
    measurer: TextMeasurer,
    color: Color,
    left: Float,
    width: Float,
    top: Float,
    centredOnBars: Boolean
) {
    if (dates.isEmpty() || width <= 0f) return
    val style = TextStyle(color = color, fontSize = 9.sp)
    val labelWidth = measurer.measure("88/88", style).size.width.toFloat()
    val inset = if (centredOnBars) width / (2 * dates.size) else 0f
    val span = width - 2 * inset
    val formatter = DateTimeFormatter.ofPattern("d/M")
    val spacing = labelWidth + 8.dp.toPx()
    for (index in dateIndices(dates.size, span, spacing)) {
        val x = if (dates.size == 1) left + width / 2 else left + inset + span * index / dates.lastIndex
        val label = measurer.measure(dates[index].format(formatter), style, softWrap = false)
        val start = (x - label.size.width / 2f).coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
        drawText(label, topLeft = Offset(start, top))
    }
}
