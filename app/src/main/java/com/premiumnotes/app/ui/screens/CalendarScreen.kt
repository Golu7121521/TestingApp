package com.premiumnotes.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.premiumnotes.app.R
import com.premiumnotes.app.navigation.Route
import com.premiumnotes.app.viewmodels.ReminderItem
import com.premiumnotes.app.viewmodels.RemindersViewModel
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CalendarScreen(nav: NavHostController, vm: RemindersViewModel = viewModel()) {
    val upcoming by vm.upcoming.collectAsStateWithLifecycle()
    val overdue by vm.overdue.collectAsStateWithLifecycle()
    val completed by vm.completed.collectAsStateWithLifecycle()
    val all = remember(upcoming, overdue, completed) { upcoming + overdue + completed }

    var monthOffset by remember { mutableStateOf(0) }
    var selectedDay by remember { mutableStateOf(startOfDay(System.currentTimeMillis())) }

    val monthStart = remember(monthOffset) {
        Calendar.getInstance().apply {
            add(Calendar.MONTH, monthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val daysInMonth = monthStart.getActualMaximum(Calendar.DAY_OF_MONTH)
    val leadingBlanks = (monthStart.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY + 7) % 7
    val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(monthStart.time)

    // Days (1..31) that have at least one reminder in the displayed month.
    val daysWithReminders = all
        .map { Calendar.getInstance().apply { timeInMillis = it.reminder.triggerAtMillis } }
        .filter {
            it.get(Calendar.MONTH) == monthStart.get(Calendar.MONTH) &&
                it.get(Calendar.YEAR) == monthStart.get(Calendar.YEAR)
        }
        .map { it.get(Calendar.DAY_OF_MONTH) }
        .toSet()

    val selectedItems = all
        .filter { startOfDay(it.reminder.triggerAtMillis) == selectedDay }
        .sortedBy { it.reminder.triggerAtMillis }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.calendar_title)) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { monthOffset-- }) {
                    Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month")
                }
                Text(text = monthLabel, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { monthOffset++ }) {
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Next month")
                }
            }

            WeekdayHeader()

            MonthGrid(
                year = monthStart.get(Calendar.YEAR),
                month = monthStart.get(Calendar.MONTH),
                daysInMonth = daysInMonth,
                leadingBlanks = leadingBlanks,
                daysWithReminders = daysWithReminders,
                selectedDay = selectedDay,
                onDayClick = { day ->
                    selectedDay = Calendar.getInstance().apply {
                        set(monthStart.get(Calendar.YEAR), monthStart.get(Calendar.MONTH), day, 0, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }
            )

            Column(modifier = Modifier.padding(top = 16.dp).fillMaxSize()) {
                if (selectedItems.isEmpty()) {
                    Text(
                        text = stringResource(R.string.empty_calendar_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectedItems, key = { it.reminder.id }) { item ->
                            CalendarReminderRow(item) { nav.navigate(Route.note(item.reminder.noteId)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeader() {
    val labels = listOf("S", "M", "T", "W", "T", "F", "S")
    Row(modifier = Modifier.fillMaxWidth()) {
        labels.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthGrid(
    year: Int,
    month: Int,
    daysInMonth: Int,
    leadingBlanks: Int,
    daysWithReminders: Set<Int>,
    selectedDay: Long,
    onDayClick: (Int) -> Unit
) {
    val rows = ((leadingBlanks + daysInMonth) + 6) / 7
    val accent = MaterialTheme.colorScheme.primary
    val dot = MaterialTheme.colorScheme.secondary
    val selectedCal = Calendar.getInstance().apply { timeInMillis = selectedDay }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val index = row * 7 + col
                    val day = index - leadingBlanks + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .then(
                                if (day in 1..daysInMonth) Modifier.clickable { onDayClick(day) } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day in 1..daysInMonth) {
                            val isSelected = selectedCal.get(Calendar.YEAR) == year &&
                                selectedCal.get(Calendar.MONTH) == month &&
                                selectedCal.get(Calendar.DAY_OF_MONTH) == day
                            val hasReminder = day in daysWithReminders
                            Canvas(modifier = Modifier.size(40.dp).semantics {
                                contentDescription = "Day $day" + if (hasReminder) ", has reminders" else ""
                            }) {
                                if (isSelected) {
                                    drawCircle(color = accent, radius = size.minDimension / 2f)
                                }
                                if (hasReminder) {
                                    drawCircle(
                                        color = if (isSelected) Color.White else dot,
                                        radius = 3.dp.toPx(),
                                        center = Offset(size.width / 2f, size.height - 4.dp.toPx())
                                    )
                                }
                            }
                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarReminderRow(item: ReminderItem, onOpen: () -> Unit) {
    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(item.reminder.triggerAtMillis))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(12.dp)
    ) {
        Text(text = time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            text = item.noteTitle.ifBlank { stringResource(R.string.label_untitled) },
            style = MaterialTheme.typography.titleMedium
        )
    }
}

/** Epoch millis for 00:00 on the same local day as [millis]. */
private fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
    timeInMillis = millis
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis
