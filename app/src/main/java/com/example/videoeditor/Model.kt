@file:OptIn(UnstableApi::class)

package com.example.videoeditor

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.runtime.*
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import java.io.File

enum class Kind { TEXT, EMOJI, IMAGE }

data class Overlay(
    val id: Long,
    val kind: Kind,
    val content: String,
    val color: Int = android.graphics.Color.WHITE,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val size: Float = 0.12f
)

enum class Filter(val label: String) {
    NONE("Original"), BW("B&W"), INVERT("Invert"), WARM("Warm"), COOL("Cool"),
    VIVID("Vivid"), BRIGHT("Bright"), CONTRAST("Contrast");

    fun effects(): List<Effect> = when (this) {
        NONE -> emptyList()
        BW -> listOf(RgbFilter.createGrayscaleFilter())
        INVERT -> listOf(RgbFilter.createInvertedFilter())
        WARM -> listOf(RgbAdjustment.Builder().setRedScale(1.15f).setBlueScale(0.85f).build())
        COOL -> listOf(RgbAdjustment.Builder().setRedScale(0.85f).setBlueScale(1.15f).build())
        VIVID -> listOf(HslAdjustment.Builder().adjustSaturation(30f).build())
        BRIGHT -> listOf(Brightness(0.2f))
        CONTRAST -> listOf(Contrast(0.3f))
    }
}

class EditorState {
    var uri by mutableStateOf<Uri?>(null)
    var durationMs by mutableLongStateOf(0L)
    var baseW by mutableIntStateOf(1080)
    var baseH by mutableIntStateOf(1920)
    var trimStart by mutableFloatStateOf(0f)
    var trimEnd by mutableFloatStateOf(1f)
    var trimVersion by mutableIntStateOf(0)
    var speed by mutableFloatStateOf(1f)
    var filter by mutableStateOf(Filter.NONE)
    var rotation by mutableIntStateOf(0)
    var muteOriginal by mutableStateOf(false)
    var track by mutableStateOf<Track?>(null)
    var musicUri by mutableStateOf<Uri?>(null)
    var musicName by mutableStateOf("None")
    var selectedId by mutableStateOf<Long?>(null)
    val overlays = mutableStateListOf<Overlay>()
    val cutouts = mutableStateListOf<File>()

    val dispW: Int get() = if (rotation % 180 == 0) baseW else baseH
    val dispH: Int get() = if (rotation % 180 == 0) baseH else baseW

    fun add(o: Overlay) { overlays.add(o); selectedId = o.id }
    fun remove(id: Long) { overlays.removeAll { it.id == id }; selectedId = null }
    fun update(id: Long, f: (Overlay) -> Overlay) {
        val i = overlays.indexOfFirst { it.id == id }
        if (i >= 0) overlays[i] = f(overlays[i])
    }

    fun rotationEffects(): List<Effect> =
        if (rotation == 0) emptyList()
        else listOf(ScaleAndRotateTransformation.Builder().setRotationDegrees(rotation.toFloat()).build())

    fun load(ctx: Context, u: Uri) {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, u)
            val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
            var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            durationMs = d; baseW = w; baseH = h
        } finally { r.release() }
        trimStart = 0f; trimEnd = 1f; speed = 1f; filter = Filter.NONE; rotation = 0
        overlays.clear(); selectedId = null
        trimVersion++
        uri = u
    }
}
