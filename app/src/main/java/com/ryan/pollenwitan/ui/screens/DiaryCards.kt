package com.ryan.pollenwitan.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ryan.pollenwitan.R
import com.ryan.pollenwitan.domain.MedicineComparison
import com.ryan.pollenwitan.domain.WeekSummary
import com.ryan.pollenwitan.domain.model.PollenType
import com.ryan.pollenwitan.ui.theme.localizedName
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun WeekCard(week: WeekSummary?, open: () -> Unit) {
    Spacer(Modifier.height(12.dp))
    Card(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.week_heading), style = MaterialTheme.typography.titleMedium)
            if (week == null) Text(stringResource(R.string.week_empty)) else {
                val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
                    .withLocale(LocalConfiguration.current.locales[0])
                Text(stringResource(R.string.week_average, week.average, week.days))
                Text(stringResource(R.string.week_extremes, week.best.date.format(format), week.best.score,
                    week.worst.date.format(format), week.worst.score))
                week.adherence?.let { Text(stringResource(R.string.week_adherence, it)) }
                week.highestPollen?.let { Text(stringResource(R.string.week_pollen, it.localizedName())) }
            }
            Text(stringResource(R.string.nav_symptom_trends) + " →", color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun DiscoveryCard(type: PollenType, open: () -> Unit, dismiss: () -> Unit) {
    Spacer(Modifier.height(12.dp))
    Card(onClick = open, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(stringResource(R.string.insight_strong, type.localizedName()))
            Row {
                TextButton(onClick = open) { Text(stringResource(R.string.discovery_title)) }
                TextButton(onClick = dismiss) { Text(stringResource(R.string.calibration_dismiss)) }
            }
        }
    }
}

@Composable
internal fun MedicineCard(items: List<MedicineComparison>) {
    if (items.isEmpty()) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.med_compare), style = MaterialTheme.typography.titleMedium)
            items.forEach { item ->
                HorizontalDivider()
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.med_counts, item.recordedDays, item.otherDays))
                if (item.recordedMean == null) Text(stringResource(R.string.med_insufficient))
                else {
                    Text(stringResource(R.string.med_means, item.recordedMean, item.otherMean!!))
                    Text(item.percentChange?.let { stringResource(R.string.med_change, it) }
                        ?: stringResource(R.string.med_zero))
                }
            }
            Text(stringResource(R.string.med_caution), style = MaterialTheme.typography.bodySmall)
        }
    }
    Spacer(Modifier.height(16.dp))
}
