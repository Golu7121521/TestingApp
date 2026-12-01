package com.example.offlineai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
    var ready by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<Pair<Boolean, String>>() } // true = user
    var status by remember { mutableStateOf("Checking model...") }

    val loadModel: () -> Unit = {
        scope.launch {
            busy = true
            status = "Loading model... (first time can take 30 sec or more)"
            try {
                withContext(Dispatchers.IO) { engine.load() }
                ready = true
                status = "Ready (100% offline)"
            } catch (e: Throwable) {
                ready = false
                status = "Load error: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "Copying model file, please wait..."
                try {
                    withContext(Dispatchers.IO) { engine.importModel(uri) }
                    ready = false
                    status = "Model copied. Tap 'Load model'."
                } catch (e: Throwable) {
                    status = "Import error: ${e.message}"
                } finally {
                    busy = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        status = when {
            !engine.isModelAvailable() ->
                "No model yet. Tap 'Import model' and pick your .task file."
            engine.lastLoadCrashed() ->
                "Last load crashed (model may be too big for this phone). Try 'Load model' once, or delete it and import a smaller model."
            else ->
                "Model found. Tap 'Load model'."
        }
    }

    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Text(status, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(8.dp))

        Button(
            onClick = { picker.launch(arrayOf("*/*")) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Import model (.task file)")
        }

        if (engine.isModelAvailable() && !ready) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { loadModel() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Load model")
            }
        }

        if (engine.isModelAvailable()) {
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        busy = true
                        withContext(Dispatchers.IO) { engine.deleteModel() }
                        ready = false
                        messages.clear()
                        status = "Model deleted. Import a new one."
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Delete model")
            }
        }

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
                enabled = ready && !busy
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
                            } catch (e: Throwable) {
                                "Error: ${e.message}"
                            }
                        }
                        messages.add(false to reply)
                        busy = false
                    }
                },
                enabled = ready && !busy && input.isNotBlank()
            ) {
                Text("Send")
            }
        }
    }
}