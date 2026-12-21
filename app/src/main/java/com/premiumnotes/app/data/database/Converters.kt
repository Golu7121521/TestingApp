package com.premiumnotes.app.data.database

import androidx.room.TypeConverter
import com.premiumnotes.app.domain.model.ChecklistItem

class Converters {
    @TypeConverter
    fun fromChecklist(items: List<ChecklistItem>): String {
        if (items.isEmpty()) return ""
        return items.joinToString(separator = "\n") { item ->
            val flag = if (item.isChecked) "1" else "0"
            "${item.id}|$flag|${item.text.replace("|", " ").replace("\n", " ")}"
        }
    }

    @TypeConverter
    fun toChecklist(raw: String): List<ChecklistItem> {
        if (raw.isBlank()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            val parts = line.split("|", limit = 3)
            if (parts.size == 3) {
                ChecklistItem(
                    id = parts[0],
                    isChecked = parts[1] == "1",
                    text = parts[2]
                )
            } else null
        }
    }
}
