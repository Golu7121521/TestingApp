package com.netpulse.speedtester

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netpulse.speedtester.ui.components.LiveSpeedGraph
import com.netpulse.speedtester.ui.components.SpeedometerGauge
import com.netpulse.speedtester.ui.theme.AmberAccent
import com.netpulse.speedtester.ui.theme.BgDeep
import com.netpulse.speedtester.ui.theme.BorderSubtle
import com.netpulse.speedtester.ui.theme.CyanAccent
import com.netpulse.speedtester.ui.theme.CyanGlow
import com.netpulse.speedtester.ui.theme.EmeraldAccent
import com.netpulse.speedtester.ui.theme.NetPulseTheme
import com.netpulse.speedtester.ui.theme.PurpleAccent
import com.netpulse.speedtester.ui.theme.PurpleGlow
import com.netpulse.speedtester.ui.theme.RoseAccent
import com.netpulse.speedtester.ui.theme.SurfaceCard
import com.netpulse.speedtester.ui.theme.SurfaceCardAlt
import com.netpulse.speedtester.ui.theme.TextMuted
import com.netpulse.speedtester.ui.theme.TextPrimary
import com.netpulse.speedtester.ui.theme.TextSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NetPulseTheme {
                NetPulseApp()
            }
        }
    }
}

@Composable
fun NetPulseApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { SpeedTestEngine() }
    val historyRepo = remember { HistoryRepository(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var uiState by remember {
        mutableStateOf(
            SpeedTestUiState(networkType = NetworkUtils.getNetworkType(context))
        )
    }
    var historyList by remember { mutableStateOf(historyRepo.loadHistory()) }
    var runningJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(selectedTab) {
        uiState = uiState.copy(networkType = NetworkUtils.getNetworkType(context))
    }

    val isTesting = uiState.phase == TestPhase.PING ||
        uiState.phase == TestPhase.DOWNLOAD ||
        uiState.phase == TestPhase.UPLOAD

    fun stopTest() {
        runningJob?.cancel()
        runningJob = null
        uiState = uiState.copy(
            phase = TestPhase.IDLE,
            liveSpeedMbps = 0.0,
            progress = 0f
        )
    }

    fun startTest() {
        val netType = NetworkUtils.getNetworkType(context)
        if (!NetworkUtils.isOnline(context)) {
            uiState = uiState.copy(
                phase = TestPhase.ERROR,
                networkType = "Offline",
                errorMessage = "No active internet connection detected."
            )
            return
        }

        runningJob?.cancel()
        runningJob = scope.launch {
            uiState = SpeedTestUiState(
                phase = TestPhase.PING,
                networkType = netType,
                progress = 0.05f
            )

            try {
                // 1. Ping & Jitter
                val (ping, jitter) = engine.measurePingAndJitter { livePing, liveJitter, p ->
                    uiState = uiState.copy(
                        pingMs = livePing,
                        jitterMs = liveJitter,
                        progress = p * 0.15f
                    )
                }

                // 2. Download
                uiState = uiState.copy(
                    phase = TestPhase.DOWNLOAD,
                    pingMs = ping,
                    jitterMs = jitter,
                    liveSpeedMbps = 0.0
                )
                val dlSamples = mutableListOf<Float>()
                val finalDownload = engine.measureDownload { liveMbps, p ->
                    dlSamples.add(liveMbps.toFloat())
                    uiState = uiState.copy(
                        liveSpeedMbps = liveMbps,
                        downloadMbps = liveMbps,
                        downloadSamples = dlSamples.toList(),
                        progress = 0.15f + p * 0.45f
                    )
                }

                // 3. Upload
                uiState = uiState.copy(
                    phase = TestPhase.UPLOAD,
                    downloadMbps = finalDownload,
                    liveSpeedMbps = 0.0
                )
                val ulSamples = mutableListOf<Float>()
                val finalUpload = engine.measureUpload { liveMbps, p ->
                    ulSamples.add(liveMbps.toFloat())
                    uiState = uiState.copy(
                        liveSpeedMbps = liveMbps,
                        uploadMbps = liveMbps,
                        uploadSamples = ulSamples.toList(),
                        progress = 0.60f + p * 0.40f
                    )
                }

                // 4. Completed
                uiState = uiState.copy(
                    phase = TestPhase.COMPLETED,
                    liveSpeedMbps = finalDownload,
                    downloadMbps = finalDownload,
                    uploadMbps = finalUpload,
                    pingMs = ping,
                    jitterMs = jitter,
                    progress = 1f
                )

                val saved = SpeedTestResult(
                    networkType = netType,
                    downloadMbps = finalDownload,
                    uploadMbps = finalUpload,
                    pingMs = ping,
                    jitterMs = jitter
                )
                historyList = historyRepo.saveResult(saved)
            } catch (_: CancellationException) {
                // User cancelled
            } catch (e: Exception) {
                uiState = uiState.copy(
                    phase = TestPhase.ERROR,
                    errorMessage = e.message ?: "Speed test failed. Please try again."
                )
            }
        }
    }

    Scaffold(
        containerColor = BgDeep,
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceCard,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Speed, contentDescription = "Speed Test") },
                    label = { Text("Speed Test", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyanAccent,
                        selectedTextColor = CyanAccent,
                        indicatorColor = CyanAccent.copy(alpha = 0.15f),
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.History, contentDescription = "History") },
                    label = { Text("History", fontWeight = FontWeight.SemiBold) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = CyanAccent,
                        selectedTextColor = CyanAccent,
                        indicatorColor = CyanAccent.copy(alpha = 0.15f),
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    )
                )
            }
        }
    ) { innerPadding ->
        if (selectedTab == 0) {
            SpeedTestScreen(
                state = uiState,
                isTesting = isTesting,
                onStartStop = { if (isTesting) stopTest() else startTest() },
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            HistoryScreen(
                history = historyList,
                onDeleteItem = { id -> historyList = historyRepo.deleteResult(id) },
                onClearAll = { historyList = historyRepo.clearAll() },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
fun SpeedTestScreen(
    state: SpeedTestUiState,
    isTesting: Boolean,
    onStartStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "NETPULSE",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "Network Diagnostics",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }

            Row(
                modifier = Modifier
                    .background(SurfaceCard, RoundedCornerShape(50))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val online = state.networkType != "Offline"
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(if (online) EmeraldAccent else RoseAccent, CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = state.networkType,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Speedometer Gauge
        SpeedometerGauge(
            speedMbps = state.liveSpeedMbps,
            phase = state.phase
        )

        // Progress Indicator while testing
        AnimatedVisibility(visible = isTesting) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (state.phase == TestPhase.UPLOAD) PurpleAccent else CyanAccent,
                    trackColor = SurfaceCardAlt
                )
            }
        }

        // Error Banner
        if (state.phase == TestPhase.ERROR && state.errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .background(RoseAccent.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .border(1.dp, RoseAccent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = state.errorMessage,
                    color = RoseAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Start / Stop Action Button
        val buttonGradient = if (isTesting) {
            Brush.horizontalGradient(listOf(RoseAccent, Color(0xFFBE123C)))
        } else {
            Brush.horizontalGradient(listOf(CyanGlow, CyanAccent))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(buttonGradient)
                .clickable { onStartStop() },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isTesting) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isTesting) Color.White else Color(0xFF04141D),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isTesting) "STOP TEST" else if (state.phase == TestPhase.COMPLETED) "TEST AGAIN" else "START SPEED TEST",
                    color = if (isTesting) Color.White else Color(0xFF04141D),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2x2 Metrics Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                title = "DOWNLOAD",
                value = formatVal(state.downloadMbps),
                unit = "Mbps",
                accent = CyanAccent,
                icon = Icons.Rounded.ArrowDownward,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                title = "UPLOAD",
                value = formatVal(state.uploadMbps),
                unit = "Mbps",
                accent = PurpleAccent,
                icon = Icons.Rounded.ArrowUpward,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                title = "PING",
                value = if (state.pingMs > 0) String.format(Locale.US, "%.0f", state.pingMs) else "--",
                unit = "ms",
                accent = EmeraldAccent,
                icon = Icons.Rounded.NetworkCheck,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                title = "JITTER",
                value = if (state.jitterMs > 0) String.format(Locale.US, "%.1f", state.jitterMs) else "--",
                unit = "ms",
                accent = AmberAccent,
                icon = Icons.Rounded.GraphicEq,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Real-time Speed Graph
        val activeSamples = if (state.phase == TestPhase.UPLOAD || (state.phase == TestPhase.COMPLETED && state.uploadSamples.isNotEmpty() && state.downloadSamples.isEmpty())) {
            state.uploadSamples
        } else {
            state.downloadSamples
        }
        val graphColor = if (state.phase == TestPhase.UPLOAD) PurpleAccent else CyanAccent
        val graphTitle = if (state.phase == TestPhase.UPLOAD) "UPLOAD TELEMETRY" else "DOWNLOAD TELEMETRY"

        LiveSpeedGraph(
            samples = activeSamples,
            accentColor = graphColor,
            title = graphTitle
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Server Info & Quality Insights
        if (state.phase == TestPhase.COMPLETED) {
            QualityInsightsCard(
                downloadMbps = state.downloadMbps,
                pingMs = state.pingMs
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceCard, RoundedCornerShape(14.dp))
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = CyanAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("TEST SERVER", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(state.serverName, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text("AUTO EDGE", color = EmeraldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    unit: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(SurfaceCard, RoundedCornerShape(18.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = unit,
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}

@Composable
fun QualityInsightsCard(downloadMbps: Double, pingMs: Double) {
    val streamingGrade = when {
        downloadMbps >= 35 -> "4K Ultra HD" to EmeraldAccent
        downloadMbps >= 10 -> "1080p Full HD" to CyanAccent
        else -> "Standard HD" to AmberAccent
    }
    val gamingGrade = when {
        pingMs in 1.0..45.0 -> "Optimal" to EmeraldAccent
        pingMs in 45.1..90.0 -> "Playable" to AmberAccent
        else -> "High Latency" to RoseAccent
    }
    val callsGrade = when {
        downloadMbps >= 8 && pingMs <= 100 -> "Crystal Clear" to EmeraldAccent
        else -> "Moderate" to AmberAccent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard, RoundedCornerShape(18.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Text(
            text = "CONNECTION QUALITY",
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            QualityBadge("Streaming", streamingGrade.first, streamingGrade.second, Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            QualityBadge("Gaming", gamingGrade.first, gamingGrade.second, Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            QualityBadge("Video Calls", callsGrade.first, callsGrade.second, Modifier.weight(1f))
        }
    }
}

@Composable
fun QualityBadge(label: String, status: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(SurfaceCardAlt, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, color = TextMuted, fontSize = 10.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = status, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun HistoryScreen(
    history: List<SpeedTestResult>,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "TEST HISTORY",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "${history.size} recorded tests",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }

            if (history.isNotEmpty()) {
                Text(
                    text = "Clear All",
                    color = RoseAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onClearAll() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (history.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No speed tests recorded yet",
                        color = TextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Run a test to save results here",
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            val avgDown = history.map { it.downloadMbps }.average()
            val peakDown = history.maxOf { it.downloadMbps }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummaryChip("AVG DOWNLOAD", "${formatVal(avgDown)} Mbps", CyanAccent, Modifier.weight(1f))
                SummaryChip("PEAK SPEED", "${formatVal(peakDown)} Mbps", PurpleAccent, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(history, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceCard, RoundedCornerShape(16.dp))
                            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.networkType,
                                    color = CyanAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "  •  ${formatter.format(Date(item.timestamp))}",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(
                                onClick = { onDeleteItem(item.id) },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete",
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HistoryStat("DOWN", "${formatVal(item.downloadMbps)} Mbps", CyanAccent)
                            HistoryStat("UP", "${formatVal(item.uploadMbps)} Mbps", PurpleAccent)
                            HistoryStat("PING", "${String.format(Locale.US, "%.0f", item.pingMs)} ms", EmeraldAccent)
                            HistoryStat("JITTER", "${String.format(Locale.US, "%.1f", item.jitterMs)} ms", AmberAccent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SummaryChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(SurfaceCardAlt, RoundedCornerShape(14.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(text = label, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, color = color, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun HistoryStat(label: String, value: String, color: Color) {
    Column {
        Text(text = label, color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private fun formatVal(value: Double): String {
    return if (value > 0.0) String.format(Locale.US, "%.1f", value) else "--"
}
