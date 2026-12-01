package com.gitactionbuild

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

fun sz(f: File) = if (f.isDirectory) (f.listFiles()?.size ?: 0).toString() + " items" else if (f.length() < 1024) f.length().toString() + " B" else (f.length() / 1024).toString() + " KB"

fun pbar(p: Int): String {
    val q = p.coerceIn(0, 100)
    val n = q / 10
    return "[" + "#".repeat(n) + "-".repeat(10 - n) + "] " + q + "%"
}

fun bar10(p: Int): String {
    val q = p.coerceIn(0, 100)
    val n = q / 10
    return "[" + "\u2588".repeat(n) + "\u2591".repeat(10 - n) + "] " + q + "%"
}

fun files(repo: File) = repo.walkTopDown().filter { it.isFile && !it.relativeTo(repo).path.let { p -> p.startsWith(".gab") || p.startsWith(".git/") } }.toList()

fun unzip(i: InputStream, out: File) {
    ZipInputStream(i).use { z ->
        var e = z.nextEntry
        while (e != null) {
            val n = e.name.substringAfter('/')
            if (n.isNotEmpty()) {
                val f = File(out, n)
                if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { z.copyTo(it) } }
            }
            e = z.nextEntry
        }
    }
}

fun clean(t: String): String {
    val ansi = Regex("\u001B\\[[0-9;]*m"); val ts = Regex("^\\uFEFF?\\d{4}-\\d\\d-\\d\\dT[\\d:.]+Z ")
    return t.lines().joinToString("\n") { ts.replace(ansi.replace(it, ""), "") }
}

fun formatTimeAgo(iso: String): String {
    return try {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val d = sdf.parse(iso) ?: return ""
        val diff = (System.currentTimeMillis() - d.time) / 1000
        when {
            diff < 60 -> "just now"
            diff < 3600 -> "${diff / 60}m ago"
            diff < 86400 -> "${diff / 3600}h ago"
            diff < 2592000 -> "${diff / 86400}d ago"
            else -> "${diff / 2592000}mo ago"
        }
    } catch (e: Exception) {
        ""
    }
}

fun simpleLineDiff(oldText: String, newText: String): List<Pair<Char, String>> {
    val a = oldText.lines()
    val b = newText.lines()
    val out = ArrayList<Pair<Char, String>>()
    var i = 0
    var j = 0
    while (i < a.size || j < b.size) {
        when {
            i < a.size && j < b.size && a[i] == b[j] -> {
                out.add(' ' to a[i])
                i++; j++
            }
            j < b.size && (i >= a.size || !a.subList(i, minOf(a.size, i + 6)).contains(b[j])) -> {
                out.add('+' to b[j])
                j++
            }
            i < a.size -> {
                out.add('-' to a[i])
                i++
            }
        }
    }
    return out
}
