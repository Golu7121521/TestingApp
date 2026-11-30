package com.advanced.filemanager.data.model

import java.io.File
import java.util.Locale

enum class FileCategory(val label: String, val extensions: Set<String>) {
    IMAGES("Images", setOf("jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif")),
    VIDEOS("Videos", setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v")),
    AUDIO("Audio", setOf("mp3", "wav", "flac", "ogg", "m4a", "aac", "opus", "amr")),
    DOCUMENTS("Documents", setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "txt", "rtf", "md", "csv")),
    ARCHIVES("Archives", setOf("zip", "rar", "7z", "tar", "gz", "jar"))
}

val TEXT_EXTENSIONS = setOf(
    "txt", "log", "xml", "json", "html", "htm", "css", "js", "kt", "kts", "java", "md", "csv", "tsv",
    "ini", "conf", "properties", "yml", "yaml", "gradle", "sh", "sql", "py", "cfg"
)
val VIEWER_EXTENSIONS: Set<String> =
    FileCategory.IMAGES.extensions + FileCategory.VIDEOS.extensions + FileCategory.AUDIO.extensions + setOf("pdf", "json", "xml")
val ZIP_EXTENSIONS = setOf("zip", "jar")

fun categoryOf(ext: String): FileCategory? = FileCategory.entries.firstOrNull { ext in it.extensions }

fun fileExtension(name: String): String {
    val i = name.lastIndexOf('.')
    return if (i > 0 && i < name.length - 1) name.substring(i + 1).lowercase(Locale.ROOT) else ""
}

enum class SortOrder(val label: String) {
    NAME_ASC("Name A-Z"), NAME_DESC("Name Z-A"),
    DATE_NEW("Date: newest first"), DATE_OLD("Date: oldest first"),
    SIZE_BIG("Size: largest first"), SIZE_SMALL("Size: smallest first"),
    TYPE("File type")
}

enum class FolderPlacement(val label: String) { FIRST("Folders first"), LAST("Folders last"), MIXED("Mixed") }
enum class ViewMode(val label: String) { LIST("List"), GRID("Grid"), COMPACT("Compact") }
enum class ThemeMode(val label: String) { SYSTEM("System default"), LIGHT("Light"), DARK("Dark") }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val startDir: String = "",
    val defaultPanel: Int = 0,
    val showHidden: Boolean = false,
    val showExt: Boolean = true,
    val sort: SortOrder = SortOrder.NAME_ASC,
    val folders: FolderPlacement = FolderPlacement.FIRST,
    val view: ViewMode = ViewMode.LIST,
    val confirmDelete: Boolean = true,
    val confirmOverwrite: Boolean = true,
    val haptic: Boolean = true,
    val fontScale: Float = 1f
)

data class FileEntry(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val hidden: Boolean,
    val ext: String
) {
    val path: String get() = file.absolutePath
}

fun File.toEntry(): FileEntry {
    val dir = isDirectory
    return FileEntry(this, name, dir, if (dir) 0L else length(), lastModified(), name.startsWith("."), if (dir) "" else fileExtension(name))
}

fun sortEntries(list: List<FileEntry>, order: SortOrder, placement: FolderPlacement): List<FileEntry> {
    val byName = compareBy<FileEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    val base: Comparator<FileEntry> = when (order) {
        SortOrder.NAME_ASC -> byName
        SortOrder.NAME_DESC -> byName.reversed()
        SortOrder.DATE_NEW -> compareByDescending<FileEntry> { it.modified }.then(byName)
        SortOrder.DATE_OLD -> compareBy<FileEntry> { it.modified }.then(byName)
        SortOrder.SIZE_BIG -> compareByDescending<FileEntry> { it.size }.then(byName)
        SortOrder.SIZE_SMALL -> compareBy<FileEntry> { it.size }.then(byName)
        SortOrder.TYPE -> compareBy<FileEntry> { it.ext }.then(byName)
    }
    val full: Comparator<FileEntry> = when (placement) {
        FolderPlacement.FIRST -> compareBy<FileEntry> { !it.isDirectory }.then(base)
        FolderPlacement.LAST -> compareBy<FileEntry> { it.isDirectory }.then(base)
        FolderPlacement.MIXED -> base
    }
    return list.sortedWith(full)
}
