package com.speedpulse.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class TestStage(val label: String) {
    IDLE("Ready to measure your connection"),
    PING("Measuring Ping & Jitter..."),
    DOWNLOAD("Testing Download Speed..."),
    UPLOAD("Testing Upload Speed..."),
    DONE("Speed Test Complete"),
    FAILED("Test failed. Check your connection")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Status bar is 70% transparent: a dark tint at 30% opacity over the app's gradient.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.argb(77, 7, 11, 26)),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF070B1A)
            ) {
                SpeedPulseApp()
            }
        }
    }
}

@Composable
fun SpeedPulseApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val history = remember { mutableStateListOf<SpeedTestRecord>() }
    var unit by remember { mutableStateOf(SpeedUnit.load(context)) }
    var update by remember { mutableStateOf<UpdateChecker.Update?>(null) }

    LaunchedEffect(Unit) {
        history.clear()
        history.addAll(HistoryStorage.loadRecords(context))
        update = UpdateChecker.check(BuildConfig.VERSION_NAME)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF070B1A), Color(0xFF101733), Color(0xFF070B1A))
                )
            )
            .statusBarsPadding()
    ) {
        update?.let { found ->
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                UpdateBanner(update = found, onDismiss = { update = null })
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            if (selectedTab == 0) {
                SpeedTestScreen(
                    unit = unit,
                    onToggleUnit = {
                        val next = unit.toggled()
                        next.save(context)
                        unit = next
                    },
                    onTestSaved = { record ->
                        HistoryStorage.saveRecord(context, record)
                        history.add(0, record)
                        if (history.size > 20) history.removeLast()
                    }
                )
            } else {
                HistoryScreen(
                    records = history,
                    unit = unit,
                    onClear = {
                        HistoryStorage.clearAll(context)
                        history.clear()
                    },
                    onExport = { exportHistory(context, history) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0C1228))
                .border(1.dp, Color(0xFF1A2345), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NavTabItem(
                title = "SPEED TEST",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 }
            )
            NavTabItem(
                title = "HISTORY (${history.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 }
            )
        }
    }
}

@Composable
fun NavTabItem(title: String, selected: Boolean, onClick: () -> Unit) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) Color(0xFF00E5FF).copy(alpha = 0.16f) else Color.Transparent,
        label = "tab_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color(0xFF00E5FF) else Color(0xFF7B87B0),
        label = "tab_text"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                1.dp,
                if (selected) Color(0xFF00E5FF).copy(alpha = 0.45f) else Color.Transparent,
                RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp
        )
    }
}

@Composable
fun SpeedTestScreen(
    unit: SpeedUnit,
    onToggleUnit: () -> Unit,
    onTestSaved: (SpeedTestRecord) -> Unit
) {
    val context = LocalContext.current
    val engine = remember { SpeedTestEngine() }
    val scope = rememberCoroutineScope()

    var networkInfo by remember { mutableStateOf(NetworkInfo()) }
    var stage by remember { mutableStateOf(TestStage.IDLE) }
    var currentGaugeMbps by remember { mutableDoubleStateOf(0.0) }
    var pingMs by remember { mutableDoubleStateOf(0.0) }
    var jitterMs by remember { mutableDoubleStateOf(0.0) }
    var downloadMbps by remember { mutableDoubleStateOf(0.0) }
    var uploadMbps by remember { mutableDoubleStateOf(0.0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var loadedPingMs by remember { mutableDoubleStateOf(0.0) }
    var gaugeScale by remember { mutableFloatStateOf(200f) }
    var errorText by remember { mutableStateOf("") }
    var downloadPeak by remember { mutableDoubleStateOf(0.0) }
    var uploadPeak by remember { mutableDoubleStateOf(0.0) }
    var selectedVerdict by remember { mutableIntStateOf(-1) }
    val haptic = LocalHapticFeedback.current

    // Grow the gauge scale as speed rises, so fast links (e.g. 5G at ~800 Mbps) don't pin the needle.
    LaunchedEffect(currentGaugeMbps) {
        if (currentGaugeMbps > gaugeScale * 0.95) {
            gaugeScale = listOf(500f, 1000f, 2500f, 5000f)
                .firstOrNull { currentGaugeMbps <= it * 0.95 } ?: 10000f
        }
    }

    val speedSamples = remember { mutableStateListOf<Float>() }
    val methodText = remember { engine.methodSummary() }

    LaunchedEffect(Unit) {
        networkInfo = engine.fetchNetworkInfo(context)
    }

    val isRunning = stage == TestStage.PING || stage == TestStage.DOWNLOAD || stage == TestStage.UPLOAD

    val animatedSpeed by animateFloatAsState(
        targetValue = currentGaugeMbps.toFloat(),
        animationSpec = tween(durationMillis = 150, easing = LinearEasing),
        label = "speed_anim"
    )

    val activeColor by animateColorAsState(
        targetValue = when (stage) {
            TestStage.PING -> Color(0xFFFFB74D)
            TestStage.DOWNLOAD -> Color(0xFF00E5FF)
            TestStage.UPLOAD -> Color(0xFF8C52FF)
            TestStage.DONE -> Color(0xFF00E676)
            TestStage.FAILED -> Color(0xFFFF6E6E)
            TestStage.IDLE -> Color(0xFF00E5FF)
        },
        animationSpec = tween(400),
        label = "color_anim"
    )

    // Animations follow the real measured speed (0 when idle), not a fixed loop.
    val speedNorm = (animatedSpeed / gaugeScale).coerceIn(0f, 1f)
    val latestSpeedNorm by rememberUpdatedState(speedNorm)
    val radarAngle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = (now - last) / 1_000_000_000f
            last = now
            // Sweep speed: 60 deg/s when slow, up to 360 deg/s at the top of the scale.
            radarAngle.floatValue = (radarAngle.floatValue + dt * (60f + 300f * latestSpeedNorm)) % 360f
        }
    }

    fun startTest() {
        if (isRunning) return
        scope.launch {
            networkInfo = engine.fetchNetworkInfo(context)
            pingMs = 0.0
            jitterMs = 0.0
            downloadMbps = 0.0
            uploadMbps = 0.0
            currentGaugeMbps = 0.0
            progress = 0f
            loadedPingMs = 0.0
            selectedVerdict = -1
            gaugeScale = 200f
            errorText = ""
            downloadPeak = 0.0
            uploadPeak = 0.0
            speedSamples.clear()

            stage = TestStage.PING
            val (p, j) = engine.measurePingAndJitter { curP, curJ ->
                pingMs = curP
                jitterMs = curJ
            }
            pingMs = p
            jitterMs = j

            stage = TestStage.DOWNLOAD
            val (dlResult, dlLoaded) = engine.measureDownloadLoaded { mbps, prog ->
                currentGaugeMbps = mbps
                downloadMbps = mbps
                progress = prog
                speedSamples.add(mbps.toFloat())
                if (speedSamples.size > 40) speedSamples.removeFirst()
            }
            val dl = dlResult.mbps
            downloadPeak = dlResult.peakMbps
            downloadMbps = dl

            stage = TestStage.UPLOAD
            currentGaugeMbps = 0.0
            progress = 0f
            speedSamples.clear()
            val (ulResult, ulLoaded) = engine.measureUploadLoaded { mbps, prog ->
                currentGaugeMbps = mbps
                uploadMbps = mbps
                progress = prog
                speedSamples.add(mbps.toFloat())
                if (speedSamples.size > 40) speedSamples.removeFirst()
            }
            val ul = ulResult.mbps
            uploadPeak = ulResult.peakMbps
            uploadMbps = ul
            loadedPingMs = maxOf(dlLoaded, ulLoaded)
            errorText = listOfNotNull(
                dlResult.error?.let { "Download: $it" },
                ulResult.error?.let { "Upload: $it" }
            ).joinToString(" • ")

            progress = 1f
            if (dl <= 0.0 && ul <= 0.0) {
                // Nothing got through: don't save a bogus 0/0 record.
                currentGaugeMbps = 0.0
                stage = TestStage.FAILED
                return@launch
            }

            // Show the final download figure on the gauge instead of resetting it to 0.
            currentGaugeMbps = dl
            stage = TestStage.DONE
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)

            onTestSaved(
                SpeedTestRecord(
                    timestamp = HistoryStorage.currentTimestamp(),
                    connectionType = networkInfo.connectionType,
                    pingMs = p,
                    jitterMs = j,
                    downloadMbps = dl,
                    uploadMbps = ul,
                    loadedPingMs = loadedPingMs
                )
            )
        }
    }

    fun shareResult() {
        val bloat = Insights.bloatGrade(pingMs, loadedPingMs)
        val file = ShareCard.render(
            context,
            ShareData(
                connection = "${networkInfo.connectionType} • ${networkInfo.isp}",
                download = downloadMbps,
                upload = uploadMbps,
                ping = pingMs,
                loadedPing = loadedPingMs,
                bloatGrade = bloat.grade,
                rating = ratingText(downloadMbps),
                unit = unit
            )
        )
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val caption = "My internet: ↓ ${unit.fmt(downloadMbps)} ${unit.label}  ↑ ${unit.fmt(uploadMbps)} ${unit.label}  ping ${String.format("%.1f", pingMs)} ms.\nTest yours free: ${AppLinks.RELEASES_PAGE}"

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share your result"))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "SPEEDPULSE",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF131B38))
                    .border(1.dp, Color(0xFF23305E), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(activeColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${networkInfo.connectionType} • ${networkInfo.isp}",
                    color = Color(0xFFC5CEE8),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${networkInfo.serverLocation} • IP: ${networkInfo.ipAddress}",
                color = Color(0xFF7B87B0),
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Unit: ${unit.label}  ⇄",
                color = Color(0xFF00E5FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF00E5FF).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .clickable { onToggleUnit() }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(250.dp)
        ) {
            if (isRunning) {
                RadarRing(
                    rotation = radarAngle.floatValue,
                    accentColor = activeColor,
                    modifier = Modifier.size(248.dp)
                )
            }
            SpeedometerGauge(
                maxSpeed = gaugeScale,
                speedMbps = animatedSpeed,
                accentColor = activeColor,
                modifier = Modifier.fillMaxSize()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = unit.fmt(animatedSpeed.toDouble()),
                    color = Color.White,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = unit.label,
                    color = Color(0xFF8E99C1),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stage.label,
                    color = activeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        AnimatedVisibility(
            visible = stage == TestStage.DOWNLOAD || stage == TestStage.UPLOAD,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LiveSpeedGraph(
                    samples = speedSamples,
                    lineColor = activeColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF10162E))
                        .border(1.dp, activeColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(6.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = activeColor,
                    trackColor = Color(0xFF1F2747)
                )
            }
        }

        if (stage == TestStage.FAILED) {
            Text(
                text = "Couldn't reach the test server. Check your connection and tap RETRY.",
                color = Color(0xFFFF6E6E),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (stage == TestStage.DONE) {
            val rating = when {
                downloadMbps >= 100 -> "EXCELLENT • 4K Streaming & Gaming"
                downloadMbps >= 35 -> "GREAT • HD Video & Smooth Calls"
                downloadMbps >= 10 -> "GOOD • Everyday Browsing"
                else -> "SLOW • Check Your Signal"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF00E676).copy(alpha = 0.12f))
                    .border(1.dp, Color(0xFF00E676).copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rating,
                    color = Color(0xFF00E676),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "SHARE",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF00E676).copy(alpha = 0.25f))
                        .clickable { shareResult() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(
                text = methodText,
                color = Color(0xFF6F7BA3),
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            val bloat = Insights.bloatGrade(pingMs, loadedPingMs)
            val verdicts = Insights.useCaseVerdicts(downloadMbps, uploadMbps, pingMs, jitterMs, bloat)
            Text(
                text = if (bloat.grade == "--") {
                    "Latency under load: not measured"
                } else {
                    "Latency under load: Grade ${bloat.grade} (+${String.format("%.0f", bloat.addedMs)} ms)"
                },
                color = Color(0xFF9AA6CC),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                verdicts.forEachIndexed { index, verdict ->
                    val tint = levelColor(verdict.level)
                    val isSelected = selectedVerdict == index
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(tint.copy(alpha = if (isSelected) 0.25f else 0.10f))
                            .border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .clickable { selectedVerdict = if (isSelected) -1 else index }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = verdict.label,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = levelLabel(verdict.level),
                            color = tint,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (selectedVerdict in verdicts.indices) {
                Text(
                    text = verdicts[selectedVerdict].reason,
                    color = Color(0xFFC5CEE8),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (stage == TestStage.DONE) {
            Text(
                text = "Average over the test  •  Peak ↓ ${unit.fmt(downloadPeak)} ${unit.label}  ↑ ${unit.fmt(uploadPeak)} ${unit.label}",
                color = Color(0xFF9AA6CC),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (errorText.isNotEmpty()) {
            Text(
                text = "Couldn't measure: $errorText",
                color = Color(0xFFFF6E6E),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "PING",
                    value = if (pingMs > 0) String.format("%.1f", pingMs) else "--",
                    unit = "ms",
                    accent = Color(0xFFFFB74D),
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "JITTER",
                    value = if (jitterMs > 0) String.format("%.1f", jitterMs) else "--",
                    unit = "ms",
                    accent = Color(0xFFFF8A65),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "AVG DOWNLOAD",
                    value = if (downloadMbps > 0) unit.fmt(downloadMbps) else "--",
                    unit = unit.label,
                    accent = Color(0xFF00E5FF),
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "AVG UPLOAD",
                    value = if (uploadMbps > 0) unit.fmt(uploadMbps) else "--",
                    unit = unit.label,
                    accent = Color(0xFF8C52FF),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(96.dp)
                .scale((1f + 0.04f * speedNorm))
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(activeColor.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                .border(2.5.dp, activeColor, CircleShape)
                .clickable(enabled = !isRunning) { startTest() }
        ) {
            Text(
                text = when {
                    isRunning -> "..."
                    stage == TestStage.DONE || stage == TestStage.FAILED -> "RETRY"
                    else -> "GO"
                },
                color = Color.White,
                fontSize = if (stage == TestStage.DONE || stage == TestStage.FAILED) 18.sp else 24.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
fun HistoryScreen(
    records: List<SpeedTestRecord>,
    unit: SpeedUnit,
    onClear: () -> Unit,
    onExport: () -> Unit
) {
    val summary = Insights.summarize(records)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TEST HISTORY",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp
            )
            if (records.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionChip(text = "EXPORT", color = Color(0xFF00E5FF), onClick = onExport)
                    ActionChip(text = "CLEAR", color = Color(0xFFFF6E6E), onClick = onClear)
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (records.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No tests recorded yet.\nRun a speed test to see results here.",
                    color = Color(0xFF7B87B0),
                    fontSize = 14.sp
                )
            }
        } else {
            if (summary != null) {
                SummaryCard(summary, unit)
                Spacer(modifier = Modifier.height(12.dp))
            }
            TrendCard(records)
            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(records) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF131B38))
                            .border(1.dp, Color(0xFF222D59), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.timestamp,
                                color = Color(0xFF9AA6CC),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = item.connectionType,
                                color = Color(0xFF00E5FF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HistoryStat("DOWN", "${unit.fmt(item.downloadMbps)} ${unit.label}", Color(0xFF00E5FF))
                            HistoryStat("UP", "${unit.fmt(item.uploadMbps)} ${unit.label}", Color(0xFF8C52FF))
                            HistoryStat("PING", "${String.format("%.1f", item.pingMs)} ms", Color(0xFFFFB74D))
                            HistoryStat("LOADED", "${String.format("%.0f", item.loadedPingMs)} ms", Color(0xFFFF8A65))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActionChip(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
fun SummaryCard(summary: HistorySummary, unit: SpeedUnit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF131B38))
            .border(1.dp, Color(0xFF222D59), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            text = "SUMMARY • ${summary.count} ${if (summary.count == 1) "TEST" else "TESTS"}",
            color = Color(0xFF9AA6CC),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HistoryStat("AVG DL", unit.fmt(summary.avgDownload), Color(0xFF00E5FF))
            HistoryStat("BEST DL", unit.fmt(summary.bestDownload), Color(0xFF00E676))
            HistoryStat("AVG UL", unit.fmt(summary.avgUpload), Color(0xFF8C52FF))
            HistoryStat("BEST PING", String.format("%.1f", summary.bestPing), Color(0xFFFFB74D))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Speeds in ${unit.label} • ping in ms",
            color = Color(0xFF6F7BA3),
            fontSize = 9.sp
        )
    }
}

@Composable
fun TrendCard(records: List<SpeedTestRecord>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF131B38))
            .border(1.dp, Color(0xFF222D59), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TREND (LAST ${min(records.size, 20)})",
                color = Color(0xFF9AA6CC),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "● DOWN", color = Color(0xFF00E5FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(text = "● UP", color = Color(0xFF8C52FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        TrendChart(
            records = records,
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
        )
    }
}

@Composable
fun TrendChart(records: List<SpeedTestRecord>, modifier: Modifier = Modifier) {
    // Oldest first, so time flows left to right.
    val ordered = records.take(20).reversed()
    Canvas(modifier = modifier) {
        if (ordered.size < 2) return@Canvas
        val maxVal = max(ordered.maxOf { max(it.downloadMbps, it.uploadMbps) }, 1.0).toFloat()

        fun drawSeries(values: List<Double>, color: Color) {
            val path = Path()
            val stepX = size.width / (values.size - 1)
            values.forEachIndexed { i, v ->
                val x = i * stepX
                val y = size.height - (v.toFloat() / maxVal) * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        drawSeries(ordered.map { it.downloadMbps }, Color(0xFF00E5FF))
        drawSeries(ordered.map { it.uploadMbps }, Color(0xFF8C52FF))
    }
}

fun levelColor(level: Level): Color = when (level) {
    Level.GOOD -> Color(0xFF00E676)
    Level.FAIR -> Color(0xFFFFB74D)
    Level.POOR -> Color(0xFFFF6E6E)
}

fun levelLabel(level: Level): String = when (level) {
    Level.GOOD -> "GOOD"
    Level.FAIR -> "FAIR"
    Level.POOR -> "POOR"
}

fun exportHistory(context: Context, records: List<SpeedTestRecord>) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_SUBJECT, "SpeedPulse test history")
        putExtra(Intent.EXTRA_TEXT, Insights.toCsv(records))
    }
    context.startActivity(Intent.createChooser(intent, "Export history"))
}

@Composable
fun HistoryStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF131B38))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = unit,
                color = Color(0xFF8E99C1),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

@Composable
fun RadarRing(rotation: Float, accentColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        rotate(degrees = rotation) {
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(Color.Transparent, accentColor.copy(alpha = 0.45f), Color.Transparent)
                ),
                startAngle = 0f,
                sweepAngle = 140f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun LiveSpeedGraph(samples: List<Float>, lineColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val maxVal = max(samples.maxOrNull() ?: 1f, 10f)
        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
        val path = Path()

        samples.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - (value / maxVal) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun SpeedometerGauge(
    speedMbps: Float,
    accentColor: Color,
    maxSpeed: Float = 200f,
    modifier: Modifier = Modifier
) {
    val normalized = min(speedMbps / maxSpeed, 1f)
    val startAngle = 140f
    val sweepAngle = 260f

    Canvas(modifier = modifier) {
        val strokeWidth = 16.dp.toPx()
        val inset = strokeWidth / 2f + 16.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)

        val radius = arcSize.width / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (i in 0..20) {
            val tickAngle = (startAngle + (sweepAngle / 20f) * i) * (PI / 180.0)
            val innerR = radius - 14.dp.toPx()
            val outerR = if (i % 5 == 0) radius - 4.dp.toPx() else radius - 8.dp.toPx()
            drawLine(
                color = if (i / 20f <= normalized) accentColor else Color(0xFF28335C),
                start = Offset((cx + innerR * cos(tickAngle)).toFloat(), (cy + innerR * sin(tickAngle)).toFloat()),
                end = Offset((cx + outerR * cos(tickAngle)).toFloat(), (cy + outerR * sin(tickAngle)).toFloat()),
                strokeWidth = if (i % 5 == 0) 2.5.dp.toPx() else 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        drawArc(
            color = Color(0xFF1A2242),
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(Color(0xFF00E5FF), accentColor, Color(0xFF8C52FF))
            ),
            startAngle = startAngle,
            sweepAngle = sweepAngle * normalized,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        val angleRad = (startAngle + sweepAngle * normalized) * (PI / 180.0)
        val dotX = (cx + radius * cos(angleRad)).toFloat()
        val dotY = (cy + radius * sin(angleRad)).toFloat()

        drawCircle(
            color = accentColor,
            radius = 12.dp.toPx(),
            center = Offset(dotX, dotY),
            alpha = 0.35f
        )
        drawCircle(
            color = Color.White,
            radius = 6.5.dp.toPx(),
            center = Offset(dotX, dotY)
        )
    }
}

fun ratingText(download: Double): String = when {
    download >= 100 -> "EXCELLENT • 4K Streaming & Gaming"
    download >= 35 -> "GREAT • HD Video & Smooth Calls"
    download >= 10 -> "GOOD • Everyday Browsing"
    else -> "SLOW • Check Your Signal"
}

@Composable
fun UpdateBanner(update: UpdateChecker.Update, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF00E5FF).copy(alpha = 0.12f))
            .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "New version ${update.version} is available",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "UPDATE",
            color = Color(0xFF00E5FF),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF00E5FF).copy(alpha = 0.2f))
                .clickable {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.url)))
                }
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "✕",
            color = Color(0xFF7B87B0),
            fontSize = 14.sp,
            modifier = Modifier
                .clickable { onDismiss() }
                .padding(4.dp)
        )
    }
}
