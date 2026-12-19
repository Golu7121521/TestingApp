package com.netpulse.speedtest.ui.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun NetPulseText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = NetPulseTheme.typography.body,
    color: Color = NetPulseTheme.colors.textPrimary,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(
            color = color,
            textAlign = textAlign
        ),
        maxLines = maxLines,
        overflow = overflow
    )
}
