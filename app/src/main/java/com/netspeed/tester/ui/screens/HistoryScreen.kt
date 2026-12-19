package com.netspeed.tester.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netspeed.tester.data.HistoryEntity
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.ui.components.AppCard
import com.netspeed.tester.ui.components.Pill
import com.netspeed.tester.ui.components.ScreenHeader
import com.netspeed.tester.ui.components.SpeedGraph
import com.netspeed.tester.ui.components.fmtMs
import com.netspeed.tester.ui.components.fmtMs1
import com.netspeed.tester.ui.components.fmtSec
import com.netspeed.tester.ui.theme.NetColors
import com.netspeed.tester.ui.viewmodel.HistoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun csv(list: List<HistoryEntity>, unit: SpeedUnit): String = buildString {
    val u = unit.label
    append("date,network,mode,download_avg($u),download_peak($u),upload_avg($u),upload_peak($u),ping_ms,jitter_ms,duration_s,server\n")
    val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    fun n(v: Double?): String = v?.let { String.format(Locale.US, "%.3f", unit.convert(it)) } ?: ""
    fun m(v: Double?): String = v?.let { String.format(Locale.US, "%.2f", it) } ?: ""
    list.forEach { e ->
        append(df.format(Date(e.timestamp))).append(',')
        append(e.networkType).append(',').append(e.mode).append(',')
        append(n(e.downloadBps)).append(',').append(n(e.downloadPeakBps)).append(',')
        append(n(e.uploadBps)).append(',').append(n(e.uploadPeakBps)).append(',')
        append(m(e.pingMs)).append(',').append(m(e.jitterMs)).append(',')
        append(String.format(Locale.US, "%.1f", e.durationMs / 1000.0)).append(',')
        append(e.server).append('\n')
    }
}

@Composable
fun HistoryScreen(vm: HistoryViewModel, onBack: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val unit = settings.unit
    var confirm by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader("History", onBack = onBack, actions = {
            if (!items.isNullOrEmpty()) {
                IconButton(onClick = {
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "NetSpeed history (CSV)")
                        putExtra(Intent.EXTRA_TEXT, csv(items ?: emptyList(), unit))
                    }
                    context.startActivity(Intent.createChooser(i, "Export history"))
                }) { Icon(Icons.Rounded.Share, "Export history") }
                IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.DeleteSweep, "Clear history") }
            }
        })
        val list = items
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.History, null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text("No tests yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Your completed speed tests will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { SummaryCard(list, unit) }
                items(list, key = { it.id }) { HistoryCard(it, unit) { vm.delete(it.id) } }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear history?") },
            text = { Text("All saved test results will be permanently deleted.") },
            confirmButton = { TextButton(onClick = { vm.clear(); confirm = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SummaryCard(list: List<HistoryEntity>, unit: SpeedUnit) {
    val cs = MaterialTheme.colorScheme
    val downs = list.mapNotNull { it.downloadBps }
    val ups = list.mapNotNull { it.uploadBps }
    val pings = list.mapNotNull { it.pingMs }
    val trend = list.take(20).reversed().mapNotNull { it.downloadBps?.toFloat() }
    AppCard {
        Text("Overview", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
        Text("${list.size} tests", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Mini("Avg download", downs.takeIf { it.isNotEmpty() }?.let { "${unit.format(it.average())} ${unit.label}" } ?: "—", Modifier.weight(1f))
            Mini("Best download", downs.maxOrNull()?.let { "${unit.format(it)} ${unit.label}" } ?: "—", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Mini("Best upload", ups.maxOrNull()?.let { "${unit.format(it)} ${unit.label}" } ?: "—", Modifier.weight(1f))
            Mini("Lowest ping", pings.minOrNull()?.let { "${fmtMs(it)} ms" } ?: "—", Modifier.weight(1f))
        }
        if (trend.size >= 2) {
            Spacer(Modifier.height(12.dp))
            Text("Download trend (last ${trend.size})", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            SpeedGraph(trend, cs.primary, Modifier.fillMaxWidth().height(70.dp))
        }
    }
}

@Composable
private fun HistoryCard(e: HistoryEntity, unit: SpeedUnit, onDelete: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AppCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(e.timestamp)),
                    fontWeight = FontWeight.SemiBold
                )
                Text(e.mode.lowercase().replaceFirstChar { it.uppercase() } + " test", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            Pill(e.networkType, cs.secondary)
            Spacer(Modifier.size(8.dp))
            Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, "Delete", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpeedBox("DOWNLOAD AVG", e.downloadBps?.let { unit.format(it) } ?: "—", e.downloadPeakBps?.let { unit.format(it) } ?: "—", unit.label, cs.primary, Modifier.weight(1f))
            SpeedBox("UPLOAD AVG", e.uploadBps?.let { unit.format(it) } ?: "—", e.uploadPeakBps?.let { unit.format(it) } ?: "—", unit.label, NetColors.Violet, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Mini("Avg ping", e.pingMs?.let { "${fmtMs(it)} ms" } ?: "—", Modifier.weight(1f))
            Mini("Jitter", e.jitterMs?.let { "${fmtMs1(it)} ms" } ?: "—", Modifier.weight(1f))
            Mini("Duration", "${fmtSec(e.durationMs)} s", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(e.server, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun SpeedBox(label: String, avg: String, peak: String, unit: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(color.copy(alpha = 0.13f)).padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(avg, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text("$unit · peak $peak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Mini(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
    }
}
