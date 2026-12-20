package com.premiumnotes.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Brand palette. Colors are kept here so the Compose theme and XML resources stay in sync. */
object AppColors {
    val White = Color(0xFFFFFFFF)
    val Indigo100 = Color(0xFFE0E3FF)
    val Indigo200 = Color(0xFFBCC3FF)
    val Indigo700 = Color(0xFF3F4FC4)
    val Indigo800 = Color(0xFF2E3A9E)
    val Indigo900 = Color(0xFF1A2370)
    val Teal100 = Color(0xFFCCEFEA)
    val Teal200 = Color(0xFF9ED9D0)
    val Teal700 = Color(0xFF1F7A70)
    val Teal800 = Color(0xFF17605A)
    val Teal900 = Color(0xFF0B3F3A)
    val Paper = Color(0xFFFBFAF7)
    val PaperVariant = Color(0xFFEFEDE7)
    val Ink = Color(0xFF1C1B1F)
    val InkMuted = Color(0xFF5B5862)
    val Outline = Color(0xFFCAC6D0)
    val NightPaper = Color(0xFF121216)
    val NightPaperVariant = Color(0xFF1F1E24)
    val NightInk = Color(0xFFE6E3EA)
    val NightInkMuted = Color(0xFFC9C5CF)
    val NightOutline = Color(0xFF49464F)

    /** Note background colors offered in the editor (ARGB longs stored in Room). */
    val NoteColors: List<Long> = listOf(
        0xFFFFFFFF, 0xFFFFF4C2, 0xFFFFD8D3, 0xFFD7F5E0, 0xFFD6E9FF, 0xFFE8DAFF, 0xFFFFE3F1
    )
}
