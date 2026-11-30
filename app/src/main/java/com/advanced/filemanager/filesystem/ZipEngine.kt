package com.advanced.filemanager.filesystem

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.coroutines.cancellation.CancellationException

data class ZipEntryInfo(val name: String, val isDirectory: Boolean, val size: Long, val compressedSize: Long, val modified: Long)
data class ExtractResult(val extracted: Int, val skipped: Int, val blocked: Int)

object ZipEngine {
    private const val CORRUPT = "The archive is corrupted or is not a valid ZIP file."
    private const val ENCRYPTED = "This archive is password protected. Password-protected ZIP files are not supported."

    private fun translate(e: Exception): FileOpsException = when {
        e is FileOpsException -> e
        e is ZipException && (e.message ?: "").contains("encrypted", true) -> FileOpsException(ENCRYPTED)
        e is ZipException -> FileOpsException(CORRUPT)
        else -> FileOpsException("Archive error: ${e.message}")
    }

    fun list(zip: File): List<ZipEntryInfo> {
        try {
            ZipFile(zip).use { zf ->
                return zf.entries().asSequence().map {
                    ZipEntryInfo(it.name, it.isDirectory, it.size, it.compressedSize, it.time)
                }.toList()
            }
        } catch (e: Exception) {
            throw translate(e)
        }
    }

    suspend fun create(sources: List<File>, dest: File, onProgress: ProgressCallback) = withContext(Dispatchers.IO) {
        if (dest.exists()) throw FileOpsException("An archive named \"${dest.name}\" already exists.")
        val total = sources.sumOf { FileOps.sizeOf(it) }
        val tracker = ProgressTracker(total, onProgress)
        val tmp = File(dest.absoluteFile.parentFile, dest.name + ".part")
        try {
            ZipOutputStream(BufferedOutputStream(tmp.outputStream())).use { zos ->
                for (s in sources) addEntry(zos, s, s.name, tracker, tmp.canonicalFile)
            }
            Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
            tracker.report("", true)
        } catch (e: Throwable) {
            tmp.delete()
            if (e is IOException && e !is FileOpsException) throw FileOpsException("Could not create archive: ${e.message}")
            throw e
        }
    }

    private suspend fun addEntry(zos: ZipOutputStream, f: File, name: String, t: ProgressTracker, skip: File) {
        currentCoroutineContext().ensureActive()
        if (f.canonicalFile == skip || Files.isSymbolicLink(f.toPath())) return
        if (f.isDirectory) {
            val e = ZipEntry("$name/")
            e.time = f.lastModified()
            zos.putNextEntry(e)
            zos.closeEntry()
            f.listFiles()?.forEach { addEntry(zos, it, "$name/${it.name}", t, skip) }
        } else {
            val e = ZipEntry(name)
            e.time = f.lastModified()
            zos.putNextEntry(e)
            f.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    zos.write(buf, 0, n)
                    t.add(n.toLong(), f.name)
                    currentCoroutineContext().ensureActive()
                }
            }
            zos.closeEntry()
        }
    }

    suspend fun extract(
        zip: File,
        destDir: File,
        selected: Set<String>?,
        resolver: ConflictResolver,
        onProgress: ProgressCallback
    ): ExtractResult = withContext(Dispatchers.IO) {
        destDir.mkdirs()
        if (!destDir.isDirectory) throw FileOpsException("The destination folder is not available.")
        val destCanon = destDir.canonicalFile
        val conflicts = ConflictState(resolver)
        var extracted = 0
        var skipped = 0
        var blocked = 0
        try {
            ZipFile(zip).use { zf ->
                val chosen = zf.entries().asSequence().filter { e ->
                    selected == null || selected.any { s -> e.name == s || (s.endsWith("/") && e.name.startsWith(s)) }
                }.toList()
                val total = chosen.sumOf { maxOf(it.size, 0L) }
                val tracker = ProgressTracker(total, onProgress)
                for (e in chosen) {
                    currentCoroutineContext().ensureActive()
                    if (e.name.contains('\u0000')) {
                        blocked++
                        continue
                    }
                    var target = File(destCanon, e.name).canonicalFile
                    val inside = target.path == destCanon.path || target.path.startsWith(destCanon.path + File.separator)
                    if (!inside) {
                        blocked++
                        continue
                    }
                    if (e.isDirectory) {
                        target.mkdirs()
                        continue
                    }
                    val parent = target.parentFile
                    if (parent != null && !parent.exists()) parent.mkdirs()
                    if (parent != null && !parent.isDirectory) {
                        blocked++
                        continue
                    }
                    if (target.exists()) {
                        when (conflicts.decide(target)) {
                            ConflictAction.SKIP -> {
                                skipped++
                                tracker.add(maxOf(e.size, 0L), e.name)
                                continue
                            }
                            ConflictAction.CANCEL -> throw CancellationException("Cancelled by user")
                            ConflictAction.KEEP_BOTH -> target = FileOps.uniqueFile(target.parentFile!!, target.name)
                            ConflictAction.OVERWRITE -> if (target.isDirectory) {
                                blocked++
                                continue
                            }
                        }
                    }
                    val tmp = File(target.parentFile, target.name + ".part")
                    try {
                        zf.getInputStream(e).use { input ->
                            tmp.outputStream().use { out ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    out.write(buf, 0, n)
                                    tracker.add(n.toLong(), e.name)
                                    currentCoroutineContext().ensureActive()
                                }
                            }
                        }
                        Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                        if (e.time > 0) target.setLastModified(e.time)
                        extracted++
                    } catch (ex: Throwable) {
                        tmp.delete()
                        throw ex
                    }
                }
                tracker.report("", true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw translate(e)
        }
        ExtractResult(extracted, skipped, blocked)
    }
}
