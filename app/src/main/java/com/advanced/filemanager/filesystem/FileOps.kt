package com.advanced.filemanager.filesystem

import com.advanced.filemanager.utils.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.cancellation.CancellationException

enum class ConflictAction { OVERWRITE, SKIP, KEEP_BOTH, CANCEL }
data class ConflictDecision(val action: ConflictAction, val applyToAll: Boolean = false)
typealias ConflictResolver = suspend (File) -> ConflictDecision
typealias ProgressCallback = (done: Long, total: Long, current: String) -> Unit

class FileOpsException(message: String) : IOException(message)

val KeepBothResolver: ConflictResolver = { ConflictDecision(ConflictAction.KEEP_BOTH, true) }
val OverwriteResolver: ConflictResolver = { ConflictDecision(ConflictAction.OVERWRITE, true) }

internal class ConflictState(private val resolver: ConflictResolver) {
    private var sticky: ConflictAction? = null
    suspend fun decide(target: File): ConflictAction {
        sticky?.let { return it }
        val d = resolver(target)
        if (d.applyToAll) sticky = d.action
        return d.action
    }
}

internal class ProgressTracker(val total: Long, private val cb: ProgressCallback) {
    var done = 0L
    private var last = 0L
    fun add(n: Long, name: String) {
        done += n
        report(name, false)
    }
    fun report(name: String, force: Boolean) {
        val now = System.nanoTime()
        if (force || now - last > 80_000_000L) {
            last = now
            cb(done, total, name)
        }
    }
}

object FileOps {
    fun validateName(name: String): String? {
        if (name.isBlank()) return "Name cannot be empty."
        if (name == "." || name == "..") return "This name is not allowed."
        if (name.any { it == '/' || it == '\u0000' }) return "Name cannot contain '/'."
        if (name.toByteArray().size > 255) return "Name is too long."
        return null
    }

    fun createFile(parent: File, name: String): File {
        validateName(name)?.let { throw FileOpsException(it) }
        if (!parent.isDirectory) throw FileOpsException("The destination folder is not available.")
        val target = File(parent, name)
        if (target.exists()) throw FileOpsException("\"$name\" already exists.")
        try {
            if (!target.createNewFile()) throw FileOpsException("Could not create \"$name\".")
        } catch (e: SecurityException) {
            throw FileOpsException("Permission denied: cannot create files here.")
        } catch (e: IOException) {
            throw FileOpsException("Could not create \"$name\": ${e.message}")
        }
        return target
    }

    fun createFolder(parent: File, name: String): File {
        validateName(name)?.let { throw FileOpsException(it) }
        if (!parent.isDirectory) throw FileOpsException("The destination folder is not available.")
        val target = File(parent, name)
        if (target.exists()) throw FileOpsException("\"$name\" already exists.")
        if (!target.mkdir()) throw FileOpsException("Could not create folder \"$name\". Check permissions and free space.")
        return target
    }

    fun rename(file: File, newName: String): File {
        validateName(newName)?.let { throw FileOpsException(it) }
        if (!file.exists()) throw FileOpsException("\"${file.name}\" no longer exists.")
        val parent = file.absoluteFile.parentFile ?: throw FileOpsException("Cannot rename this location.")
        val target = File(parent, newName)
        if (target.exists() && !target.canonicalFile.equals(file.canonicalFile)) {
            throw FileOpsException("\"$newName\" already exists.")
        }
        if (!file.renameTo(target)) throw FileOpsException("Could not rename \"${file.name}\". Check permissions.")
        return target
    }

    fun uniqueFile(dir: File, name: String): File {
        val first = File(dir, name)
        if (!first.exists()) return first
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        return generateSequence(1) { it + 1 }.map { File(dir, "$base ($it)$ext") }.first { !it.exists() }
    }

    fun sizeOf(f: File): Long {
        if (Files.isSymbolicLink(f.toPath())) return 0L
        if (f.isFile) return f.length()
        var s = 0L
        f.listFiles()?.forEach { s += sizeOf(it) }
        return s
    }

    /** Returns (files, folders) contained recursively. */
    fun countChildren(dir: File): Pair<Int, Int> {
        var files = 0
        var folders = 0
        dir.listFiles()?.forEach {
            if (it.isDirectory && !Files.isSymbolicLink(it.toPath())) {
                folders++
                val (f, d) = countChildren(it)
                files += f
                folders += d
            } else files++
        }
        return files to folders
    }

    private fun countEntries(f: File): Long {
        var n = 1L
        if (f.isDirectory && !Files.isSymbolicLink(f.toPath())) f.listFiles()?.forEach { n += countEntries(it) }
        return n
    }

    suspend fun transfer(
        sources: List<File>,
        destDir: File,
        move: Boolean,
        resolver: ConflictResolver,
        onProgress: ProgressCallback
    ) = withContext(Dispatchers.IO) {
        if (!destDir.isDirectory) throw FileOpsException("The destination folder is not available.")
        val total = sources.sumOf { sizeOf(it) }
        if (!move && total > destDir.usableSpace) {
            throw FileOpsException("Not enough storage space (need ${formatSize(total)}, free ${formatSize(destDir.usableSpace)}).")
        }
        val tracker = ProgressTracker(total, onProgress)
        val conflicts = ConflictState(resolver)
        for (s in sources) transferItem(s, destDir, move, tracker, conflicts)
        tracker.report("", true)
    }

    private suspend fun transferItem(src: File, destDir: File, move: Boolean, t: ProgressTracker, c: ConflictState) {
        currentCoroutineContext().ensureActive()
        if (!src.exists()) throw FileOpsException("\"${src.name}\" no longer exists.")
        val srcCanon = src.canonicalFile
        val destCanon = destDir.canonicalFile
        if (src.isDirectory && (destCanon == srcCanon || destCanon.path.startsWith(srcCanon.path + File.separator))) {
            throw FileOpsException("Cannot ${if (move) "move" else "copy"} folder \"${src.name}\" into itself.")
        }
        var target = File(destDir, src.name)
        if (target.exists() && target.canonicalFile == srcCanon) {
            if (move) return
            target = uniqueFile(destDir, src.name)
        } else if (target.exists() && !(src.isDirectory && target.isDirectory)) {
            when (c.decide(target)) {
                ConflictAction.SKIP -> {
                    t.add(sizeOf(src), src.name)
                    return
                }
                ConflictAction.CANCEL -> throw CancellationException("Cancelled by user")
                ConflictAction.KEEP_BOTH -> target = uniqueFile(destDir, src.name)
                ConflictAction.OVERWRITE -> if (src.isDirectory != target.isDirectory) target.deleteRecursively()
            }
        }
        if (move && !target.exists() && src.renameTo(target)) {
            t.add(sizeOf(target), src.name)
            return
        }
        if (src.isDirectory) {
            if (!target.exists() && !target.mkdirs()) throw FileOpsException("Cannot create folder \"${target.name}\".")
            val children = src.listFiles() ?: throw FileOpsException("Cannot read folder \"${src.name}\".")
            for (child in children) transferItem(child, target, move, t, c)
            if (move) src.delete()
        } else {
            copyFile(src, target, t)
            if (move && !src.delete()) throw FileOpsException("Copied \"${src.name}\" but could not remove the original.")
        }
    }

    private suspend fun copyFile(src: File, target: File, t: ProgressTracker) {
        val tmp = File(target.absoluteFile.parentFile, target.name + ".part")
        try {
            src.inputStream().use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        t.add(n.toLong(), src.name)
                        currentCoroutineContext().ensureActive()
                    }
                }
            }
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            target.setLastModified(src.lastModified())
        } catch (e: Throwable) {
            tmp.delete()
            if (e is IOException && e !is FileOpsException) throw FileOpsException("Could not copy \"${src.name}\": ${e.message}")
            throw e
        }
    }

    suspend fun delete(files: List<File>, onProgress: ProgressCallback) = withContext(Dispatchers.IO) {
        val total = files.sumOf { countEntries(it) }
        val t = ProgressTracker(total, onProgress)
        for (f in files) deleteRec(f, t)
        t.report("", true)
    }

    private suspend fun deleteRec(f: File, t: ProgressTracker) {
        currentCoroutineContext().ensureActive()
        if (f.isDirectory && !Files.isSymbolicLink(f.toPath())) {
            f.listFiles()?.forEach { deleteRec(it, t) }
        }
        if (!f.delete() && f.exists()) throw FileOpsException("Could not delete \"${f.name}\". Check permissions.")
        t.add(1, f.name)
    }
}
