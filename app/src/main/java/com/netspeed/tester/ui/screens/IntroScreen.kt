package com.netspeed.tester.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateDpAsState
import kotlinx.coroutines.launch

private data class IntroPage(val icon: ImageVector, val title: String, val body: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IntroScreen(onFinish: () -> Unit) {
    val pages = listOf(
        IntroPage(
            Icons.Rounded.Speed, "Welcome to NetSpeed",
            "Measure your real internet speed — download, upload and latency — using live transfers, never fake numbers."
        ),
        IntroPage(
            Icons.Rounded.Bolt, "Average, peak & live",
            "The dial shows live speed with average and peak markers, and scales up to 1000 MB/s for 5G and fibre. " +
                "Set the test duration and connections in Settings."
        ),
        IntroPage(
            Icons.Rounded.Dns, "Pick the best server",
            "Let NetSpeed auto-select the fastest server, or choose one yourself. Share results as a clean picture card."
        ),
        IntroPage(
            Icons.Rounded.History, "Swipe to explore",
            "History and Settings sit on the right side of Home. Swipe towards the left to open them, and swipe back to return."
        )
    )
    val state = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val last = state.currentPage == pages.size - 1

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (!last) TextButton(onClick = onFinish) { Text("Skip") }
        }
        HorizontalPager(state = state, modifier = Modifier.weight(1f).fillMaxWidth()) { i ->
            val page = pages[i]
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier.size(150.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(cs.primary, cs.secondary))),
                    contentAlignment = Alignment.Center
                ) { Icon(page.icon, null, tint = Color.White, modifier = Modifier.size(78.dp)) }
                Spacer(Modifier.height(36.dp))
                Text(
                    page.title, style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    page.body, style = MaterialTheme.typography.bodyLarge,
                    color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pages.size) { i ->
                val selected = state.currentPage == i
                val dotW by animateDpAsState(if (selected) 22.dp else 8.dp, label = "introDot")
                Box(
                    Modifier.padding(horizontal = 3.dp).height(8.dp).width(dotW).clip(CircleShape)
                        .background(if (selected) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp))
                .background(Brush.horizontalGradient(listOf(cs.primary, cs.secondary)))
                .clickable {
                    if (last) onFinish() else scope.launch { state.animateScrollToPage(state.currentPage + 1) }
                },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (last) "GET STARTED" else "NEXT", fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
    }
}
