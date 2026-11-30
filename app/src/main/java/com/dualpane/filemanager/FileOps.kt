package com.dualpane.filemanager

import android.content.Context
import android.os.StatFs
import java.io.*
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class SortMode(val label: String) { NAME("Name"), SIZE("Size"), DATE("Date"), TYPE("Type") }
enum class Kind { DIR, IMAGE, VIDEO, AUDIO, ARCHIVE, APK, TEXT, PDF, OTHER }

object FileOps {
    private val textExt = setOf(
        "txt", "md", "json", "xml", "html", "htm", "css", "js", "ts", "kt", "kts", "java", "py", "sh", "bat", "log",
        "csv", "yml", "yaml", "ini", "conf", "cfg", "properties", "gradle", "c", "h", "cpp", "hpp", "cs", "go", "rs",
        "php", "rb", "lua", "sql", "smali", "toml", "svg", "srt", "lrc", "gitignore", "pro", "rc", "env", "tsx", "jsx"
    )

    fun kind(f: File): Kind {
        if (f.isDirectory) return Kind.DIR
        return when (f.extension.lowercase()) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp" -> Kind.IMAGE
            "mp4", "mkv", "avi", "mov", "webm", "3gp" -> Kind.VIDEO
            "mp3", "wav", "ogg", "flac", "m4a", "aac", "opus" -> Kind.AUDIO
            "zip", "rar", "7z", "tar", "gz", "jar" -> Kind.ARCHIVE
            "apk" -> Kind.APK
            "pdf" -> Kind.PDF
            in textExt -> Kind.TEXT
            else -> Kind.OTHER
        }
    }

    fun list(dir: File, showHidden: Boolean, sort: SortMode, asc: Boolean): List<File> {
        val files = dir.listFiles()?.filter { showHidden || !it.name.startsWith(".") } ?: emptyList()
        val base: Comparator<File> = when (sort) {
            SortMode.NAME -> compareBy<File, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortMode.SIZE -> compareBy<File> { if (it.isFile) it.length() else 0L }
            SortMode.DATE -> compareBy<File> { it.lastModified() }
            SortMode.TYPE -> compareBy<File, String>(String.CASE_INSENSITIVE_ORDER) { it.extension }
        }
        val c = if (asc) base else base.reversed()
        return files.sortedWith(compareByDescending<File> { it.isDirectory }.then(c))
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

    fun sizeOf(f: File): Long = if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun zip(files: List<File>, out: File, tick: (String) -> Unit) {
        val outPath = out.canonicalPath
        ZipOutputStream(BufferedOutputStream(FileOutputStream(out))).use { zos ->
            fun add(f: File, path: String) {
                if (f.canonicalPath == outPath) return
                tick(f.name)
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

    fun unzip(zip: File, dest: File, tick: (String) -> Unit): Int {
        dest.mkdirs()
        val base = dest.canonicalPath
        var count = 0
        ZipInputStream(BufferedInputStream(FileInputStream(zip))).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                tick(e.name)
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

    fun search(root: File, q: String, hidden: Boolean, content: Boolean, tick: (String) -> Unit, limit: Int = 500): List<File> {
        val res = ArrayList<File>()
        root.walkTopDown().onEnter { it == root || hidden || !it.name.startsWith(".") }.forEach {
            if (it == root) return@forEach
            if (!hidden && it.name.startsWith(".")) return@forEach
            tick(it.name)
            val hit = it.name.contains(q, ignoreCase = true) ||
                (content && it.isFile && it.length() < 2_000_000 && isText(it) &&
                    try { it.readText().contains(q, ignoreCase = true) } catch (_: Exception) { false })
            if (hit) {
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

    fun replaceInFiles(root: File, find: String, repl: String, ignoreCase: Boolean, tick: (String) -> Unit): Int {
        var changed = 0
        root.walkTopDown().filter { it.isFile && it.length() < 2_000_000 && isText(it) }.forEach { f ->
            tick(f.name)
            val t = f.readText()
            if (t.contains(find, ignoreCase)) { f.writeText(t.replace(find, repl, ignoreCase)); changed++ }
        }
        return changed
    }

    fun hash(f: File, algo: String): String {
        val md = MessageDigest.getInstance(algo)
        f.inputStream().use { s ->
            val b = ByteArray(65536)
            while (true) { val n = s.read(b); if (n < 0) break; md.update(b, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun describe(files: List<File>, ctx: Context): String {
        val sb = StringBuilder()
        var size = 0L; var fc = 0; var dc = 0
        files.forEach { f ->
            f.walkTopDown().forEach { if (it.isFile) { size += it.length(); fc++ } else if (it != f) dc++ }
        }
        if (files.size == 1) {
            val f = files[0]
            sb.appendLine("Name: ${f.name}")
            sb.appendLine("Path: ${f.parent}")
            sb.appendLine("Type: " + if (f.isDirectory) "Folder" else f.extension.ifEmpty { "File" })
        } else sb.appendLine("Selected: ${files.size} items")
        sb.appendLine("Size: ${formatSize(size)} ($size bytes)")
        if (files.size > 1 || files[0].isDirectory) sb.appendLine("Contains: $fc files, $dc folders")
        if (files.size == 1) {
            val f = files[0]
            sb.appendLine("Modified: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH).format(Date(f.lastModified())))
            sb.appendLine("Permissions: " + (if (f.canRead()) "r" else "-") + (if (f.canWrite()) "w" else "-") + (if (f.canExecute()) "x" else "-"))
            if (kind(f) == Kind.APK) try {
                val pi = ctx.packageManager.getPackageArchiveInfo(f.path, 0)
                if (pi != null) { sb.appendLine("Package: ${pi.packageName}"); sb.appendLine("Version: ${pi.versionName} (${pi.longVersionCode})") }
            } catch (_: Exception) {}
        }
        return sb.toString().trimEnd()
    }

    fun formatSize(b: Long): String {
        if (b < 1024) return "$b B"
        val u = arrayOf("KB", "MB", "GB", "TB")
        var v = b.toDouble(); var i = -1
        while (v >= 1024 && i < u.lastIndex) { v /= 1024; i++ }
        return String.format(Locale.ENGLISH, "%.2f %s", v, u[i])
    }

    fun formatShort(ms: Long): String = SimpleDateFormat("yy-MM-dd HH:mm", Locale.ENGLISH).format(Date(ms))

    private fun g(v: Long) = String.format(Locale.ENGLISH, "%.2fG", v / 1073741824.0)

    fun diskInfo(dir: File): String = try {
        val s = StatFs(dir.path)
        val t = s.totalBytes
        "${g(t - s.availableBytes)}/${g(t)}"
    } catch (e: Exception) { "" }
}
