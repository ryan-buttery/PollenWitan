package com.ryan.pollenwitan.ui.screens

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ryan.pollenwitan.R
import com.ryan.pollenwitan.domain.model.UserProfile
import kotlinx.coroutines.*
import java.io.File
import java.time.LocalDate

@Composable
internal fun ReportButton(profiles: List<UserProfile>) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = profiles.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.report_title))
    }
    if (!open || profiles.isEmpty()) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    var selected by remember(profiles) { mutableStateOf(profiles.first()) }
    var from by remember { mutableStateOf(today.minusDays(29).toString()) }
    var to by remember { mutableStateOf(today.toString()) }
    var busy by remember { mutableStateOf(false) }
    val start = runCatching { LocalDate.parse(from) }.getOrNull()
    val end = runCatching { LocalDate.parse(to) }.getOrNull()
    val valid = start != null && end != null && start.year in 1..9999 && start <= end && end <= today

    AlertDialog(
        onDismissRequest = { if (!busy) open = false },
        title = { Text(stringResource(R.string.report_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                profiles.forEach { profile ->
                    FilterChip(selected == profile, { selected = profile }, { Text(profile.displayName) }, enabled = !busy)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TrendRange.MONTH, TrendRange.QUARTER, TrendRange.TWELVE_MONTHS, TrendRange.LAST_YEAR).forEach { range ->
                        val (a, b) = range.dates(today)
                        FilterChip(start == a && end == b, {
                            from = a.toString()
                            to = b.toString()
                        }, { Text(range.chipLabel(today)) }, enabled = !busy)
                    }
                }
                OutlinedTextField(from, { from = it }, label = { Text(stringResource(R.string.report_from)) },
                    singleLine = true, enabled = !busy)
                OutlinedTextField(to, { to = it }, label = { Text(stringResource(R.string.report_to)) },
                    singleLine = true, enabled = !busy)
                if (!valid) Text(stringResource(R.string.report_range), color = MaterialTheme.colorScheme.error)
                Text(stringResource(R.string.report_warning))
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !busy, onClick = {
                if (start == null || end == null) return@TextButton
                busy = true
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) {
                            val html = context.allergyReport(selected, start, end)
                            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
                            dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
                                ?.forEach { it.delete() }
                            val file = File.createTempFile("PollenWitan-$start-", ".html", dir)
                            file.writeText(html)
                            FileProvider.getUriForFile(context, context.packageName + ".reports", file)
                        }
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/html"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = ClipData.newRawUri("PollenWitan", uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, null))
                        open = false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        Toast.makeText(context, R.string.report_failed, Toast.LENGTH_LONG).show()
                    } finally {
                        busy = false
                    }
                }
            }) { Text(stringResource(if (busy) R.string.common_loading else R.string.report_share)) }
        },
        dismissButton = {
            TextButton(onClick = { open = false }, enabled = !busy) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
