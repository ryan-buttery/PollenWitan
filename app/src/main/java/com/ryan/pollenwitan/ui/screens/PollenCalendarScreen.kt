package com.ryan.pollenwitan.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import com.ryan.pollenwitan.domain.model.*
import java.time.Month
import java.time.format.TextStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ryan.pollenwitan.R
import com.ryan.pollenwitan.domain.model.PollenSeasonCalendar
import com.ryan.pollenwitan.domain.model.SeasonStatus
import com.ryan.pollenwitan.ui.theme.SeverityColors
import com.ryan.pollenwitan.ui.theme.localizedName
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun PollenCalendarScreen() {
    val today = LocalDate.now()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.calendar_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.calendar_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(LocalConfiguration.current.locales[0])
        val sortedEntries = PollenSeasonCalendar.seasons.entries.sortedBy { it.value.start }
        SeasonTimeline(today)
        Spacer(Modifier.height(12.dp))

        sortedEntries.forEach { (pollenType, season) ->
            val status = season.statusOn(today)
            val preSeasonDate = season.preSeasonStart(today.year)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Status indicator
                    val dotColor = when (status) {
                        SeasonStatus.InSeason -> SeverityColors.High
                        SeasonStatus.PreSeason -> SeverityColors.Moderate
                        SeasonStatus.OffSeason -> SeverityColors.None
                    }
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pollenType.localizedName(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.calendar_season_range,
                                season.start.atYear(today.year).format(dateFormatter),
                                season.end.atYear(today.year).format(dateFormatter)
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(
                                R.string.calendar_pre_season_from,
                                preSeasonDate.format(dateFormatter)
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        val statusLabel = when (status) {
                            SeasonStatus.InSeason -> R.string.calendar_in_season
                            SeasonStatus.PreSeason -> R.string.calendar_pre_season_now
                            SeasonStatus.OffSeason -> R.string.calendar_legend_off_season
                        }
                        Text(
                            text = stringResource(statusLabel),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Legend
        Text(
            text = stringResource(R.string.calendar_legend_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        LegendRow(color = SeverityColors.High, label = stringResource(R.string.calendar_legend_in_season))
        LegendRow(color = SeverityColors.Moderate, label = stringResource(R.string.calendar_legend_pre_season))
        LegendRow(color = SeverityColors.None, label = stringResource(R.string.calendar_legend_off_season))

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.calendar_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun LegendRow(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(
        modifier = Modifier.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

// Opaque fills keep active months distinct from the off-season track across both themes.
internal fun calendarShades(background: Color): List<Color> =
    if (background.luminance() < 0.5f) {
        listOf(Color(0xFF203B2C), Color(0xFF4CA68F), Color(0xFF8BDA83), Color(0xFFE4FF99))
    } else {
        listOf(Color(0xFFE0D9CC), Color(0xFF40815C), Color(0xFF23583B), Color(0xFF0D3520))
    }

@Composable
private fun SeasonTimeline(today: LocalDate) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = MaterialTheme.colorScheme
    val shades = calendarShades(colors.background)
    var selected by remember { mutableStateOf<PollenType?>(null) }
    Text(stringResource(R.string.season_now, today.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)),
        style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Column(Modifier.fillMaxWidth().drawBehind {
        val x = size.width * (today.monthValue - .5f) / 12
        drawLine(colors.onSurface, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
    }) {
        PollenSeasonCalendar.seasons.keys.forEach { type ->
            Column(Modifier.fillMaxWidth().clickable { selected = if (selected == type) null else type }
                .padding(vertical = 5.dp)) {
                Text(type.localizedName(), style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.background(colors.background).padding(end = 4.dp))
                Row(Modifier.fillMaxWidth().height(20.dp), verticalAlignment = Alignment.Bottom) {
                    Month.entries.forEach { month ->
                        val level = type.typicalIntensity(month.value)
                        // Height also communicates intensity without relying on colour.
                        Box(Modifier.weight(1f).height((5 + level * 5).dp)
                            .padding(horizontal = 1.dp)
                            .background(shades[level])
                            .drawBehind {
                                if (month == today.month) {
                                    val ink = if (level == 0) colors.onSurface else colors.background
                                    drawLine(ink, Offset(size.width / 2, 0f),
                                        Offset(size.width / 2, size.height), 2.dp.toPx())
                                }
                            })
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        Month.entries.forEach { month ->
            Text(month.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (month == today.month) FontWeight.Bold else FontWeight.Normal,
                color = colors.onSurface)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf(R.string.severity_low, R.string.severity_moderate, R.string.severity_high)
            .forEachIndexed { index, label -> LegendRow(shades[index + 1], stringResource(label)) }
    }
    selected?.let { type ->
        val entry = CrossReactivityData.entries.first { it.pollenType == type }
        Text(stringResource(R.string.season_related, type.localizedName(), stringResource(entry.foodsRes)),
            modifier = Modifier.padding(vertical = 8.dp))
    }
}
