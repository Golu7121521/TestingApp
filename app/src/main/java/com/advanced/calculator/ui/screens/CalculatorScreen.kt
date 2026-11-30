package com.advanced.calculator.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.advanced.calculator.data.preferences.AppThemeMode
import com.advanced.calculator.domain.math.AngleMode
import com.advanced.calculator.domain.math.MathEngine
import com.advanced.calculator.ui.util.FeedbackHelper
import com.advanced.calculator.ui.viewmodel.CalculatorViewModel

private enum class KeyStyle {
    NUMBER,
    OPERATOR,
    ACTION,
    EQUALS,
    SCIENTIFIC
}

private data class CalcKey(
    val label: String,
    val style: KeyStyle = KeyStyle.NUMBER,
    val isBackspace: Boolean = false,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    viewModel: CalculatorViewModel,
    forceScientificMode: Boolean = false,
    onNavigateToHistory: () -> Unit,
    onNavigateToTools: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current

    LaunchedEffect(forceScientificMode) {
        if (forceScientificMode && !uiState.isScientificExpanded) {
            viewModel.toggleScientificExpanded(true)
        }
    }

    val isScientific = forceScientificMode || uiState.isScientificExpanded

    fun triggerFeedback() {
        FeedbackHelper.performKeyFeedback(
            view = view,
            context = context,
            hapticEnabled = settings.hapticFeedback,
            soundEnabled = settings.buttonSound
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar with quick controls
        TopAppBar(
            title = {
                Text(
                    text = if (forceScientificMode) "Scientific" else "Advanced Calculator",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = {
                if (!forceScientificMode) {
                    IconButton(onClick = {
                        triggerFeedback()
                        viewModel.toggleScientificExpanded()
                    }) {
                        Icon(
                            imageVector = Icons.Outlined.Functions,
                            contentDescription = "Toggle Scientific Mode",
                            tint = if (isScientific) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = {
                    triggerFeedback()
                    onNavigateToTools()
                }) {
                    Icon(
                        imageVector = Icons.Outlined.Build,
                        contentDescription = "Additional Tools"
                    )
                }
                IconButton(onClick = {
                    triggerFeedback()
                    onNavigateToHistory()
                }) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "Calculation History"
                    )
                }
                IconButton(onClick = {
                    triggerFeedback()
                    viewModel.toggleThemeQuick()
                }) {
                    Icon(
                        imageVector = when (settings.themeMode) {
                            AppThemeMode.DARK -> Icons.Outlined.LightMode
                            else -> Icons.Outlined.DarkMode
                        },
                        contentDescription = "Toggle Theme"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        // Display Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isScientific) 0.27f else 0.34f)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Status Badges Row (DEG/RAD, Memory indicator, Fraction toggle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable {
                                triggerFeedback()
                                viewModel.toggleAngleMode()
                            }
                        ) {
                            Text(
                                text = settings.angleMode.name,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (settings.memoryValue != 0.0) {
                            val memFormatted = MathEngine.formatNumber(settings.memoryValue, 4, false, false)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "M: $memFormatted",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        if (uiState.lastEvaluatedValue != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (uiState.showAsFraction) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.clickable {
                                    triggerFeedback()
                                    viewModel.toggleFractionDisplay()
                                }
                            ) {
                                Text(
                                    text = if (uiState.showAsFraction) "DEC" else "a/b",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Calculator Result", uiState.previewResult))
                            Toast.makeText(context, "Copied: ${uiState.previewResult}", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy Result",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Expression & Result Scrollable Area
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    val exprScroll = rememberScrollState()
                    LaunchedEffect(uiState.expression) {
                        exprScroll.scrollTo(exprScroll.maxValue)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(exprScroll),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = uiState.expression.ifEmpty { "0" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            textAlign = TextAlign.End
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val resScroll = rememberScrollState()
                    LaunchedEffect(uiState.previewResult) {
                        resScroll.scrollTo(resScroll.maxValue)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(resScroll),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = uiState.errorMessage ?: uiState.previewResult,
                            style = if (uiState.errorMessage != null) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.displayMedium
                            },
                            color = if (uiState.errorMessage != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }

        // Memory Bar (MC, MR, M+, M-, 1/x, RAND)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val memKeys = listOf(
                "MC" to { viewModel.memoryClear() },
                "MR" to { viewModel.memoryRecall() },
                "M+" to { viewModel.memoryAdd() },
                "M-" to { viewModel.memorySubtract() },
                "1/x" to { viewModel.applyReciprocal() },
                "RAND" to { viewModel.insertRandomNumber() }
            )
            memKeys.forEach { (label, action) ->
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            triggerFeedback()
                            action()
                        },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Expandable Scientific Keypad
        AnimatedVisibility(
            visible = isScientific,
            enter = expandVertically(),
            exit = shrinkVertically(),
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.32f, fill = false)
        ) {
            val inv = uiState.isInverseTrig
            val sciRows = listOf(
                listOf(
                    CalcKey(if (inv) "STD" else "INV", KeyStyle.ACTION) { viewModel.toggleInverseTrig() },
                    CalcKey(if (inv) "asin" else "sin", KeyStyle.SCIENTIFIC) {
                        viewModel.appendToken(if (inv) "asin(" else "sin(")
                    },
                    CalcKey(if (inv) "acos" else "cos", KeyStyle.SCIENTIFIC) {
                        viewModel.appendToken(if (inv) "acos(" else "cos(")
                    },
                    CalcKey(if (inv) "atan" else "tan", KeyStyle.SCIENTIFIC) {
                        viewModel.appendToken(if (inv) "atan(" else "tan(")
                    },
                    CalcKey("π", KeyStyle.SCIENTIFIC) { viewModel.appendToken("π") },
                    CalcKey("e", KeyStyle.SCIENTIFIC) { viewModel.appendToken("e") }
                ),
                listOf(
                    CalcKey("sinh", KeyStyle.SCIENTIFIC) { viewModel.appendToken("sinh(") },
                    CalcKey("cosh", KeyStyle.SCIENTIFIC) { viewModel.appendToken("cosh(") },
                    CalcKey("tanh", KeyStyle.SCIENTIFIC) { viewModel.appendToken("tanh(") },
                    CalcKey("log", KeyStyle.SCIENTIFIC) { viewModel.appendToken("log(") },
                    CalcKey("ln", KeyStyle.SCIENTIFIC) { viewModel.appendToken("ln(") },
                    CalcKey("x!", KeyStyle.SCIENTIFIC) { viewModel.appendToken("!") }
                ),
                listOf(
                    CalcKey("√", KeyStyle.SCIENTIFIC) { viewModel.appendToken("sqrt(") },
                    CalcKey("∛", KeyStyle.SCIENTIFIC) { viewModel.appendToken("cbrt(") },
                    CalcKey("x²", KeyStyle.SCIENTIFIC) { viewModel.appendToken("^2") },
                    CalcKey("x³", KeyStyle.SCIENTIFIC) { viewModel.appendToken("^3") },
                    CalcKey("xʸ", KeyStyle.SCIENTIFIC) { viewModel.appendToken("^") },
                    CalcKey("|x|", KeyStyle.SCIENTIFIC) { viewModel.appendToken("abs(") }
                ),
                listOf(
                    CalcKey("mod", KeyStyle.SCIENTIFIC) { viewModel.appendToken(" mod ") },
                    CalcKey("nCr", KeyStyle.SCIENTIFIC) { viewModel.appendToken(" nCr ") },
                    CalcKey("nPr", KeyStyle.SCIENTIFIC) { viewModel.appendToken(" nPr ") },
                    CalcKey("gcd", KeyStyle.SCIENTIFIC) { viewModel.appendToken("gcd(") },
                    CalcKey("lcm", KeyStyle.SCIENTIFIC) { viewModel.appendToken("lcm(") },
                    CalcKey(",", KeyStyle.SCIENTIFIC) { viewModel.appendToken(",") }
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                sciRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        row.forEach { key ->
                            CalculatorButton(
                                key = key,
                                compact = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp),
                                onFeedback = ::triggerFeedback
                            )
                        }
                    }
                }
            }
        }

        // Standard Main Keypad (5 rows x 4 columns)
        val mainRows = listOf(
            listOf(
                CalcKey("AC", KeyStyle.ACTION) { viewModel.clearAll() },
                CalcKey("( )", KeyStyle.ACTION) { viewModel.insertSmartParenthesis() },
                CalcKey("%", KeyStyle.ACTION) { viewModel.appendToken("%") },
                CalcKey("÷", KeyStyle.OPERATOR) { viewModel.appendToken("÷") }
            ),
            listOf(
                CalcKey("7", KeyStyle.NUMBER) { viewModel.appendToken("7") },
                CalcKey("8", KeyStyle.NUMBER) { viewModel.appendToken("8") },
                CalcKey("9", KeyStyle.NUMBER) { viewModel.appendToken("9") },
                CalcKey("×", KeyStyle.OPERATOR) { viewModel.appendToken("×") }
            ),
            listOf(
                CalcKey("4", KeyStyle.NUMBER) { viewModel.appendToken("4") },
                CalcKey("5", KeyStyle.NUMBER) { viewModel.appendToken("5") },
                CalcKey("6", KeyStyle.NUMBER) { viewModel.appendToken("6") },
                CalcKey("−", KeyStyle.OPERATOR) { viewModel.appendToken("-") }
            ),
            listOf(
                CalcKey("1", KeyStyle.NUMBER) { viewModel.appendToken("1") },
                CalcKey("2", KeyStyle.NUMBER) { viewModel.appendToken("2") },
                CalcKey("3", KeyStyle.NUMBER) { viewModel.appendToken("3") },
                CalcKey("+", KeyStyle.OPERATOR) { viewModel.appendToken("+") }
            ),
            listOf(
                CalcKey("±", KeyStyle.NUMBER) { viewModel.toggleSign() },
                CalcKey("0", KeyStyle.NUMBER) { viewModel.appendToken("0") },
                CalcKey(".", KeyStyle.NUMBER) { viewModel.appendToken(".") },
                CalcKey("⌫", KeyStyle.ACTION, isBackspace = true) { viewModel.backspace() }
            )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isScientific) 0.41f else 0.66f)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            mainRows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { key ->
                        CalculatorButton(
                            key = key,
                            compact = isScientific,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onFeedback = ::triggerFeedback
                        )
                    }
                }
            }

            // Prominent Full-Width Equals Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isScientific) 46.dp else 54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        triggerFeedback()
                        viewModel.evaluateEquals()
                    },
                color = MaterialTheme.colorScheme.secondary,
                shape = RoundedCornerShape(18.dp),
                shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "=",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CalculatorButton(
    key: CalcKey,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onFeedback: () -> Unit
) {
    val bgColor = when (key.style) {
        KeyStyle.NUMBER -> MaterialTheme.colorScheme.surface
        KeyStyle.OPERATOR -> MaterialTheme.colorScheme.primaryContainer
        KeyStyle.ACTION -> MaterialTheme.colorScheme.tertiaryContainer
        KeyStyle.EQUALS -> MaterialTheme.colorScheme.secondary
        KeyStyle.SCIENTIFIC -> MaterialTheme.colorScheme.surfaceVariant
    }

    val textColor = when (key.style) {
        KeyStyle.NUMBER -> MaterialTheme.colorScheme.onSurface
        KeyStyle.OPERATOR -> MaterialTheme.colorScheme.onPrimaryContainer
        KeyStyle.ACTION -> MaterialTheme.colorScheme.onTertiaryContainer
        KeyStyle.EQUALS -> MaterialTheme.colorScheme.onSecondary
        KeyStyle.SCIENTIFIC -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val cornerRadius = if (compact) 12.dp else 18.dp

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .clickable {
                onFeedback()
                key.onClick()
            },
        color = bgColor,
        shape = RoundedCornerShape(cornerRadius),
        tonalElevation = if (key.style == KeyStyle.NUMBER) 1.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (key.isBackspace) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                    contentDescription = "Backspace",
                    tint = textColor,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
            } else {
                Text(
                    text = key.label,
                    fontSize = when {
                        key.style == KeyStyle.SCIENTIFIC -> 13.sp
                        compact -> 18.sp
                        key.style == KeyStyle.OPERATOR -> 24.sp
                        else -> 21.sp
                    },
                    fontWeight = if (key.style == KeyStyle.OPERATOR || key.style == KeyStyle.ACTION) {
                        FontWeight.Bold
                    } else {
                        FontWeight.SemiBold
                    },
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}
