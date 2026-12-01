package com.example.offlineai

import android.content.Context
import android.net.Uri
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import java.io.File

/**
 * Model is stored in the app's private internal storage.
 * No file-path or permission issues.
 */
class LlmEngine(private val context: Context) {

    private var llm: LlmInference? = null

    fun modelFile(): File = File(context.filesDir, "model.task")

    fun isModelAvailable(): Boolean = modelFile().exists() && modelFile().length() > 0

    /** Copies the user-picked file into app storage. Run on a background thread. */
    @Synchronized
    fun importModel(uri: Uri) {
        close()
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Could not open the selected file")
        input.use { src ->
            modelFile().outputStream().use { dst -> src.copyTo(dst) }
        }
    }

    @Synchronized
    fun load() {
        if (llm != null) return
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(modelFile().absolutePath)
            .setMaxTokens(512)
            .setTopK(40)
            .setTemperature(0.8f)
            .setRandomSeed(0)
            .build()
        llm = LlmInference.createFromOptions(context, options)
    }

    /** Blocking call. Run it on a background thread. */
    fun generate(prompt: String): String {
        val model = llm ?: error("Model is not loaded")
        return model.generateResponse(prompt)
    }

    @Synchronized
    fun close() {
        llm?.close()
        llm = null
    }
}