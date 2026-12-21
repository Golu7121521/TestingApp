package com.example.geminichat

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.client.generativeai.Chat
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessage(val text: String, val fromUser: Boolean)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val apiKey: String = ""
)

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        ChatUiState(apiKey = prefs.getString("api_key", "") ?: "")
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var chat: Chat? = null

    fun saveApiKey(key: String) {
        prefs.edit().putString("api_key", key).apply()
        chat = null
        _uiState.update { it.copy(apiKey = key) }
    }

    fun clearChat() {
        chat = null
        _uiState.update { it.copy(messages = emptyList()) }
    }

    fun send(text: String) {
        val prompt = text.trim()
        val current = _uiState.value
        if (prompt.isEmpty() || current.isLoading) return

        if (current.apiKey.isBlank()) {
            _uiState.update {
                it.copy(messages = it.messages + ChatMessage("Please add your Gemini API key in settings first.", false))
            }
            return
        }

        _uiState.update {
            it.copy(messages = it.messages + ChatMessage(prompt, true), isLoading = true)
        }

        viewModelScope.launch {
            try {
                val session = chat ?: GenerativeModel(
                    modelName = MODEL_NAME,
                    apiKey = current.apiKey
                ).startChat().also { chat = it }

                val response = session.sendMessage(prompt)
                val reply = response.text ?: "(No text returned)"
                _uiState.update {
                    it.copy(messages = it.messages + ChatMessage(reply, false), isLoading = false)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        messages = it.messages + ChatMessage("Error: ${e.message ?: "Unknown error"}", false),
                        isLoading = false
                    )
                }
            }
        }
    }

    companion object {
        const val MODEL_NAME = "gemini-2.5-flash"
    }
}
