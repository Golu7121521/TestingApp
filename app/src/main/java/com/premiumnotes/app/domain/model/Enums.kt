package com.premiumnotes.app.domain.model

enum class SortOrder(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    ALPHABETICAL("Alphabetical")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class QuickReminderOption(val label: String, val delayMillis: Long) {
    IN_15_MIN("In 15 minutes", 15 * 60 * 1000L),
    IN_1_HOUR("In 1 hour", 60 * 60 * 1000L),
    IN_3_HOURS("In 3 hours", 3 * 60 * 60 * 1000L),
    TOMORROW("Tomorrow (24h)", 24 * 60 * 60 * 1000L)
}

data class ChecklistItem(
    val id: String,
    val text: String,
    val isChecked: Boolean = false
)
