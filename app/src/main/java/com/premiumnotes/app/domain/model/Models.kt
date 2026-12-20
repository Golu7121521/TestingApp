package com.premiumnotes.app.domain.model

data class Note(
    val id: Long,
    val title: String,
    val content: String,
    val colorArgb: Long,
    val categoryId: Long?,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val isTrashed: Boolean,
    val createdAt: Long,
    val updatedAt: Long
) {
    val wordCount: Int
        get() = content.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

    val charCount: Int
        get() = content.length
}

data class Category(val id: Long, val name: String, val colorArgb: Long)

data class Reminder(
    val id: Long,
    val noteId: Long,
    val triggerAtMillis: Long,
    val isCompleted: Boolean
)

enum class SortOrder { NEWEST, OLDEST, ALPHABETICAL }

enum class LayoutMode { GRID, LIST }

enum class ThemeMode { SYSTEM, LIGHT, DARK }
