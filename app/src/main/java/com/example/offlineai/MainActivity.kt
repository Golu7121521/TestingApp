package com.example.offlineai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var engine: LlmEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine = LlmEngine(applicationContext)
        setContent {
            MaterialTheme {
                ChatScreen(engine)
            }
        }
    }

    override fun onDestroy() {
        engine.close()
        super.onDestroy()
    }
}

@Composable
fun ChatScreen(engine: LlmEngine) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<Pair<Boolean, String>>() } // true = user
    var status by remember {
        mutableStateOf(
            if (engine.isModelAvailable()) "Loading model..."
            else "Model file not found: ${engine.modelFile().absolutePath}"
        )
    }

    LaunchedEffect(Unit) {
        if (engine.isModelAvailable()) {
            try {
                withContext(Dispatchers.IO) { engine.load() }
                status = "Ready (100% offline)"
            } catch (e: Exception) {
                status = "Load error: ${e.message}"
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Text(status, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(8.dp))

        LazyColumn(Modifier.weight(1f)) {
            items(messages) { (isUser, text) ->
                Text(
                    text = if (isUser) "You: $text" else "AI: $text",
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type a message...") },
                enabled = !busy
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val question = input.trim()
                    if (question.isEmpty()) return@Button
                    input = ""
                    messages.add(true to question)
                    busy = true
                    scope.launch {
                        val reply = withContext(Dispatchers.Default) {
                            try {
                                engine.generate(question)
                            } catch (e: Exception) {
                                "Error: ${e.message}"
                            }
                        }
                        messages.add(false to reply)
                        busy = false
                    }
                },
                enabled = !busy && input.isNotBlank()
            ) {
                Text("Send")
            }
        }
    }
}