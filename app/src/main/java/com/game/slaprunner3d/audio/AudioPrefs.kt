package com.game.slaprunner3d.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object AudioPrefs {
    private const val PREFS_NAME = "slap_runner_audio_prefs"
    private const val KEY_CHASER_NAME = "chaser_audio_name"
    private const val KEY_CHASER_DURATION = "chaser_audio_duration_ms"
    private const val KEY_BEST_SCORE = "best_slap_score"

    const val MAX_CHASER_MS = 5000L
    const val MAX_SLAP_MS = 3000L
    const val SLAP_SLOT_COUNT = 5

    private fun audioDir(context: Context): File {
        val dir = File(context.filesDir, "custom_audio")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getChaserFile(context: Context): File = File(audioDir(context), "chaser_voice.mp3")

    fun getSlapFile(context: Context, slotIndex: Int): File =
        File(audioDir(context), "slap_voice_${slotIndex}.mp3")

    fun hasChaserAudio(context: Context): Boolean = getChaserFile(context).exists()

    fun hasSlapAudio(context: Context, slotIndex: Int): Boolean =
        getSlapFile(context, slotIndex).exists()

    fun getChaserDisplayInfo(context: Context): String? {
        if (!hasChaserAudio(context)) return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val name = prefs.getString(KEY_CHASER_NAME, "chaser_voice.mp3") ?: "chaser_voice.mp3"
        val durMs = prefs.getLong(KEY_CHASER_DURATION, 0L)
        return "$name (${String.format(Locale.US, "%.1fs", durMs / 1000f)})"
    }

    fun getSlapDisplayInfo(context: Context, slotIndex: Int): String? {
        if (!hasSlapAudio(context, slotIndex)) return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val name = prefs.getString("slap_name_$slotIndex", "slap_${slotIndex + 1}.mp3")
            ?: "slap_${slotIndex + 1}.mp3"
        val durMs = prefs.getLong("slap_dur_$slotIndex", 0L)
        return "$name (${String.format(Locale.US, "%.1fs", durMs / 1000f)})"
    }

    fun clearChaserAudio(context: Context) {
        getChaserFile(context).delete()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_CHASER_NAME)
            .remove(KEY_CHASER_DURATION)
            .apply()
    }

    fun clearSlapAudio(context: Context, slotIndex: Int) {
        getSlapFile(context, slotIndex).delete()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("slap_name_$slotIndex")
            .remove("slap_dur_$slotIndex")
            .apply()
    }

    fun getAvailableSlapFiles(context: Context): List<File> {
        val list = mutableListOf<File>()
        for (i in 0 until SLAP_SLOT_COUNT) {
            val f = getSlapFile(context, i)
            if (f.exists() && f.length() > 0L) {
                list.add(f)
            }
        }
        return list
    }

    data class ImportResult(val success: Boolean, val message: String)

    fun importAudioFromUri(
        context: Context,
        uri: Uri,
        isChaser: Boolean,
        slotIndex: Int = 0
    ): ImportResult {
        val maxMs = if (isChaser) MAX_CHASER_MS else MAX_SLAP_MS
        val maxSec = maxMs / 1000

        val durationMs = getDurationMs(context, uri)
        if (durationMs <= 0L) {
            return ImportResult(false, "Invalid audio file. Please select a valid MP3 file.")
        }
        if (durationMs > maxMs + 250L) {
            val actualSec = String.format(Locale.US, "%.1f", durationMs / 1000f)
            return ImportResult(
                false,
                "Audio too long (${actualSec}s)! Maximum allowed is ${maxSec} seconds."
            )
        }

        val targetFile = if (isChaser) getChaserFile(context) else getSlapFile(context, slotIndex)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return ImportResult(false, "Could not read selected file.")
        } catch (e: Exception) {
            return ImportResult(false, "Error saving audio: ${e.message}")
        }

        val displayName = getFileName(context, uri)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (isChaser) {
            prefs.edit()
                .putString(KEY_CHASER_NAME, displayName)
                .putLong(KEY_CHASER_DURATION, durationMs)
                .apply()
        } else {
            prefs.edit()
                .putString("slap_name_$slotIndex", displayName)
                .putLong("slap_dur_$slotIndex", durationMs)
                .apply()
        }
        return ImportResult(
            true,
            "Saved: $displayName (${String.format(Locale.US, "%.1fs", durationMs / 1000f)})"
        )
    }

    private fun getDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun getFileName(context: Context, uri: Uri): String {
        var name = "audio.mp3"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex) ?: name
                }
            }
        } catch (_: Exception) {
        }
        return name
    }

    fun getBestScore(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_BEST_SCORE, 0)

    fun saveBestScoreIfHigher(context: Context, score: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (score > prefs.getInt(KEY_BEST_SCORE, 0)) {
            prefs.edit().putInt(KEY_BEST_SCORE, score).apply()
        }
    }
}
