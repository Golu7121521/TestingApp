package com.example.offlineai

import android.content.Context
import android.net.Uri
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import java.io.File

class LlmEngine(private val context: Context) {

    private var llm: LlmInference? = null
    private val prefs = context.getSharedPreferences("llm_state", Context.MODE_PRIVATE)

    fun modelFile(): File = File(context.filesDir, "model.task")

    fun isModelAvailable(): Boolean = modelFile().exists() && modelFile().length() > 0

    fun isLoaded(): Boolean = llm != null

    /** True if the previous load never finished (app probably crashed while loading). */
    fun lastLoadCrashed(): Boolean = prefs.getBoolean("loading", false)

    @Synchronized
    fun importModel(uri: Uri) {
        close()
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Could not open the selected file")
        input.use { src ->
            modelFile().outputStream().use { dst -> src.copyTo(dst) }
        }
        prefs.edit().putBoolean("loading", false).commit()
    }

    @Synchronized
    fun load() {
        if (llm != null) return
        // commit() synchronously: if the app crashes natively below, this flag stays true
        prefs.edit().putBoolean("loading", true).commit()
        try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelFile().absolutePath)
                .setMaxTokens(512)
                .setTopK(40)
                .setTemperature(0.8f)
                .setRandomSeed(0)
                .build()
            llm = LlmInference.createFromOptions(context, options)
        } finally {
            prefs.edit().putBoolean("loading", false).commit()
        }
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

    @Synchronized
    fun deleteModel() {
        close()
        modelFile().delete()
        prefs.edit().putBoolean("loading", false).commit()
    }
}