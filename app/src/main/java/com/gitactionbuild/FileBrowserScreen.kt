package com.gitactionbuild

import android.animation.*
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.*
import android.text.style.ForegroundColorSpan
import android.util.Base64
import android.util.Log
import android.util.TypedValue
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.event.ContentChangeEvent
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.util.regex.RegexBackrefGrammar
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion
import io.github.rosemoe.sora.widget.component.Magnifier
import io.github.rosemoe.sora.widget.subscribeAlways
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlin.math.abs
import android.view.*
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import org.json.*
import java.io.*
import java.net.*
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream
import androidx.core.content.FileProvider
import io.github.rosemoe.sora.event.SelectionChangeEvent

// File browser: folders, file rows (swipe rename/delete), change badges, import, search,
// the Changes review screen and the commit history.

fun MainActivity.browse(repo: File, dir: File) {
    val rel = dir.relativeTo(repo).path
    ui2.edit().putString("buildRepo", repo.name).apply()
    val back = { if (dir != repo) browse(repo, dir.parentFile!!) else repos() }
    val l = page(repo.name, null, depthOf(repo, dir), pull = true,
        sub = branchOf(repo) + (if (rel.isEmpty()) "" else "  /  $rel"), back = back)
    val pl = lastPull
    pl?.onRefresh = { h.postDelayed({ l.removeAllViews(); fillDir(l, repo, dir); pl?.finishRefresh() }, 350L) }
    fillDir(l, repo, dir)
}

private fun extColor(ext: String): Int = when (ext.lowercase()) {
    "kt", "java", "py", "js", "ts", "c", "cpp", "go", "rs", "swift", "dart", "sh", "html", "css" -> 0xFF6C5CE7.toInt()
    "json", "yml", "yaml", "xml", "gradle", "kts", "toml", "properties" -> 0xFFF79009.toInt()
    "md", "txt", "csv" -> 0xFF12B76A.toInt()
    "png", "jpg", "jpeg", "gif", "webp", "svg" -> 0xFFEC4899.toInt()
    else -> 0xFF8B93A5.toInt()
}

// status card, toolbar, parent link and file cards of one folder
fun MainActivity.fillDir(l: LinearLayout, repo: File, dir: File) {
    onBack = { if (dir != repo) browse(repo, dir.parentFile!!) else repos() }
    val ch = changesOf(repo)
    val kinds = ch.associate { it.path to it.kind }

    // status card: pending changes -> review & push
    if (ch.isNotEmpty()) {
        val s = card().apply { background = box(withAlpha(accent, 28), withAlpha(accent, 90), 16) }
        val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tx.addView(tv(ch.size.toString() + (if (ch.size == 1) " change" else " changes") + " not pushed", 15, true))
        tx.addView(tv(ch.count { it.kind == 'M' }.toString() + " modified  \u00B7  " + ch.count { it.kind == 'A' } + " new  \u00B7  " + ch.count { it.kind == 'D' } + " deleted", 12, false, R.color.muted))
        s.addView(tx, lp(0, -2, 1f))
        s.addView(btn("Review & push") { changes(repo) })
        s.setOnClickListener { changes(repo) }
        l.addView(s, lp(-1, -2).apply { bottomMargin = dp(10) })
    } else if (dir == repo) {
        val clean = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        clean.addView(icon(R.drawable.ic_check, 16, col(R.color.ok)), lp(dp(16), dp(16)).apply { rightMargin = dp(8) })
        clean.addView(tv("Working tree clean", 13, true, R.color.ok))
        l.addView(clean, lp(-2, -2).apply { bottomMargin = dp(10); leftMargin = dp(4) })
    }

    l.addView(bar(
        ghost("+ File") { ask("File name", "", "name.txt") {
            if (it.isNotEmpty()) {
                val f = File(dir, it)
                f.parentFile?.mkdirs()
                f.createNewFile()
                edit(repo, f.parentFile!!, f)
            }
        } },
        ghost("+ Folder") { ask("Folder name") {
            if (it.isNotEmpty()) {
                val f = File(dir, it)
                f.mkdirs()
                browse(repo, f)
            }
        } },
        ghost("Import") { pickRepo = repo; pickDir = dir; importFile() },
        ghost("Search") { ask("Search files", "", "name or text") { if (it.isNotEmpty()) search(repo, it) } },
        ghost("Push all") { confirmPushAll(repo) },
        ghost("Commits") { commits(repo) },
        ghost("Builds") { ui2.edit().putString("buildRepo", repo.name).apply(); live++; builds() }
    ), lp(-1, -2).apply { bottomMargin = dp(12) })

    val all = dir.listFiles()?.filter { !it.name.startsWith(".gab") }
        ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()
    if (all.isEmpty()) empty(l, R.drawable.ic_folder, "Empty folder", "Create a file or import something to get started.")

    all.forEach { f ->
        val c = card()
        var rowRef: SwipeRow? = null
        c.setOnClickListener {
            val rr = rowRef
            if (rr != null && rr.open) rr.close()
            else if (f.isDirectory) browse(repo, f)
            else edit(repo, dir, f)
        }
        val rp = f.relativeTo(repo).path
        val tint = if (f.isDirectory) accent else extColor(f.extension)
        val tile = FrameLayout(this).apply { background = box(withAlpha(tint, 36), 0, 12) }
        if (f.isDirectory) tile.addView(icon(R.drawable.ic_folder, 22, tint), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        else tile.addView(tvc(f.extension.uppercase().take(4).ifEmpty { "FILE" }, 11, true, tint),
            FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        c.addView(tile, lp(dp(44), dp(40)).apply { rightMargin = dp(14) })

        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(tv(f.name, 15, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE }, lp(-2, -2))
        val k = kinds[rp]
        if (k != null) head.addView(chip(k.toString(), col(if (k == 'A') R.color.ok else R.color.warn)), lp(-2, -2).apply { leftMargin = dp(8) })
        else if (f.isDirectory && ch.any { it.path.startsWith("$rp/") }) head.addView(dot(col(R.color.warn)), lp(dp(8), dp(8)).apply { leftMargin = dp(8) })
        info.addView(head)
        info.addView(tv(sz(f), 12, false, R.color.muted))
        c.addView(info, lp(0, -2, 1f))
        c.addView(dots { menu(repo, dir, f) })
        val row = SwipeRow(this, c, swipeActions(repo, dir, f) { rowRef?.close() }, dp(150).toFloat())
        rowRef = row
        add(l, row)
    }
}

// revealed when a file row is swiped left: rename and delete
fun MainActivity.swipeActions(repo: File, dir: File, f: File, close: () -> Unit): View {
    val v = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
        setPadding(0, 0, dp(6), 0)
    }
    v.addView(actIcon(R.drawable.ic_edit, "Rename", R.color.p1) { close(); renameFile(repo, dir, f) })
    v.addView(actIcon(R.drawable.ic_delete, "Delete", R.color.bad) { close(); deleteFile(repo, dir, f) })
    return v
}

fun MainActivity.actIcon(iconRes: Int, label: String, colorRes: Int, f: () -> Unit): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = box(if (colorRes == R.color.p1) accent else col(colorRes), 0, 14)
        addView(icon(iconRes, 18, col(R.color.white)), lp(dp(18), dp(18)))
        addView(tv(label, 10, false, R.color.white).apply { gravity = Gravity.CENTER })
        layoutParams = lp(dp(64), -1, 0f, 0).apply { setMargins(dp(3), dp(6), dp(3), dp(6)) }
        setOnClickListener { f() }
    }
}

fun MainActivity.renameFile(repo: File, dir: File, f: File) {
    ask("New name", f.name) { if (it.isNotEmpty()) { f.renameTo(File(dir, it)); browse(repo, dir) } }
}

fun MainActivity.deleteFile(repo: File, dir: File, f: File) {
    dlg("Delete", tv("Delete " + f.name + "? This cannot be undone.", 15, false, R.color.muted), "Delete") {
        f.deleteRecursively(); browse(repo, dir)
    }
}

fun MainActivity.menu(repo: File, dir: File, f: File) {
    menuDlg(f.name, listOf("Rename", "Delete", if (f.isDirectory) "Push this folder" else "Push this file", "Copy path", "Export to device")) { w ->
        when (w) {
            0 -> renameFile(repo, dir, f)
            1 -> deleteFile(repo, dir, f)
            2 -> if (f.isFile) askCommit("Update " + f.relativeTo(repo).path) { m -> pushOne(repo, f, m) } else {
                // folder: push the pending changes (new, modified, deleted) that are inside it
                val pre = f.relativeTo(repo).path + "/"
                val sub = changesOf(repo).filter { it.path.startsWith(pre) }
                if (sub.isEmpty()) toast("No changes in this folder")
                else askCommit("Update " + sub.size + (if (sub.size == 1) " file" else " files") + " in " + f.name) { m -> pushChanges(repo, sub, m) }
            }
            3 -> copyText("path", f.relativeTo(repo).path)
            4 -> bg {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                val nm = if (f.isFile && f.extension.isNotEmpty()) f.nameWithoutExtension + "_" + stamp + "." + f.extension else f.name + "_" + stamp
                val o = File(base, "Exports/" + nm)
                o.parentFile?.mkdirs()
                f.copyRecursively(o, true)
                ui { toast("Exported to " + o.path) }
            }
        }
    }
}

// commit message sheet used by every push
fun MainActivity.askCommit(def: String, go: (String) -> Unit) {
    val e = field("Commit message", def).apply { requestFocus(); selectAll() }
    dlg("Commit message", e, "Push") { go(e.text.toString().trim().ifEmpty { def }) }
}

fun MainActivity.importFile() {
    startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 7)
}

fun MainActivity.search(repo: File, q: String) {
    val back = { browse(repo, repo) }
    val l = page("Search", null, depthOf(repo, repo) + 1, sub = "\u201C$q\u201D in ${repo.name}", back = back)
    onBack = back
    l.addView(tv("Searching...", 14, false, R.color.muted))
    bg {
        val res = ArrayList<Pair<File, String>>()
        for (f in files(repo)) {
            if (f.relativeTo(repo).path.contains(q, true)) res.add(f to "File name match")
            else if (f.length() < 300000) {
                val lines = try { f.readLines() } catch (e: Exception) { emptyList() }
                val ln = lines.indexOfFirst { it.contains(q, true) }
                if (ln >= 0) res.add(f to "Line " + (ln + 1) + ":  " + lines[ln].trim().take(70))
            }
            if (res.size >= 100) break
        }
        ui {
            l.removeAllViews()
            if (res.isEmpty()) empty(l, R.drawable.ic_search, "No results found", "Try a different word.")
            for ((f, why) in res) {
                val c = card().apply { setOnClickListener { edit(repo, f.parentFile!!, f) } }
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                info.addView(tv(f.relativeTo(repo).path, 15, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE })
                info.addView(tv(why, 12, false, R.color.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
                c.addView(info, lp(0, -2, 1f)); add(l, c)
            }
        }
    }
}

// ---------- changes: review, then push only what changed ----------
fun MainActivity.changes(repo: File) {
    val back = { browse(repo, repo) }
    val l = page("Changes", null, depthOf(repo, repo) + 1, sub = repo.name + "  on " + branchOf(repo), back = back)
    onBack = back
    val ch = changesOf(repo)
    if (ch.isEmpty()) {
        empty(l, R.drawable.ic_check, "Nothing to push", "Edit, add or delete files and they will show up here.")
        l.addView(ghost("Push all files") { confirmPushAll(repo) }, lp(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
        return
    }

    val def = "Update " + ch.size + (if (ch.size == 1) " file" else " files")
    val msg = field("Commit message", def)
    l.addView(msg, lp(-1, -2).apply { bottomMargin = dp(10) })
    val row = LinearLayout(this)
    row.addView(btn("Push " + ch.size + (if (ch.size == 1) " change" else " changes")) {
        pushChanges(repo, ch, msg.text.toString().trim().ifEmpty { def })
    })
    row.addView(ghost("Push all", col(R.color.bad)) { confirmPushAll(repo) })
    l.addView(bar(row), lp(-1, -2).apply { bottomMargin = dp(14) })

    for (c in ch) {
        val k = c.kind
        val colr = col(when (k) { 'A' -> R.color.ok; 'D' -> R.color.bad; else -> R.color.warn })
        val cd = card()
        cd.addView(chip(k.toString(), colr), lp(dp(26), -2).apply { rightMargin = dp(12) })
        val name = c.path.substringAfterLast('/')
        val dirPart = c.path.substringBeforeLast('/', "")
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(tv(name, 14, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE })
        if (dirPart.isNotEmpty()) info.addView(tv(dirPart, 11, false, R.color.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.START })
        cd.addView(info, lp(0, -2, 1f))
        if (k != 'D') cd.setOnClickListener { val f = File(repo, c.path); edit(repo, f.parentFile!!, f) }
        else cd.addView(tv("deleted", 11, false, R.color.muted))
        add(l, cd)
    }
}

// ---------- commit history ----------
fun MainActivity.commits(repo: File) {
    val back = { browse(repo, repo) }
    val l = page("Commits", null, depthOf(repo, repo) + 1, sub = repo.name + "  on " + branchOf(repo), back = back)
    onBack = back
    l.addView(tv("Loading...", 14, false, R.color.muted))
    bg {
        val (full, br) = meta(repo)
        val a = JSONArray(api("GET", "/repos/$full/commits?sha=" + Uri.encode(br) + "&per_page=40"))
        ui {
            l.removeAllViews()
            if (a.length() == 0) empty(l, R.drawable.ic_inbox, "No commits", "This branch has no history yet.")
            for (i in 0 until a.length()) {
                val j = a.getJSONObject(i)
                val cm = j.getJSONObject("commit")
                val author = cm.getJSONObject("author")
                val sha = j.getString("sha")
                val c = card().apply { setOnClickListener { copyText("sha", sha) } }
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                info.addView(tv(firstLine(cm.getString("message")), 14, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
                info.addView(tv(author.str("name") + "  \u00B7  " + ago(author.str("date")), 12, false, R.color.muted))
                c.addView(info, lp(0, -2, 1f))
                c.addView(chip(sha.take(7), accent), lp(-2, -2).apply { leftMargin = dp(8) })
                add(l, c)
            }
        }
    }
}

// Push all: every local file replaces what is on GitHub (same as the original app's Push all)
fun MainActivity.confirmPushAll(repo: File) {
    val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    v.addView(tv("All " + files(repo).size + " local files are uploaded and replace the repository on GitHub. Files that exist only on GitHub are deleted.", 14, false, R.color.muted).apply { setPadding(0, 0, 0, dp(12)) })
    val m = field("Commit message", "Push all from Git Action Build")
    v.addView(m)
    dlg("Push all files", v, "Push all") { pushAll(repo, m.text.toString().trim().ifEmpty { "Push all from Git Action Build" }) }
}
