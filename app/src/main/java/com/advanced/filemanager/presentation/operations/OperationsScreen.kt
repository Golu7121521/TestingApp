@file:OptIn(ExperimentalMaterial3Api::class)

package com.advanced.filemanager.presentation.operations

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.advanced.filemanager.presentation.MainViewModel
import com.advanced.filemanager.presentation.OpStatus
import com.advanced.filemanager.presentation.components.EmptyState
import com.advanced.filemanager.presentation.components.appBarColors

@Composable
fun OperationsScreen(vm: MainViewModel) {
    val ops by vm.ops.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("File operations") },
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = { vm.clearFinishedOps() }) { Text("Clear finished", color = androidx.compose.ui.graphics.Color.White) } }
            )
        }
    ) { pad ->
        if (ops.isEmpty()) {
            EmptyState(Icons.Default.Check, "No operations", "Copy, move, delete, compress and extract jobs appear here.", Modifier.padding(pad))
        } else {
            LazyColumn(Modifier.padding(pad)) {
                items(ops.reversed(), key = { it.id }) { op ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(op.title, style = MaterialTheme.typography.titleSmall)
                        val status = when (op.status) {
                            OpStatus.QUEUED -> "Queued"
                            OpStatus.RUNNING -> if (op.progress >= 0f) "Running - ${(op.progress * 100).toInt()}%" else "Running"
                            OpStatus.DONE -> "Completed"
                            OpStatus.FAILED -> "Failed"
                            OpStatus.CANCELLED -> "Cancelled"
                        }
                        Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (op.status == OpStatus.RUNNING) {
                            if (op.progress >= 0f) LinearProgressIndicator(progress = { op.progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                        if (op.detail.isNotEmpty()) {
                            Text(op.detail, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        }
                        if (op.status == OpStatus.RUNNING || op.status == OpStatus.QUEUED) {
                            Row { TextButton(onClick = { vm.cancelOp(op.id) }) { Text("Cancel") } }
                        }
                    }
                }
            }
        }
    }
}
