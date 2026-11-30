package com.advanced.filemanager.filesystem

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.advanced.filemanager.utils.mimeTypeOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/** Copies files into a folder chosen with the Storage Access Framework. Never overwrites. */
object SafExport {
    suspend fun copyToTree(context: Context, treeUri: Uri, files: List<File>, onProgress: ProgressCallback) =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: throw FileOpsException("The selected folder is not accessible.")
            if (!root.canWrite()) throw FileOpsException("No write access to the selected folder.")
            val t = ProgressTracker(files.sumOf { FileOps.sizeOf(it) }, onProgress)
            for (f in files) copyInto(context, root, f, t)
            t.report("", true)
        }

    private suspend fun copyInto(ctx: Context, parent: DocumentFile, f: File, t: ProgressTracker) {
        currentCoroutineContext().ensureActive()
        if (f.isDirectory) {
            val dir = parent.findFile(f.name)?.takeIf { it.isDirectory }
                ?: parent.createDirectory(f.name)
                ?: throw FileOpsException("Cannot create folder \"${f.name}\".")
            f.listFiles()?.forEach { copyInto(ctx, dir, it, t) }
        } else {
            var name = f.name
            var i = 1
            while (parent.findFile(name) != null) {
                val dot = f.name.lastIndexOf('.')
                name = if (dot > 0) "${f.name.substring(0, dot)} ($i)${f.name.substring(dot)}" else "${f.name} ($i)"
                i++
            }
            val doc = parent.createFile(mimeTypeOf(f.name), name)
                ?: throw FileOpsException("Cannot create \"$name\".")
            val out = ctx.contentResolver.openOutputStream(doc.uri)
                ?: throw FileOpsException("Cannot write \"$name\".")
            out.use { o ->
                f.inputStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        t.add(n.toLong(), f.name)
                        currentCoroutineContext().ensureActive()
                    }
                }
            }
        }
    }
}
