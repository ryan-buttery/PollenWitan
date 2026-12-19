package com.ryan.pollenwitan.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ryan.pollenwitan.ui.theme.DarkForestColors
import com.ryan.pollenwitan.ui.theme.LightForestColors
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }

    @Test fun activeMonthsStandOutAndIncreaseInContrast() {
        for (theme in listOf(DarkForestColors, LightForestColors)) {
            val shades = calendarShades(theme.Dark)
            for (background in listOf(theme.Dark, theme.Mid, shades.first())) {
                val ratios = shades.drop(1).map { contrast(it, background) }
                assertTrue(ratios.all { it >= 3f })
                assertTrue(ratios.zipWithNext().all { (lower, higher) -> higher > lower })
            }
            assertTrue(contrast(theme.Text, shades.first()) >= 3f)
            assertTrue(contrast(theme.Text, theme.Light) >= 4.5f)
        }
    }
}
