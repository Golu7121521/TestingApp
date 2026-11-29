package com.dualpane.filemanager

import java.io.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class SortMode(val label: String) { NAME("name"), SIZE("size"), DATE("date") }

object FileOps {
    fun list(dir: File, showHidden: Boolean, sort: SortMode): List<File> {
        val files = dir.listFiles()?.filter { showHidden || !it.name.startsWith(".") } ?: emptyList()
        val cmp: Comparator<File> = when (sort) {
            SortMode.NAME -> compareBy<File, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortMode.SIZE -> compareByDescending<File> { if (it.isFile) it.length() else -1L }
            SortMode.DATE -> compareByDescending<File> { it.lastModified() }
        }
        return files.sortedWith(compareByDescending<File> { it.isDirectory }.then(cmp))
    }

    fun isInside(child: File, parent: File): Boolean {
        val c = child.canonicalPath
        val p = parent.canonicalPath
        return c == p || c.startsWith(p + File.separator)
    }

    fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (f.exists()) { f = File(dir, "$base ($i)$ext"); i++ }
        return f
    }

    fun copy(src: File, dstDir: File): File {
        require(!(src.isDirectory && isInside(dstDir, src))) { "Cannot copy a folder into itself" }
        val target = uniqueFile(dstDir, src.name)
        if (src.isDirectory) src.copyRecursively(target, overwrite = false) else src.copyTo(target)
        return target
    }

    fun move(src: File, dstDir: File): File {
        require(!(src.isDirectory && isInside(dstDir, src))) { "Cannot move a folder into itself" }
        if (src.parentFile?.canonicalPath == dstDir.canonicalPath) return src
        val target = uniqueFile(dstDir, src.name)
        if (!src.renameTo(target)) {
            if (src.isDirectory) src.copyRecursively(target, overwrite = false) else src.copyTo(target)
            src.deleteRecursively()
        }
        return target
    }

    fun zip(files: List<File>, out: File) {
        val outPath = out.canonicalPath
        ZipOutputStream(BufferedOutputStream(FileOutputStream(out))).use { zos ->
            fun add(f: File, path: String) {
                if (f.canonicalPath == outPath) return
                if (f.isDirectory) {
                    val kids = f.listFiles().orEmpty()
                    if (kids.isEmpty()) { zos.putNextEntry(ZipEntry("$path/")); zos.closeEntry() }
                    kids.forEach { add(it, "$path/${it.name}") }
                } else {
                    zos.putNextEntry(ZipEntry(path))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            files.forEach { add(it, it.name) }
        }
    }

    fun unzip(zip: File, dest: File): Int {
        dest.mkdirs()
        val base = dest.canonicalPath
        var count = 0
        ZipInputStream(BufferedInputStream(FileInputStream(zip))).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                val out = File(dest, e.name)
                if (!out.canonicalPath.startsWith(base + File.separator)) throw SecurityException("Blocked unsafe zip entry")
                if (e.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it) }
                    count++
                }
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        return count
    }

    fun search(root: File, q: String, hidden: Boolean, limit: Int = 500): List<File> {
        val res = ArrayList<File>()
        root.walkTopDown().onEnter { it == root || hidden || !it.name.startsWith(".") }.forEach {
            if (it != root && (hidden || !it.name.startsWith(".")) && it.name.contains(q, ignoreCase = true)) {
                res.add(it)
                if (res.size >= limit) return res
            }
        }
        return res
    }

    fun isText(f: File): Boolean {
        if (!f.isFile) return false
        return try {
            f.inputStream().use { s ->
                val b = ByteArray(1024)
                val n = s.read(b)
                (0 until maxOf(n, 0)).none { b[it] == 0.toByte() }
            }
        } catch (_: Exception) { false }
    }

    fun replaceInFiles(root: File, find: String, repl: String, ignoreCase: Boolean): Int {
        var changed = 0
        root.walkTopDown().filter { it.isFile && it.length() < 2_000_000 && isText(it) }.forEach { f ->
            val t = f.readText()
            if (t.contains(find, ignoreCase)) { f.writeText(t.replace(find, repl, ignoreCase)); changed++ }
        }
        return changed
    }

    fun formatSize(b: Long): String {
        if (b < 1024) return "$b B"
        val u = arrayOf("KB", "MB", "GB", "TB")
        var v = b.toDouble(); var i = -1
        while (v >= 1024 && i < u.lastIndex) { v /= 1024; i++ }
        return String.format(Locale.ENGLISH, "%.1f %s", v, u[i])
    }

    fun formatDate(ms: Long): String = SimpleDateFormat("dd MMM yy, HH:mm", Locale.ENGLISH).format(Date(ms))
}
