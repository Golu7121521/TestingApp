package com.advanced.filemanager.filesystem

import com.advanced.filemanager.data.model.FileCategory
import com.advanced.filemanager.data.model.fileExtension
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

data class SearchCriteria(
    val query: String = "",
    val root: File,
    val extensions: String = "",
    val category: FileCategory? = null,
    val caseSensitive: Boolean = false,
    val includeHidden: Boolean = false,
    val minSize: Long? = null,
    val maxSize: Long? = null,
    val modifiedAfter: Long? = null,
    val modifiedBefore: Long? = null,
    val maxResults: Int = 5000
) {
    val extensionSet: Set<String>
        get() = extensions.split(',', ' ').map { it.trim().trimStart('.').lowercase() }.filter { it.isNotEmpty() }.toSet()

    val filesOnly: Boolean
        get() = extensionSet.isNotEmpty() || category != null || minSize != null || maxSize != null ||
            modifiedAfter != null || modifiedBefore != null

    val hasFilters: Boolean get() = query.isNotBlank() || filesOnly
}

object SearchEngine {
    fun matches(c: SearchCriteria, f: File, isDir: Boolean): Boolean {
        if (isDir && c.filesOnly) return false
        if (c.query.isNotEmpty() && !f.name.contains(c.query, ignoreCase = !c.caseSensitive)) return false
        if (!isDir) {
            val ext = fileExtension(f.name)
            val exts = c.extensionSet
            if (exts.isNotEmpty() && ext !in exts) return false
            if (c.category != null && ext !in c.category.extensions) return false
            if (c.minSize != null || c.maxSize != null) {
                val len = f.length()
                if (c.minSize != null && len < c.minSize) return false
                if (c.maxSize != null && len > c.maxSize) return false
            }
        }
        if (c.modifiedAfter != null || c.modifiedBefore != null) {
            val m = f.lastModified()
            if (c.modifiedAfter != null && m < c.modifiedAfter) return false
            if (c.modifiedBefore != null && m > c.modifiedBefore) return false
        }
        return true
    }

    suspend fun search(c: SearchCriteria, onProgress: (scanned: Int, hits: Int) -> Unit, onHit: (File) -> Unit) =
        withContext(Dispatchers.IO) {
            if (!c.hasFilters) return@withContext
            val stack = ArrayDeque<File>()
            stack.addLast(c.root)
            var scanned = 0
            var hits = 0
            while (stack.isNotEmpty()) {
                currentCoroutineContext().ensureActive()
                val dir = stack.removeLast()
                val children = dir.listFiles() ?: continue
                for (f in children) {
                    scanned++
                    if (!c.includeHidden && f.name.startsWith(".")) continue
                    val isDir = f.isDirectory
                    if (isDir && !Files.isSymbolicLink(f.toPath())) stack.addLast(f)
                    if (matches(c, f, isDir)) {
                        hits++
                        onHit(f)
                        if (hits >= c.maxResults) {
                            onProgress(scanned, hits)
                            return@withContext
                        }
                    }
                    if (scanned % 200 == 0) {
                        onProgress(scanned, hits)
                        currentCoroutineContext().ensureActive()
                    }
                }
            }
            onProgress(scanned, hits)
        }
}
