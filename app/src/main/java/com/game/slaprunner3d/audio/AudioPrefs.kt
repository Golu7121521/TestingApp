package com.game.slaprunner3d.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Persists game settings, best score, and user-picked MP3 dialogue clips
 * copied into app-private storage via Android Storage Access Framework (SAF).
 */
object AudioPrefs {
    private const val PREFS_NAME = "slap_runner_prefs_v2"
    private const val KEY_CHASER_NAME = "chaser_audio_name"
    private const val KEY_CHASER_DURATION = "chaser_audio_duration_ms"
    private const val KEY_BEST_SCORE = "best_score"
    private const val KEY_MASTER_SOUND = "master_sound_enabled"
    private const val KEY_MUSIC_VOL = "music_volume_pct"
    private const val KEY_SFX_VOL = "sfx_volume_pct"

    const val MAX_CHASER_MS = 5000L
    const val MAX_SLAP_MS = 3000L
    const val SLAP_SLOT_COUNT = 5

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun audioDir(context: Context): File {
        val dir = File(context.filesDir, "custom_audio")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    // --- Sound & Volume Settings ---
    fun isMasterSoundEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MASTER_SOUND, true)

    fun setMasterSoundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_MASTER_SOUND, enabled).apply()
    }

    fun getMusicVolumePct(context: Context): Int =
        prefs(context).getInt(KEY_MUSIC_VOL, 60).coerceIn(0, 100)

    fun setMusicVolumePct(context: Context, pct: Int) {
        prefs(context).edit().putInt(KEY_MUSIC_VOL, pct.coerceIn(0, 100)).apply()
    }

    fun getSfxVolumePct(context: Context): Int =
        prefs(context).getInt(KEY_SFX_VOL, 90).coerceIn(0, 100)

    fun setSfxVolumePct(context: Context, pct: Int) {
        prefs(context).edit().putInt(KEY_SFX_VOL, pct.coerceIn(0, 100)).apply()
    }

    // --- Best Score ---
    fun getBestScore(context: Context): Int =
        prefs(context).getInt(KEY_BEST_SCORE, 0)

    fun saveBestScoreIfHigher(context: Context, score: Int): Boolean {
        val current = getBestScore(context)
        if (score > current) {
            prefs(context).edit().putInt(KEY_BEST_SCORE, score).apply()
            return true
        }
        return false
    }

    // --- Custom MP3 File Paths ---
    fun getChaserFile(context: Context): File = File(audioDir(context), "chaser_voice.mp3")

    fun getSlapFile(context: Context, slotIndex: Int): File =
        File(audioDir(context), "slap_voice_${slotIndex}.mp3")

    fun hasChaserAudio(context: Context): Boolean {
        val f = getChaserFile(context)
        return f.exists() && f.length() > 0L
    }

    fun hasSlapAudio(context: Context, slotIndex: Int): Boolean {
        val f = getSlapFile(context, slotIndex)
        return f.exists() && f.length() > 0L
    }

    fun getChaserDisplayInfo(context: Context): String? {
        if (!hasChaserAudio(context)) return null
        val name = prefs(context).getString(KEY_CHASER_NAME, "chaser_voice.mp3") ?: "chaser_voice.mp3"
        val durMs = prefs(context).getLong(KEY_CHASER_DURATION, 0L)
        return "$name (${String.format(Locale.US, "%.1fs", durMs / 1000f)})"
    }

    fun getSlapDisplayInfo(context: Context, slotIndex: Int): String? {
        if (!hasSlapAudio(context, slotIndex)) return null
        val name = prefs(context).getString("slap_name_$slotIndex", "slap_${slotIndex + 1}.mp3")
            ?: "slap_${slotIndex + 1}.mp3"
        val durMs = prefs(context).getLong("slap_dur_$slotIndex", 0L)
        return "$name (${String.format(Locale.US, "%.1fs", durMs / 1000f)})"
    }

    fun clearChaserAudio(context: Context) {
        getChaserFile(context).delete()
        prefs(context).edit()
            .remove(KEY_CHASER_NAME)
            .remove(KEY_CHASER_DURATION)
            .apply()
    }

    fun clearSlapAudio(context: Context, slotIndex: Int) {
        getSlapFile(context, slotIndex).delete()
        prefs(context).edit()
            .remove("slap_name_$slotIndex")
            .remove("slap_dur_$slotIndex")
            .apply()
    }

    fun resetAllCustomAudio(context: Context) {
        clearChaserAudio(context)
        for (i in 0 until SLAP_SLOT_COUNT) {
            clearSlapAudio(context, i)
        }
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

    /**
     * Strictly validates that the picked file is an MP3 within duration limits,
     * then copies it into app-private storage so it survives restarts without extra permissions.
     */
    fun importMp3FromUri(
        context: Context,
        uri: Uri,
        isChaser: Boolean,
        slotIndex: Int = 0
    ): ImportResult {
        val displayName = getFileName(context, uri)
        val mimeType = context.contentResolver.getType(uri)?.lowercase(Locale.US) ?: ""
        val isMp3Mime = mimeType.contains("mpeg") || mimeType.contains("mp3")
        val isMp3Ext = displayName.lowercase(Locale.US).endsWith(".mp3")

        if (!isMp3Mime && !isMp3Ext) {
            return ImportResult(false, "Only MP3 files are supported. Selected: $displayName")
        }

        val maxMs = if (isChaser) MAX_CHASER_MS else MAX_SLAP_MS
        val maxSec = maxMs / 1000

        val durationMs = getDurationMs(context, uri)
        if (durationMs <= 0L) {
            return ImportResult(false, "Could not read MP3 duration. Please pick a valid MP3 file.")
        }
        // Small 250ms tolerance for MP3 frame padding
        if (durationMs > maxMs + 250L) {
            val actualSec = String.format(Locale.US, "%.1f", durationMs / 1000f)
            return ImportResult(
                false,
                "MP3 is too long (${actualSec}s). Maximum allowed is ${maxSec} seconds."
            )
        }

        val targetFile = if (isChaser) getChaserFile(context) else getSlapFile(context, slotIndex)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return ImportResult(false, "Unable to open selected MP3 file.")
        } catch (e: Exception) {
            return ImportResult(false, "Failed to save MP3: ${e.message}")
        }

        if (isChaser) {
            prefs(context).edit()
                .putString(KEY_CHASER_NAME, displayName)
                .putLong(KEY_CHASER_DURATION, durationMs)
                .apply()
        } else {
            prefs(context).edit()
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
        } catch (_: Exception) {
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
}
