package com.ryan.pollenwitan.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ryan.pollenwitan.R
import com.ryan.pollenwitan.domain.model.*
import com.ryan.pollenwitan.ui.theme.localizedName
import com.ryan.pollenwitan.ui.theme.toLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun LocationComparison(state: ForecastUiState, vm: ForecastViewModel, close: () -> Unit) {
    val places = state.places
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = close) { Text("‹ " + stringResource(R.string.forecast_4_day)) }
        Text(stringResource(R.string.compare_places), style = MaterialTheme.typography.headlineSmall)
        if (places.size < 2) {
            Text(stringResource(R.string.compare_hint))
            return@Column
        }
        var a by remember(places) { mutableStateOf(places[0]) }
        var b by remember(places) { mutableStateOf(places[1]) }
        var retry by remember { mutableIntStateOf(0) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlacePicker(a, places) { if (it == b) b = a; a = it }
            PlacePicker(b, places) { if (it == a) a = b; b = it }
        }
        val result by key(a, b, retry) {
            produceState<Pair<List<ForecastDay>?, List<ForecastDay>?>?>(null) {
                value = vm.compare(a, b)
            }
        }
        val forecasts = result
        if (forecasts == null) {
            CircularProgressIndicator()
            return@Column
        }
        if (forecasts.first == null || forecasts.second == null) {
            TextButton(onClick = { retry++ }) { Text(stringResource(R.string.common_retry)) }
        }
        Text(stringResource(R.string.compare_key))
        val today = LocalDate.now()
        repeat(4) { offset ->
            val date = today.plusDays(offset.toLong())
            val left = forecasts.first?.find { it.date == date }
            val right = forecasts.second?.find { it.date == date }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(date.format(DateTimeFormatter.ofPattern("EEE d MMM")), fontWeight = FontWeight.Bold)
                    Row {
                        Text(a.displayName, Modifier.weight(1f))
                        Text(b.displayName, Modifier.weight(1f))
                    }
                    PollenType.entries.forEach { type ->
                        fun peak(day: ForecastDay?) = day?.peakPollenReadings
                            ?.find { it.type == type && it.available }?.value
                        val threshold = state.selectedProfile?.trackedAllergens?.get(type)
                            ?: UserProfile.defaultThreshold(type)
                        PeakRow(type.localizedName(), peak(left), peak(right)) {
                            SeverityClassifier.pollenSeverity(it, threshold)
                        }
                    }
                    fun aqi(day: ForecastDay?) = day?.takeIf { d -> d.hourlyReadings.any { it.aqiAvailable } }
                        ?.peakAqi?.toDouble()
                    PeakRow("AQI", aqi(left), aqi(right)) { SeverityClassifier.aqiSeverity(it.toInt()) }
                }
            }
        }
    }
}

@Composable
private fun RowScope.PlacePicker(selected: AppLocation, places: List<AppLocation>, select: (AppLocation) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.weight(1f)) {
        OutlinedButton(onClick = { open = true }) { Text(selected.displayName + " ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            places.forEach { place ->
                DropdownMenuItem(text = { Text(place.displayName + " · " +
                    "%.3f, %.3f".format(place.latitude, place.longitude)) },
                    onClick = { select(place); open = false })
            }
        }
    }
}

@Composable
private fun PeakRow(label: String, a: Double?, b: Double?, classify: (Double) -> SeverityLevel) {
    HorizontalDivider()
    Text(label, style = MaterialTheme.typography.labelLarge)
    Row {
        listOf(a to b, b to a).forEach { (value, other) ->
            val worse = value != null && other != null && value > other
            val text = if (value == null) "—" else
                (if (worse) "▲ " else "") + "%.1f".format(value) + " · " + classify(value).toLabel()
            Text(text, Modifier.weight(1f), fontWeight = if (worse) FontWeight.Bold else FontWeight.Normal)
        }
    }
}
