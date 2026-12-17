package com.speedpulse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class TestStage(val label: String) {
    IDLE("Tap GO to start speed test"),
    PING("Testing Ping & Jitter..."),
    DOWNLOAD("Testing Download Speed..."),
    UPLOAD("Testing Upload Speed..."),
    DONE("Test Complete")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF0A0E21)
            ) {
                SpeedTestScreen()
            }
        }
    }
}

@Composable
fun SpeedTestScreen() {
    val engine = remember { SpeedTestEngine() }
    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(TestStage.IDLE) }
    var currentGaugeMbps by remember { mutableDoubleStateOf(0.0) }
    var pingMs by remember { mutableDoubleStateOf(0.0) }
    var jitterMs by remember { mutableDoubleStateOf(0.0) }
    var downloadMbps by remember { mutableDoubleStateOf(0.0) }
    var uploadMbps by remember { mutableDoubleStateOf(0.0) }
    var progress by remember { mutableFloatStateOf(0f) }

    val isRunning = stage == TestStage.PING || stage == TestStage.DOWNLOAD || stage == TestStage.UPLOAD

    val animatedSpeed by animateFloatAsState(
        targetValue = currentGaugeMbps.toFloat(),
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "speed_anim"
    )

    val activeColor by animateColorAsState(
        targetValue = when (stage) {
            TestStage.PING -> Color(0xFFFFB74D)
            TestStage.DOWNLOAD -> Color(0xFF00E5FF)
            TestStage.UPLOAD -> Color(0xFF7C4DFF)
            TestStage.DONE -> Color(0xFF00E676)
            TestStage.IDLE -> Color(0xFF00E5FF)
        },
        animationSpec = tween(400),
        label = "color_anim"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRunning) 1.07f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    fun startTest() {
        if (isRunning) return
        scope.launch {
            pingMs = 0.0
            jitterMs = 0.0
            downloadMbps = 0.0
            uploadMbps = 0.0
            currentGaugeMbps = 0.0
            progress = 0f

            stage = TestStage.PING
            val (p, j) = engine.measurePingAndJitter { curP, curJ ->
                pingMs = curP
                jitterMs = curJ
            }
            pingMs = p
            jitterMs = j

            stage = TestStage.DOWNLOAD
            val dl = engine.measureDownloadSpeed { mbps, prog ->
                currentGaugeMbps = mbps
                downloadMbps = mbps
                progress = prog
            }
            downloadMbps = dl

            stage = TestStage.UPLOAD
            currentGaugeMbps = 0.0
            progress = 0f
            val ul = engine.measureUploadSpeed { mbps, prog ->
                currentGaugeMbps = mbps
                uploadMbps = mbps
                progress = prog
            }
            uploadMbps = ul

            currentGaugeMbps = 0.0
            progress = 1f
            stage = TestStage.DONE
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0E21), Color(0xFF121833), Color(0xFF0A0E21))
                )
            )
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "SPEEDPULSE",
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stage.label,
                color = activeColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Animated Speedometer Gauge
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(280.dp)
        ) {
            SpeedometerGauge(
                speedMbps = animatedSpeed,
                accentColor = activeColor,
                modifier = Modifier.fillMaxSize()
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format("%.1f", animatedSpeed),
                    color = Color.White,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Mbps",
                    color = Color(0xFF8E99C1),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Progress bar when running
        if (stage == TestStage.DOWNLOAD || stage == TestStage.UPLOAD) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = activeColor,
                trackColor = Color(0xFF1F2747)
            )
        } else {
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Metrics Grid
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    title = "PING",
                    value = if (pingMs > 0) String.format("%.0f", pingMs) else "--",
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
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    title = "DOWNLOAD",
                    value = if (downloadMbps > 0) String.format("%.1f", downloadMbps) else "--",
                    unit = "Mbps",
                    accent = Color(0xFF00E5FF),
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "UPLOAD",
                    value = if (uploadMbps > 0) String.format("%.1f", uploadMbps) else "--",
                    unit = "Mbps",
                    accent = Color(0xFF7C4DFF),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Animated GO / Restart Button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(110.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(activeColor.copy(alpha = 0.25f), Color.Transparent)
                    )
                )
                .border(2.5.dp, activeColor, CircleShape)
                .clickable(enabled = !isRunning) { startTest() }
        ) {
            Text(
                text = when {
                    isRunning -> "..."
                    stage == TestStage.DONE -> "RETRY"
                    else -> "GO"
                },
                color = Color.White,
                fontSize = if (stage == TestStage.DONE) 20.sp else 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
        }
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
            .background(Color(0xFF151C38))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = unit,
                color = Color(0xFF8E99C1),
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
    }
}

@Composable
fun SpeedometerGauge(
    speedMbps: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val maxSpeed = 200f
    val normalized = min(speedMbps / maxSpeed, 1f)
    val startAngle = 140f
    val sweepAngle = 260f

    Canvas(modifier = modifier) {
        val strokeWidth = 18.dp.toPx()
        val inset = strokeWidth / 2f + 12.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)

        // Track Arc
        drawArc(
            color = Color(0xFF1E2645),
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Progress Arc
        drawArc(
            brush = Brush.sweepGradient(
                colors = listOf(Color(0xFF00E5FF), accentColor, Color(0xFF7C4DFF))
            ),
            startAngle = startAngle,
            sweepAngle = sweepAngle * normalized,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Animated indicator dot on the arc tip
        val angleRad = (startAngle + sweepAngle * normalized) * (PI / 180.0)
        val radius = arcSize.width / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val dotX = (cx + radius * cos(angleRad)).toFloat()
        val dotY = (cy + radius * sin(angleRad)).toFloat()

        drawCircle(
            color = Color.White,
            radius = 8.dp.toPx(),
            center = Offset(dotX, dotY)
        )
        drawCircle(
            color = accentColor,
            radius = 12.dp.toPx(),
            center = Offset(dotX, dotY),
            alpha = 0.35f
        )
    }
}
