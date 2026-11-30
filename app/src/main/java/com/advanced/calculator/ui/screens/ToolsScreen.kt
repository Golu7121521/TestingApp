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
    PERCENTAGE("Percentage"),
    DISCOUNT("Discount"),
    TAX("Tax (GST/VAT)"),
    SIMPLE_INTEREST("Simple Interest"),
    COMPOUND_INTEREST("Compound Interest"),
    BMI("BMI Calculator"),
    DATE_DIFF("Date Difference")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen() {
    var selectedTool by remember { mutableStateOf(FinancialTool.PERCENTAGE) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = { Text("Calculators & Tools", style = MaterialTheme.typography.titleLarge) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(FinancialTool.entries) { tool ->
                FilterChip(
                    selected = tool == selectedTool,
                    onClick = { selectedTool = tool },
                    label = { Text(tool.title) }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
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
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PercentageToolCard() {
    var percentStr by remember { mutableStateOf("15") }
    var totalStr by remember { mutableStateOf("200") }

    val p = percentStr.toDoubleOrNull() ?: 0.0
    val t = totalStr.toDoubleOrNull() ?: 0.0
    val part = (p / 100.0) * t
    val plusResult = t + part
    val minusResult = t - part

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Percentage Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(percentStr, { percentStr = it }, "Percentage (%)")
            NumberInput(totalStr, { totalStr = it }, "Base Value")
            ResultSummaryCard(
                listOf(
                    "$p% of $t" to MathEngine.formatNumber(part, 4, true, false),
                    "Increase (+$p%)" to MathEngine.formatNumber(plusResult, 4, true, false),
                    "Decrease (-$p%)" to MathEngine.formatNumber(minusResult, 4, true, false)
                )
            )
        }
    }
}

@Composable
private fun DiscountToolCard() {
    var originalPriceStr by remember { mutableStateOf("1000") }
    var discountPctStr by remember { mutableStateOf("20") }
    var extraDiscountStr by remember { mutableStateOf("0") }

    val price = originalPriceStr.toDoubleOrNull() ?: 0.0
    val d1 = (discountPctStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val d2 = (extraDiscountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)

    val afterFirst = price * (1.0 - d1 / 100.0)
    val finalPrice = afterFirst * (1.0 - d2 / 100.0)
    val totalSaved = price - finalPrice

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Discount Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(originalPriceStr, { originalPriceStr = it }, "Original Price")
            NumberInput(discountPctStr, { discountPctStr = it }, "Discount (%)")
            NumberInput(extraDiscountStr, { extraDiscountStr = it }, "Additional Discount (%)")
            ResultSummaryCard(
                listOf(
                    "Final Price" to MathEngine.formatNumber(finalPrice, 2, true, false),
                    "Total Savings" to MathEngine.formatNumber(totalSaved, 2, true, false)
                )
            )
        }
    }
}

@Composable
private fun TaxToolCard() {
    var amountStr by remember { mutableStateOf("500") }
    var taxRateStr by remember { mutableStateOf("18") }
    var isTaxInclusive by remember { mutableStateOf(false) }

    val amount = amountStr.toDoubleOrNull() ?: 0.0
    val rate = taxRateStr.toDoubleOrNull() ?: 0.0

    val netAmount: Double
    val taxAmount: Double
    val grossAmount: Double

    if (isTaxInclusive) {
        grossAmount = amount
        netAmount = amount / (1.0 + rate / 100.0)
        taxAmount = grossAmount - netAmount
    } else {
        netAmount = amount
        taxAmount = amount * (rate / 100.0)
        grossAmount = netAmount + taxAmount
    }

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tax Calculator (GST / VAT)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isTaxInclusive,
                    onClick = { isTaxInclusive = false },
                    label = { Text("Add Tax (Exclusive)") }
                )
                FilterChip(
                    selected = isTaxInclusive,
                    onClick = { isTaxInclusive = true },
                    label = { Text("Extract Tax (Inclusive)") }
                )
            }
            NumberInput(amountStr, { amountStr = it }, if (isTaxInclusive) "Total Amount (Tax Included)" else "Net Amount (Before Tax)")
            NumberInput(taxRateStr, { taxRateStr = it }, "Tax Rate (%)")
            ResultSummaryCard(
                listOf(
                    "Net Amount" to MathEngine.formatNumber(netAmount, 2, true, false),
                    "Tax Amount ($rate%)" to MathEngine.formatNumber(taxAmount, 2, true, false),
                    "Total Gross Amount" to MathEngine.formatNumber(grossAmount, 2, true, false)
                )
            )
        }
    }
}

@Composable
private fun SimpleInterestToolCard() {
    var principalStr by remember { mutableStateOf("10000") }
    var rateStr by remember { mutableStateOf("7.5") }
    var yearsStr by remember { mutableStateOf("3") }

    val p = principalStr.toDoubleOrNull() ?: 0.0
    val r = rateStr.toDoubleOrNull() ?: 0.0
    val t = yearsStr.toDoubleOrNull() ?: 0.0

    val interest = (p * r * t) / 100.0
    val totalAmount = p + interest

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Simple Interest Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(principalStr, { principalStr = it }, "Principal Amount")
            NumberInput(rateStr, { rateStr = it }, "Annual Interest Rate (%)")
            NumberInput(yearsStr, { yearsStr = it }, "Time Period (Years)")
            ResultSummaryCard(
                listOf(
                    "Principal" to MathEngine.formatNumber(p, 2, true, false),
                    "Total Interest" to MathEngine.formatNumber(interest, 2, true, false),
                    "Maturity Amount" to MathEngine.formatNumber(totalAmount, 2, true, false)
                )
            )
        }
    }
}

@Composable
private fun CompoundInterestToolCard() {
    var principalStr by remember { mutableStateOf("10000") }
    var rateStr by remember { mutableStateOf("8") }
    var yearsStr by remember { mutableStateOf("5") }
    var frequencyIndex by remember { mutableIntStateOf(0) }

    val frequencies = listOf("Annually (1x)" to 1, "Semi-Annually (2x)" to 2, "Quarterly (4x)" to 4, "Monthly (12x)" to 12)
    val n = frequencies[frequencyIndex].second.toDouble()

    val p = principalStr.toDoubleOrNull() ?: 0.0
    val r = (rateStr.toDoubleOrNull() ?: 0.0) / 100.0
    val t = yearsStr.toDoubleOrNull() ?: 0.0

    val amount = p * (1.0 + r / n).pow(n * t)
    val interest = amount - p

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Compound Interest Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(principalStr, { principalStr = it }, "Principal Amount")
            NumberInput(rateStr, { rateStr = it }, "Annual Interest Rate (%)")
            NumberInput(yearsStr, { yearsStr = it }, "Time Period (Years)")

            Text("Compounding Frequency", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(frequencies.indices.toList()) { idx ->
                    FilterChip(
                        selected = frequencyIndex == idx,
                        onClick = { frequencyIndex = idx },
                        label = { Text(frequencies[idx].first) }
                    )
                }
            }

            ResultSummaryCard(
                listOf(
                    "Principal" to MathEngine.formatNumber(p, 2, true, false),
                    "Compound Interest" to MathEngine.formatNumber(interest, 2, true, false),
                    "Total Value" to MathEngine.formatNumber(amount, 2, true, false)
                )
            )
        }
    }
}

@Composable
private fun BmiToolCard() {
    var weightKgStr by remember { mutableStateOf("70") }
    var heightCmStr by remember { mutableStateOf("175") }

    val weight = weightKgStr.toDoubleOrNull() ?: 0.0
    val heightM = (heightCmStr.toDoubleOrNull() ?: 0.0) / 100.0
    val bmi = if (heightM > 0.0) weight / (heightM * heightM) else 0.0

    val category = when {
        bmi <= 0.0 -> "Enter valid height & weight"
        bmi < 18.5 -> "Underweight (< 18.5)"
        bmi < 25.0 -> "Normal Weight (18.5 – 24.9)"
        bmi < 30.0 -> "Overweight (25.0 – 29.9)"
        else -> "Obese (≥ 30.0)"
    }

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Body Mass Index (BMI)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            NumberInput(weightKgStr, { weightKgStr = it }, "Weight (kg)")
            NumberInput(heightCmStr, { heightCmStr = it }, "Height (cm)")
            ResultSummaryCard(
                listOf(
                    "BMI Score" to MathEngine.formatNumber(bmi, 1, false, false),
                    "Category" to category
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDifferenceToolCard() {
    val todayMillis = remember {
        LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    var startMillis by remember { mutableLongStateOf(todayMillis - 30L * 86400000L) }
    var endMillis by remember { mutableLongStateOf(todayMillis) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    val startDate = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val endDate = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy")

    val totalDays = abs(ChronoUnit.DAYS.between(startDate, endDate))
    val totalWeeks = totalDays / 7
    val remDays = totalDays % 7
    val orderedStart = if (startDate.isBefore(endDate)) startDate else endDate
    val orderedEnd = if (startDate.isBefore(endDate)) endDate else startDate
    val period = Period.between(orderedStart, orderedEnd)

    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Date Difference Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            OutlinedButton(
                onClick = { showStartPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Start Date: ${startDate.format(formatter)}")
            }

            OutlinedButton(
                onClick = { showEndPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("End Date: ${endDate.format(formatter)}")
            }

            ResultSummaryCard(
                listOf(
                    "Exact Duration" to "${period.years}y ${period.months}m ${period.days}d",
                    "Total Days" to "$totalDays days",
                    "Total Weeks" to "$totalWeeks weeks, $remDays days"
                )
            )
        }
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startMillis)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startMillis = it }
                    showStartPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showEndPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endMillis)
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { endMillis = it }
                    showEndPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
