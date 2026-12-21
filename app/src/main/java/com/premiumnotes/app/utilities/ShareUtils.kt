package com.premiumnotes.app.utilities

import android.content.Context
import android.content.Intent

object ShareUtils {
    fun shareNote(context: Context, title: String, content: String) {
        val shareText = buildString {
            if (title.isNotBlank()) {
                append(title.trim())
                append("\n\n")
            }
            append(content.trim())
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "Shared Note" })
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Note").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
