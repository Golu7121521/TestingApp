package com.premiumnotes.app.utilities

data class TextStats(
    val words: Int,
    val characters: Int
)

object TextStatsUtils {
    fun compute(title: String, content: String): TextStats {
        val combined = "$title $content".trim()
        val words = if (combined.isBlank()) 0 else combined.split(Regex("\\s+")).size
        val characters = title.length + content.length
        return TextStats(words = words, characters = characters)
    }
}
