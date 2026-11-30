package com.advanced.calculator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.advanced.calculator.domain.math.MathEngine
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.pow

private enum class FinancialTool(val title: String) {
    PERCENTAGE("Percentage"), DISCOUNT("Discount"), TAX("Tax"),
    SIMPLE_INTEREST("Simple Interest"), COMPOUND_INTEREST("Compound Interest"),
    BMI("BMI"), DATE_DIFF("Date Diff")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen() {
    var selectedTool by remember { mutableStateOf(FinancialTool.PERCENTAGE) }
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(title = { Text("Calculators & Tools") }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FinancialTool.entries) { tool ->
                FilterChip(selected = tool == selectedTool, onClick = { selectedTool = tool }, label = { Text(tool.title) })
            }
        }
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (selectedTool) {
                FinancialTool.PERCENTAGE -> PercentageToolCard()
                FinancialTool.DISCOUNT -> DiscountToolCard()
                FinancialTool.TAX -> TaxToolCard()
                FinancialTool.SIMPLE_INTEREST -> SimpleInterestToolCard()
                FinancialTool.COMPOUND_INTEREST -> CompoundInterestToolCard()
                FinancialTool.BMI -> BmiToolCard()
                FinancialTool.DATE_DIFF -> DateDifferenceToolCard()
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ResultSummaryCard(rows: List<Pair<String, String>>) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { (label, value) ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NumberInput(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PercentageToolCard() {
    var percentStr by remember { mutableStateOf("15") }
    var totalStr by remember { mutableStateOf("200") }
    val p = percentStr.toDoubleOrNull() ?: 0.0
    val t = totalStr.toDoubleOrNull() ?: 0.0
    val part = (p / 100.0) * t
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Percentage Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(percentStr, { percentStr = it }, "Percentage (%)")
            NumberInput(totalStr, { totalStr = it }, "Base Value")
            ResultSummaryCard(listOf(
                "$p% of $t" to MathEngine.formatNumber(part, 4, true, false),
                "Increase (+$p%)" to MathEngine.formatNumber(t + part, 4, true, false),
                "Decrease (-$p%)" to MathEngine.formatNumber(t - part, 4, true, false)
            ))
        }
    }
}

@Composable
private fun DiscountToolCard() {
    var priceStr by remember { mutableStateOf("1000") }
    var discStr by remember { mutableStateOf("20") }
    val price = priceStr.toDoubleOrNull() ?: 0.0
    val d = (discStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val finalPrice = price * (1.0 - d / 100.0)
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Discount Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(priceStr, { priceStr = it }, "Original Price")
            NumberInput(discStr, { discStr = it }, "Discount (%)")
            ResultSummaryCard(listOf(
                "Final Price" to MathEngine.formatNumber(finalPrice, 2, true, false),
                "You Save" to MathEngine.formatNumber(price - finalPrice, 2, true, false)
            ))
        }
    }
}

@Composable
private fun TaxToolCard() {
    var amountStr by remember { mutableStateOf("500") }
    var rateStr by remember { mutableStateOf("18") }
    var inclusive by remember { mutableStateOf(false) }
    val amount = amountStr.toDoubleOrNull() ?: 0.0
    val rate = rateStr.toDoubleOrNull() ?: 0.0
    val (net, tax, gross) = if (inclusive) {
        val n = amount / (1.0 + rate / 100.0)
        Triple(n, amount - n, amount)
    } else {
        val tx = amount * (rate / 100.0)
        Triple(amount, tx, amount + tx)
    }
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tax Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !inclusive, onClick = { inclusive = false }, label = { Text("Exclusive") })
                FilterChip(selected = inclusive, onClick = { inclusive = true }, label = { Text("Inclusive") })
            }
            NumberInput(amountStr, { amountStr = it }, "Amount")
            NumberInput(rateStr, { rateStr = it }, "Tax Rate (%)")
            ResultSummaryCard(listOf(
                "Net Amount" to MathEngine.formatNumber(net, 2, true, false),
                "Tax Amount" to MathEngine.formatNumber(tax, 2, true, false),
                "Total Amount" to MathEngine.formatNumber(gross, 2, true, false)
            ))
        }
    }
}

@Composable
private fun SimpleInterestToolCard() {
    var pStr by remember { mutableStateOf("10000") }
    var rStr by remember { mutableStateOf("7.5") }
    var tStr by remember { mutableStateOf("3") }
    val p = pStr.toDoubleOrNull() ?: 0.0
    val r = rStr.toDoubleOrNull() ?: 0.0
    val t = tStr.toDoubleOrNull() ?: 0.0
    val si = (p * r * t) / 100.0
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Simple Interest Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(pStr, { pStr = it }, "Principal")
            NumberInput(rStr, { rStr = it }, "Annual Rate (%)")
            NumberInput(tStr, { tStr = it }, "Years")
            ResultSummaryCard(listOf(
                "Interest Earned" to MathEngine.formatNumber(si, 2, true, false),
                "Total Maturity" to MathEngine.formatNumber(p + si, 2, true, false)
            ))
        }
    }
}

@Composable
private fun CompoundInterestToolCard() {
    var pStr by remember { mutableStateOf("10000") }
    var rStr by remember { mutableStateOf("8") }
    var tStr by remember { mutableStateOf("5") }
    var freqIdx by remember { mutableIntStateOf(0) }
    val freqs = listOf("Yearly" to 1, "Half-Yearly" to 2, "Quarterly" to 4, "Monthly" to 12)
    val n = freqs[freqIdx].second.toDouble()
    val p = pStr.toDoubleOrNull() ?: 0.0
    val r = (rStr.toDoubleOrNull() ?: 0.0) / 100.0
    val t = tStr.toDoubleOrNull() ?: 0.0
    val amount = p * (1.0 + r / n).pow(n * t)
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Compound Interest Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(pStr, { pStr = it }, "Principal")
            NumberInput(rStr, { rStr = it }, "Annual Rate (%)")
            NumberInput(tStr, { tStr = it }, "Years")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(freqs.indices.toList()) { i ->
                    FilterChip(selected = freqIdx == i, onClick = { freqIdx = i }, label = { Text(freqs[i].first) })
                }
            }
            ResultSummaryCard(listOf(
                "Compound Interest" to MathEngine.formatNumber(amount - p, 2, true, false),
                "Total Value" to MathEngine.formatNumber(amount, 2, true, false)
            ))
        }
    }
}

@Composable
private fun BmiToolCard() {
    var wStr by remember { mutableStateOf("70") }
    var hStr by remember { mutableStateOf("175") }
    val w = wStr.toDoubleOrNull() ?: 0.0
    val hM = (hStr.toDoubleOrNull() ?: 0.0) / 100.0
    val bmi = if (hM > 0.0) w / (hM * hM) else 0.0
    val status = when {
        bmi <= 0.0 -> "Invalid input"
        bmi < 18.5 -> "Underweight"
        bmi < 25.0 -> "Normal"
        bmi < 30.0 -> "Overweight"
        else -> "Obese"
    }
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("BMI Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(wStr, { wStr = it }, "Weight (kg)")
            NumberInput(hStr, { hStr = it }, "Height (cm)")
            ResultSummaryCard(listOf("BMI" to MathEngine.formatNumber(bmi, 1, false, false), "Status" to status))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDifferenceToolCard() {
    val todayMillis = remember { LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    var startMillis by remember { mutableLongStateOf(todayMillis - 30L * 86400000L) }
    var endMillis by remember { mutableLongStateOf(todayMillis) }
    var showStart by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
    val d1 = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val d2 = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val fmt = DateTimeFormatter.ofPattern("dd MMM yyyy")
    val days = abs(ChronoUnit.DAYS.between(d1, d2))
    val ordered1 = if (d1.isBefore(d2)) d1 else d2
    val ordered2 = if (d1.isBefore(d2)) d2 else d1
    val period = Period.between(ordered1, ordered2)

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Date Difference Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { showStart = true }, modifier = Modifier.fillMaxWidth()) { Text("Start Date: ${d1.format(fmt)}") }
            OutlinedButton(onClick = { showEnd = true }, modifier = Modifier.fillMaxWidth()) { Text("End Date: ${d2.format(fmt)}") }
            ResultSummaryCard(listOf(
                "Years / Months / Days" to "${period.years}y ${period.months}m ${period.days}d",
                "Total Days" to "$days days",
                "Weeks" to "${days / 7} weeks, ${days % 7} days"
            ))
        }
    }

    if (showStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startMillis)
        DatePickerDialog(
            onDismissRequest = { showStart = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { startMillis = it }; showStart = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showStart = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
    if (showEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endMillis)
        DatePickerDialog(
            onDismissRequest = { showEnd = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { endMillis = it }; showEnd = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showEnd = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}
