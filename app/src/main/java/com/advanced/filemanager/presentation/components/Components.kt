@file:OptIn(ExperimentalMaterial3Api::class)

package com.advanced.filemanager.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.advanced.filemanager.data.model.FileCategory
import com.advanced.filemanager.data.model.FileEntry
import com.advanced.filemanager.data.model.categoryOf
import com.advanced.filemanager.data.model.TEXT_EXTENSIONS
import com.advanced.filemanager.filesystem.ConflictAction
import com.advanced.filemanager.filesystem.ConflictDecision
import com.advanced.filemanager.presentation.ConflictRequest
import java.io.File

class MenuItem(val label: String, val action: () -> Unit)

@Composable
fun FileIcon(entry: FileEntry, size: Dp, modifier: Modifier = Modifier) {
    val cat = categoryOf(entry.ext)
    if (!entry.isDirectory && (cat == FileCategory.IMAGES || cat == FileCategory.VIDEOS)) {
        val fallback = rememberVectorPainter(if (cat == FileCategory.IMAGES) Icons.Default.Image else Icons.Default.Movie)
        AsyncImage(
            model = entry.file,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            placeholder = fallback,
            error = fallback,
            modifier = modifier.size(size).clip(RoundedCornerShape(4.dp))
        )
        return
    }
    val icon: ImageVector
    var tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
    if (entry.isDirectory) {
        icon = Icons.Default.Folder
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
    } else if (cat == FileCategory.AUDIO) {
        icon = Icons.Default.Audiotrack; tint = Color(0xFF8E44AD)
    } else if (cat == FileCategory.ARCHIVES) {
        icon = Icons.Default.Archive; tint = Color(0xFFB9770E)
    } else if (entry.ext == "pdf") {
        icon = Icons.Default.PictureAsPdf; tint = Color(0xFFC0392B)
    } else if (entry.ext == "apk") {
        icon = Icons.Default.Android; tint = Color(0xFF2E8B57)
    } else if (entry.ext in TEXT_EXTENSIONS) {
        icon = Icons.Default.Code
    } else {
        icon = Icons.Default.Description
    }
    Icon(icon, contentDescription = null, tint = tint, modifier = modifier.size(size))
}

@Composable
fun MenuDialog(title: String, items: List<MenuItem>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                items.forEach { item ->
                    Text(
                        item.label,
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onDismiss(); item.action() }
                            .padding(vertical = 13.dp, horizontal = 4.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirmText: String,
    validate: (String) -> String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val error = if (text.isEmpty()) null else validate(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                isError = error != null,
                supportingText = { if (error != null) Text(error) }
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank() && error == null) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmText: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun InfoDialog(title: String, rows: List<Pair<String, String>>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (k, v) ->
                    Column {
                        Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
        Text(title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun ConflictDialog(req: ConflictRequest, onDecision: (ConflictDecision) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    val name = File(req.path).name
    AlertDialog(
        onDismissRequest = { onDecision(ConflictDecision(ConflictAction.CANCEL)) },
        title = { Text("File already exists") },
        text = {
            Column {
                Text("\"$name\" already exists in the destination. What would you like to do?")
                Row(
                    Modifier.fillMaxWidth().clickable { all = !all }.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = all, onCheckedChange = { all = it })
                    Text("Apply to all remaining conflicts")
                }
                TextButton(onClick = { onDecision(ConflictDecision(ConflictAction.OVERWRITE, all)) }) { Text("Overwrite") }
                TextButton(onClick = { onDecision(ConflictDecision(ConflictAction.KEEP_BOTH, all)) }) { Text("Keep both (rename)") }
                TextButton(onClick = { onDecision(ConflictDecision(ConflictAction.SKIP, all)) }) { Text("Skip") }
                TextButton(onClick = { onDecision(ConflictDecision(ConflictAction.CANCEL)) }) { Text("Cancel operation") }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun ExtractDialog(archive: File, otherDir: File, onExtract: (File) -> Unit, onDismiss: () -> Unit) {
    val parent = archive.absoluteFile.parentFile ?: archive
    val newFolder = File(parent, archive.nameWithoutExtension).absolutePath
    var path by rememberSaveable { mutableStateOf(newFolder) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Extract archive") },
        text = {
            Column {
                Text("Destination folder (you can edit the path):", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = path, onValueChange = { path = it })
                TextButton(onClick = { path = newFolder }) { Text("New folder next to archive") }
                TextButton(onClick = { path = parent.absolutePath }) { Text("Same folder as archive") }
                TextButton(onClick = { path = otherDir.absolutePath }) { Text("Other panel's folder") }
            }
        },
        confirmButton = { TextButton(onClick = { onExtract(File(path.trim())) }, enabled = path.isNotBlank()) { Text("Extract") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AboutDialog(version: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Advanced File Manager") },
        text = {
            Text(
                "Version $version\nPackage: com.advanced.filemanager\n\nA dual-pane file manager with a built-in editor, " +
                    "ZIP manager, search and media viewers."
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
