package com.premiumnotes.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.premiumnotes.app.R
import com.premiumnotes.app.data.database.Converters
import com.premiumnotes.app.data.database.NoteEntity
import com.premiumnotes.app.domain.model.ChecklistItem
import com.premiumnotes.app.ui.components.NoteColorSwatch
import com.premiumnotes.app.ui.components.ReminderScheduleDialog
import com.premiumnotes.app.ui.theme.NotePaletteDark
import com.premiumnotes.app.ui.theme.NotePaletteLight
import com.premiumnotes.app.ui.theme.noteCardColor
import com.premiumnotes.app.utilities.TextStatsUtils
import com.premiumnotes.app.viewmodels.NotesViewModel
import com.premiumnotes.app.viewmodels.RemindersViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    noteId: Long?,
    notesViewModel: NotesViewModel,
    remindersViewModel: RemindersViewModel,
    onNavigateBack: () -> Unit
) {
    val converters = remember { Converters() }
    val scope = rememberCoroutineScope()
    val uiState by notesViewModel.uiState.collectAsStateWithLifecycle()

    var currentNoteId by remember { mutableLongStateOf(noteId ?: 0L) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var isPinned by remember { mutableStateOf(false) }
    var checklist by remember { mutableStateOf<List<ChecklistItem>>(emptyList()) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(noteId == null) }
    var saveStatus by remember { mutableStateOf("") }

    LaunchedEffect(noteId) {
        if (noteId != null && noteId > 0L) {
            notesViewModel.getNoteById(noteId)?.let { existing ->
                currentNoteId = existing.id
                title = existing.title
                content = existing.content
                colorIndex = existing.colorIndex
                categoryId = existing.categoryId
                isPinned = existing.isPinned
                checklist = converters.toChecklist(existing.checklistJson)
            }
            loaded = true
        }
    }

    // Auto-save for Edit Note mode & drafts
    LaunchedEffect(title, content, colorIndex, categoryId, isPinned, checklist, loaded) {
        if (!loaded) return@LaunchedEffect
        if (title.isBlank() && content.isBlank() && checklist.isEmpty()) return@LaunchedEffect
        delay(800)
        val savedId = notesViewModel.saveOrUpdateNote(
            NoteEntity(
                id = currentNoteId,
                title = title,
                content = content,
                checklistJson = converters.fromChecklist(checklist),
                colorIndex = colorIndex,
                categoryId = categoryId,
                isPinned = isPinned
            )
        )
        currentNoteId = savedId
        saveStatus = "Saved"
    }

    val isDark = isSystemInDarkTheme()
    val bgColor = noteCardColor(colorIndex, isDark)
    val palette = if (isDark) NotePaletteDark else NotePaletteLight
    val stats = remember(title, content) { TextStatsUtils.compute(title, content) }

    Scaffold(
        containerColor = bgColor,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (currentNoteId == 0L) "New Note" else "Edit Note",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_back),
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            painter = painterResource(if (isPinned) R.drawable.ic_pin_filled else R.drawable.ic_pin),
                            contentDescription = "Toggle pin"
                        )
                    }
                    IconButton(onClick = { showReminderDialog = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_reminder),
                            contentDescription = "Add reminder"
                        )
                    }
                    IconButton(onClick = { showColorPicker = !showColorPicker }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_palette),
                            contentDescription = "Choose note color"
                        )
                    }
                    IconButton(onClick = {
                        scope.launch {
                            if (title.isNotBlank() || content.isNotBlank() || checklist.isNotEmpty()) {
                                currentNoteId = notesViewModel.saveOrUpdateNote(
                                    NoteEntity(
                                        id = currentNoteId,
                                        title = title,
                                        content = content,
                                        checklistJson = converters.fromChecklist(checklist),
                                        colorIndex = colorIndex,
                                        categoryId = categoryId,
                                        isPinned = isPinned
                                    )
                                )
                            }
                            onNavigateBack()
                        }
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_save),
                            contentDescription = "Save note"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (showColorPicker) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val names = listOf("Default", "Sage", "Sand", "Blush", "Sky", "Lavender")
                    palette.forEachIndexed { idx, color ->
                        NoteColorSwatch(
                            color = color,
                            isSelected = colorIndex == idx,
                            label = names.getOrElse(idx) { "Color $idx" },
                            onClick = { colorIndex = idx }
                        )
                    }
                }
            }

            if (uiState.categories.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = categoryId == null,
                            onClick = { categoryId = null },
                            label = { Text("No Folder") }
                        )
                    }
                    items(uiState.categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = categoryId == cat.id,
                            onClick = { categoryId = cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }

            // Rich Text Formatting & Checklist Toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { content = "$content **bold text** " }) {
                    Icon(painter = painterResource(R.drawable.ic_bold), contentDescription = "Insert bold text")
                }
                IconButton(onClick = { content = "$content _italic text_ " }) {
                    Icon(painter = painterResource(R.drawable.ic_italic), contentDescription = "Insert italic text")
                }
                IconButton(onClick = {
                    val prefix = if (content.isEmpty() || content.endsWith("\n")) "• " else "\n• "
                    content += prefix
                }) {
                    Icon(painter = painterResource(R.drawable.ic_bullet), contentDescription = "Insert bullet point")
                }
                IconButton(onClick = {
                    checklist = checklist + ChecklistItem(id = UUID.randomUUID().toString(), text = "")
                }) {
                    Icon(painter = painterResource(R.drawable.ic_checklist), contentDescription = "Add checklist item")
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${stats.words} words • ${stats.characters} chars",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Title", style = MaterialTheme.typography.headlineSmall) },
                textStyle = MaterialTheme.typography.headlineSmall,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text("Start writing your note...") },
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                ),
                minLines = 8,
                modifier = Modifier.fillMaxWidth()
            )

            if (checklist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Checklist",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                checklist.forEachIndexed { index, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = item.isChecked,
                            onCheckedChange = { checked ->
                                checklist = checklist.toMutableList().also {
                                    it[index] = item.copy(isChecked = checked)
                                }
                            }
                        )
                        OutlinedTextField(
                            value = item.text,
                            onValueChange = { newText ->
                                checklist = checklist.toMutableList().also {
                                    it[index] = item.copy(text = newText)
                                }
                            },
                            placeholder = { Text("Task item") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            checklist = checklist.toMutableList().also { it.removeAt(index) }
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Remove checklist item"
                            )
                        }
                    }
                }
                TextButton(onClick = {
                    checklist = checklist + ChecklistItem(id = UUID.randomUUID().toString(), text = "")
                }) {
                    Text("+ Add checklist item")
                }
            }

            if (saveStatus.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = saveStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showReminderDialog) {
        ReminderScheduleDialog(
            onDismiss = { showReminderDialog = false },
            onConfirm = { triggerMillis ->
                scope.launch {
                    val ensuredId = if (currentNoteId == 0L) {
                        notesViewModel.saveOrUpdateNote(
                            NoteEntity(
                                title = title.ifBlank { "Untitled Note" },
                                content = content,
                                checklistJson = converters.fromChecklist(checklist),
                                colorIndex = colorIndex,
                                categoryId = categoryId,
                                isPinned = isPinned
                            )
                        ).also { currentNoteId = it }
                    } else currentNoteId

                    remindersViewModel.addOrUpdateReminder(
                        noteId = ensuredId,
                        title = title.ifBlank { "Untitled Note" },
                        preview = content,
                        triggerAtMillis = triggerMillis
                    )
                    showReminderDialog = false
                }
            }
        )
    }
}
