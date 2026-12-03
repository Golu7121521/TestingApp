package com.gitactionbuild

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

// Pure helpers: no Activity state, so they can be used and tested on their own.

fun fmtSize(n: Long): String = when {
    n < 1024 -> "$n B"
    n < 1024 * 1024 -> (n / 1024).toString() + " KB"
    else -> String.format(java.util.Locale.US, "%.1f MB", n / 1048576.0)
}

fun sz(f: File) = if (f.isDirectory) (f.listFiles()?.size ?: 0).toString() + " items" else fmtSize(f.length())

fun dirSize(f: File): Long = if (!f.exists()) 0L else f.walkTopDown().filter { it.isFile }.map { it.length() }.sum()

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

// ---------- time ----------

fun isoMs(iso: String): Long {
    if (iso.isEmpty()) return 0L
    return try {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
        f.timeZone = java.util.TimeZone.getTimeZone("UTC")
        f.parse(iso)?.time ?: 0L
    } catch (e: Exception) { 0L }
}

fun ago(iso: String, now: Long = System.currentTimeMillis()): String {
    val t = isoMs(iso)
    if (t == 0L) return ""
    val s = (now - t) / 1000
    return when {
        s < 60 -> "just now"
        s < 3600 -> (s / 60).toString() + "m ago"
        s < 86400 -> (s / 3600).toString() + "h ago"
        s < 86400L * 30 -> (s / 86400).toString() + "d ago"
        s < 86400L * 365 -> (s / (86400L * 30)).toString() + "mo ago"
        else -> (s / (86400L * 365)).toString() + "y ago"
    }
}

fun fmtDur(sec: Long): String {
    val s = maxOf(0L, sec)
    return if (s < 60) "${s}s" else if (s < 3600) "${s / 60}m ${(s % 60).toString().padStart(2, '0')}s"
    else "${s / 3600}h ${((s % 3600) / 60).toString().padStart(2, '0')}m"
}

fun firstLine(s: String) = s.lineSequence().firstOrNull()?.trim() ?: ""

// ---------- look ----------

val AVATARS = intArrayOf(0xFF6C5CE7.toInt(), 0xFF3B82F6.toInt(), 0xFF10B981.toInt(), 0xFFF97316.toInt(), 0xFFEC4899.toInt(), 0xFF14B8A6.toInt(), 0xFFEF4444.toInt(), 0xFF8B5CF6.toInt())
fun avatarColor(name: String) = AVATARS[(name.hashCode() and 0x7fffffff) % AVATARS.size]

fun langColor(l: String): Int = when (l) {
    "Kotlin" -> 0xFFA97BFF; "Java" -> 0xFFB07219; "Python" -> 0xFF3572A5; "JavaScript" -> 0xFFF1E05A
    "TypeScript" -> 0xFF3178C6; "HTML" -> 0xFFE34C26; "CSS" -> 0xFF563D7C; "Go" -> 0xFF00ADD8
    "Rust" -> 0xFFDEA584; "C++" -> 0xFFF34B7D; "C" -> 0xFF8A8A8A; "Shell" -> 0xFF89E051
    "Dart" -> 0xFF00B4AB; "Swift" -> 0xFFF05138; "Ruby" -> 0xFF701516; "PHP" -> 0xFF4F5D95
    else -> 0xFF8B93A5
}.toInt()

// ---------- git-like change tracking ----------
// After a clone or a push the app remembers a fingerprint of every file (.gabsnap).
// Anything that differs from that fingerprint is a pending change.

class SnapEntry(val sha: String, val len: Long, val mtime: Long)
class Change(val path: String, val kind: Char) // 'A' added, 'M' modified, 'D' deleted

fun sha1(f: File): String {
    val md = MessageDigest.getInstance("SHA-1")
    f.inputStream().use { i ->
        val b = ByteArray(8192)
        while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

fun entryOf(f: File) = SnapEntry(sha1(f), f.length(), f.lastModified())

fun takeSnap(repo: File): Map<String, SnapEntry> = files(repo).associate { it.relativeTo(repo).path to entryOf(it) }

fun saveSnap(repo: File, s: Map<String, SnapEntry>) {
    File(repo, ".gabsnap").writeText(s.entries.joinToString("\n") { it.value.sha + "\t" + it.value.len + "\t" + it.value.mtime + "\t" + it.key })
}

fun loadSnap(repo: File): Map<String, SnapEntry>? {
    val f = File(repo, ".gabsnap")
    if (!f.exists()) return null
    val m = HashMap<String, SnapEntry>()
    for (ln in f.readLines()) {
        val p = ln.split("\t", limit = 4)
        if (p.size == 4) m[p[3]] = SnapEntry(p[0], p[1].toLongOrNull() ?: -1L, p[2].toLongOrNull() ?: -1L)
    }
    return m
}

// marks one file as pushed (used after a single-file push)
fun markClean(repo: File, f: File) {
    val m = HashMap(loadSnap(repo) ?: takeSnap(repo))
    m[f.relativeTo(repo).path] = entryOf(f)
    saveSnap(repo, m)
}

fun changesOf(repo: File): List<Change> {
    val snap = loadSnap(repo)
    if (snap == null) { saveSnap(repo, takeSnap(repo)); return emptyList() } // repo from an older version: current state is the baseline
    val out = ArrayList<Change>()
    val seen = HashSet<String>()
    for (f in files(repo)) {
        val p = f.relativeTo(repo).path
        seen.add(p)
        val e = snap[p]
        if (e == null) out.add(Change(p, 'A'))
        else if ((e.len != f.length() || e.mtime != f.lastModified()) && e.sha != sha1(f)) out.add(Change(p, 'M'))
    }
    for (p in snap.keys) if (p !in seen) out.add(Change(p, 'D'))
    return out.sortedBy { it.path }
}

fun branchOf(repo: File): String =
    File(repo, ".gab").takeIf { it.exists() }?.readLines()?.getOrNull(1) ?: "main"
