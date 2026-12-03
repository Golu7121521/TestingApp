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

// Push flows (step list), build run screen, builds tab, APK download and install.

// log box is always dark, in both themes
private val LOG_BG = Color.parseColor("#0D1117")
private val LOG_TXT = Color.parseColor("#C9D1D9")
private val LOG_ERR = Color.parseColor("#FF7B72")
private val LOG_WARN = Color.parseColor("#E3B341")
private val LOG_GRP = Color.parseColor("#79C0FF")
private val LOG_CMD = Color.parseColor("#D2A8FF")
private val LOG_OK = Color.parseColor("#56D364")

// colorize raw CI log lines by meaning
fun colorLog(t: String): CharSequence {
    val sb = SpannableStringBuilder()
    for (ln in t.lines()) {
        val c = when {
            ln.startsWith("e: ") || ln.contains("##[error]") || ln.contains("FAILED") || ln.contains("FAILURE") || ln.contains("Exception") -> LOG_ERR
            ln.startsWith("w: ") || ln.contains("##[warning]") || ln.contains("warning", true) -> LOG_WARN
            ln.contains("##[group]") || ln.contains("##[endgroup]") -> LOG_GRP
            ln.startsWith("> Task") -> LOG_GRP
            ln.contains("[command]") -> LOG_CMD
            ln.contains("BUILD SUCCESSFUL") || ln.contains("successfully", true) -> LOG_OK
            else -> LOG_TXT
        }
        val s = sb.length; sb.append(ln).append('\n')
        sb.setSpan(ForegroundColorSpan(c), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return sb
}

fun MainActivity.logBox(text: String) = mono("", 10.5f, LOG_TXT).apply {
    setTextIsSelectable(true)
    this.text = colorLog(text)
    background = box(LOG_BG, 0, 10)
    setPadding(dp(10), dp(8), dp(10), dp(8)); setHorizontallyScrolling(true)
}

// ---------- push step list ----------
fun MainActivity.stepsPage(title: String, sub: String, repo: File): LinearLayout {
    val back = { live++; browse(repo, repo) }
    val l = page(title, null, 99, sub = sub, back = back)
    onBack = back
    return l
}

// add a running step (safe to call from a background thread)
fun MainActivity.sstep(l: LinearLayout, text: String): LinearLayout {
    var row: LinearLayout? = null
    val latch = java.util.concurrent.CountDownLatch(1)
    ui {
        val g = icon(R.drawable.ic_dot, 18, col(R.color.warn))
        g.tag = pulse(g, 900L, 0.25f)
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(8), dp(4), dp(8)) }
        r.addView(g, lp(dp(18), dp(18)).apply { rightMargin = dp(10); leftMargin = dp(2) })
        r.addView(tv(text, 14, false, R.color.fg).apply { setTextIsSelectable(true) }, lp(0, -2, 1f))
        l.addView(r)
        row = r
        latch.countDown()
    }
    latch.await()
    return row!!
}

fun MainActivity.sset(row: LinearLayout, text: String) = ui { (row.getChildAt(1) as TextView).text = text }

fun MainActivity.sdone(row: LinearLayout, ok: Boolean, text: String? = null) = ui {
    val g = row.getChildAt(0) as ImageView
    (g.tag as? ObjectAnimator)?.cancel()
    g.alpha = 1f
    g.setImageResource(if (ok) R.drawable.ic_check else R.drawable.ic_close)
    g.setColorFilter(col(if (ok) R.color.ok else R.color.bad))
    g.scaleX = 0f; g.scaleY = 0f
    g.animate().scaleX(1f).scaleY(1f).setDuration(350).setInterpolator(OvershootInterpolator(2.4f)).start()
    if (text != null) (row.getChildAt(1) as TextView).text = text
}

fun MainActivity.sfail(l: LinearLayout, repo: File, msg: String) = ui {
    l.addView(mono(msg, 11f, LOG_ERR).apply {
        setTextIsSelectable(true); background = box(LOG_BG, 0, 12); setPadding(dp(12), dp(10), dp(12), dp(10))
    }, lp(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(10) })
    val row = LinearLayout(this)
    row.addView(ghost("Copy error", col(R.color.bad)) { copyText("error", msg) })
    row.addView(ghost("Back") { live++; browse(repo, repo) })
    l.addView(row)
    val p = l.parent as? View
    shake(p ?: l)
    buzz(180)
}

private fun b64(f: File): String = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)

// one file through the contents API
fun MainActivity.pushOne(repo: File, f: File, msg: String) {
    val my = ++live
    val rel = f.relativeTo(repo).path
    val l = stepsPage("Pushing", rel, repo)
    bg {
        var cur: LinearLayout? = null
        try {
            cur = sstep(l, "Resolving repository")
            val (full, br) = meta(repo)
            val p = Uri.encode(rel, "/")
            sdone(cur, true, "$full  on $br")
            cur = sstep(l, "Checking $rel on GitHub")
            val sha = try { JSONObject(api("GET", "/repos/$full/contents/$p?ref=" + Uri.encode(br))).getString("sha") } catch (e: Exception) { null }
            sdone(cur, true, if (sha != null) "Exists remotely, will update" else "New file, will create")
            cur = sstep(l, "Uploading")
            val j = JSONObject().put("message", msg).put("branch", br).put("content", b64(f))
            if (sha != null) j.put("sha", sha)
            val c = JSONObject(api("PUT", "/repos/$full/contents/$p", j.toString())).getJSONObject("commit").getString("sha")
            sdone(cur, true, "Commit " + c.take(7))
            markClean(repo, f)
            if (my != live) return@bg
            waitForRun(full, c, repo, l, my)
        } catch (e: Exception) {
            cur?.let { sdone(it, false) }
            if (my == live) sfail(l, repo, e.message ?: "Unknown error")
        }
    }
}

// only the changed files, as one commit on top of the current HEAD (deletes included)
fun MainActivity.pushChanges(repo: File, ch: List<Change>, msg: String) {
    val my = ++live
    val l = stepsPage("Pushing", ch.size.toString() + (if (ch.size == 1) " change" else " changes"), repo)
    bg {
        var cur: LinearLayout? = null
        try {
            cur = sstep(l, "Resolving repository")
            val (full, br) = meta(repo)
            val ref = "/repos/$full/git/refs/heads/" + Uri.encode(br, "/")
            sdone(cur, true, "$full  on $br")
            cur = sstep(l, "Reading remote HEAD")
            val head = JSONObject(api("GET", "/repos/$full/git/ref/heads/" + Uri.encode(br, "/"))).getJSONObject("object").getString("sha")
            val baseTree = JSONObject(api("GET", "/repos/$full/git/commits/$head")).getJSONObject("tree").getString("sha")
            sdone(cur, true, "HEAD " + head.take(7))
            val up = sstep(l, "Uploading changes (0/" + ch.size + ")")
            cur = up
            val tree = JSONArray()
            for ((n, x) in ch.withIndex()) {
                if (my != live) return@bg
                val entry = JSONObject().put("path", x.path).put("mode", "100644").put("type", "blob")
                if (x.kind == 'D') {
                    entry.put("sha", JSONObject.NULL)
                } else {
                    val b = JSONObject(api("POST", "/repos/$full/git/blobs", JSONObject()
                        .put("content", b64(File(repo, x.path))).put("encoding", "base64").toString())).getString("sha")
                    entry.put("sha", b)
                }
                tree.put(entry)
                sset(up, "Uploading changes (" + (n + 1) + "/" + ch.size + ")")
            }
            sdone(up, true, "Uploaded " + ch.size + (if (ch.size == 1) " change" else " changes"))
            cur = sstep(l, "Creating commit")
            val t = JSONObject(api("POST", "/repos/$full/git/trees", JSONObject().put("base_tree", baseTree).put("tree", tree).toString())).getString("sha")
            val c = JSONObject(api("POST", "/repos/$full/git/commits", JSONObject().put("message", msg)
                .put("tree", t).put("parents", JSONArray().put(head)).toString())).getString("sha")
            sdone(cur, true, "Commit " + c.take(7))
            cur = sstep(l, "Updating $br")
            api("PATCH", ref, JSONObject().put("sha", c).toString())
            sdone(cur, true, "Pushed")
            saveSnap(repo, takeSnap(repo))
            if (my != live) return@bg
            waitForRun(full, c, repo, l, my)
        } catch (e: Exception) {
            cur?.let { sdone(it, false) }
            val m = e.message ?: "Unknown error"
            val hint = if (m.contains("422") || m.contains("fast forward", true)) "\n\nThe branch changed on GitHub. Pull is not supported yet: use Force push all if you want this device to win." else ""
            if (my == live) sfail(l, repo, m + hint)
        }
    }
}

// replaces everything on GitHub with the local files (force)
fun MainActivity.pushAll(repo: File, msg: String) {
    val my = ++live
    val l = stepsPage("Force push", "replaces everything on GitHub", repo)
    bg {
        var cur: LinearLayout? = null
        try {
            cur = sstep(l, "Resolving repository")
            val (full, br) = meta(repo)
            sdone(cur, true, "$full  on $br")
            cur = sstep(l, "Reading remote HEAD")
            val head = JSONObject(api("GET", "/repos/$full/git/ref/heads/" + Uri.encode(br, "/"))).getJSONObject("object").getString("sha")
            sdone(cur, true, "HEAD " + head.take(7))
            val all = files(repo)
            val up = sstep(l, "Uploading files (0/" + all.size + ")")
            cur = up
            val tree = JSONArray()
            for ((n, f) in all.withIndex()) {
                if (my != live) return@bg
                val rel = f.relativeTo(repo).path
                val b = JSONObject(api("POST", "/repos/$full/git/blobs", JSONObject()
                    .put("content", b64(f)).put("encoding", "base64").toString())).getString("sha")
                tree.put(JSONObject().put("path", rel).put("mode", "100644").put("type", "blob").put("sha", b))
                sset(up, "Uploading files (" + (n + 1) + "/" + all.size + ")")
            }
            sdone(up, true, "Uploaded " + all.size + " files")
            cur = sstep(l, "Creating commit")
            val t = JSONObject(api("POST", "/repos/$full/git/trees", JSONObject().put("tree", tree).toString())).getString("sha")
            val c = JSONObject(api("POST", "/repos/$full/git/commits", JSONObject().put("message", msg)
                .put("tree", t).put("parents", JSONArray().put(head)).toString())).getString("sha")
            sdone(cur, true, "Commit " + c.take(7))
            cur = sstep(l, "Updating $br")
            api("PATCH", "/repos/$full/git/refs/heads/" + Uri.encode(br, "/"), JSONObject().put("sha", c).put("force", true).toString())
            sdone(cur, true, "Ref updated")
            saveSnap(repo, takeSnap(repo))
            if (my != live) return@bg
            waitForRun(full, c, repo, l, my)
        } catch (e: Exception) {
            cur?.let { sdone(it, false) }
            if (my == live) sfail(l, repo, e.message ?: "Unknown error")
        }
    }
}

// finds the workflow run that the push started, then opens its live screen
fun MainActivity.waitForRun(full: String, sha: String, repo: File, l: LinearLayout, my: Int) {
    val row = sstep(l, "Waiting for the workflow run to start")
    for (i in 0 until 40) {
        if (my != live || isDestroyed) return
        Thread.sleep(2500)
        val rs = try { JSONObject(api("GET", "/repos/$full/actions/runs?head_sha=$sha")).getJSONArray("workflow_runs") } catch (e: Exception) { continue }
        if (rs.length() > 0) {
            val id = rs.getJSONObject(0).getLong("id")
            sdone(row, true, "Run found")
            ui { if (my == live) runScreen(full, id, true) { browse(repo, repo) } }
            return
        }
    }
    sdone(row, false, "No workflow run started for this commit")
    ui {
        if (my == live) l.addView(ghost("Back to files") { live++; browse(repo, repo) }, lp(-2, -2).apply { topMargin = dp(8) })
    }
}

// ---------- run screen: header, progress, jobs, steps, logs, actions ----------
fun MainActivity.runScreen(full: String, runId: Long, expectLive: Boolean = false, backTo: () -> Unit) {
    val my = ++live
    val back = { live++; backTo() }
    val l = page("Build", null, 99, sub = full, back = back)
    onBack = back
    l.addView(tv("Loading run...", 14, false, R.color.muted))
    val sv = l.parent as? ScrollView

    var lastR: JSONObject? = null
    var lastJ = JSONArray()
    var art = 0                               // 0 none, 1 downloading, 2 saved, 3 failed
    val toggled = HashMap<Long, Boolean>()    // jobs the user opened or closed by hand
    val pill = ProgressPill(this, col(R.color.warn), col(R.color.stroke))
    var drawFn: () -> Unit = {}

    fun act(path: String) {
        bg {
            http("POST", "/repos/$full/actions/runs/$runId/$path", "")
            Thread.sleep(2500)
            ui { if (my == live) runScreen(full, runId, true, backTo) }
        }
    }

    fun dlBlocking(r: JSONObject) {
        art = 1
        ui { if (my == live) drawFn() }
        try { download(full, r); art = 2 } catch (e: Exception) { art = 3 }
        ui { if (my == live) drawFn() }
    }

    fun draw() {
        val r = lastR ?: return
        val y = sv?.scrollY ?: 0
        (pill.parent as? ViewGroup)?.removeView(pill)
        l.removeAllViews()
        val status = r.str("status")
        val st = stateOf(status, r.str("conclusion"))
        val done = status == "completed"
        val js = lastJ

        // header card
        val hc = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = box(col(R.color.card), col(R.color.stroke), 20)
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }
        val chips = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val sc = chip(stateLabel(st), stateColor(st))
        if (st == "running") pulse(sc, 1000L, 0.45f)
        chips.addView(sc)
        chips.addView(chip(r.str("head_branch"), accent), lp(-2, -2).apply { leftMargin = dp(8) })
        chips.addView(tv("#" + r.optInt("run_number"), 12, false, R.color.muted).apply { setPadding(dp(8), 0, 0, 0) })
        hc.addView(chips)
        val title = r.str("display_title").ifEmpty { firstLine(r.optJSONObject("head_commit")?.str("message") ?: "") }.ifEmpty { r.str("name") }
        hc.addView(tv(title, 17, true).apply { setPadding(0, dp(10), 0, dp(2)) })
        hc.addView(tv(r.str("name") + "  \u00B7  " + ago(r.str("run_started_at")), 12, false, R.color.muted))

        var total = 0; var doneSteps = 0
        for (k in 0 until js.length()) {
            val sa = js.getJSONObject(k).optJSONArray("steps") ?: continue
            total += sa.length()
            for (q in 0 until sa.length()) if (sa.getJSONObject(q).getString("status") == "completed") doneSteps++
        }
        val pct = if (done) 100 else minOf(99, if (total == 0) 0 else doneSteps * 100 / total)
        pill.fill = stateColor(st)
        pill.set(pct)
        hc.addView(pill, lp(-1, dp(8)).apply { topMargin = dp(14) })
        val t0 = isoMs(r.str("run_started_at"))
        val t1 = if (done) isoMs(r.str("updated_at")) else System.currentTimeMillis()
        hc.addView(tv("$doneSteps/$total steps  \u00B7  " + (if (t0 > 0) fmtDur((t1 - t0) / 1000) else "-"), 12, false, R.color.muted).apply { setPadding(0, dp(8), 0, 0) })
        l.addView(hc, lp(-1, -2))

        // jobs
        for (k in 0 until js.length()) {
            val j = js.getJSONObject(k)
            val id = j.getLong("id")
            val js1 = stateOf(j.str("status"), j.str("conclusion"))
            val steps = j.optJSONArray("steps") ?: JSONArray()
            val expanded = toggled[id] ?: (js1 == "running" || js1 == "failure")
            val jc = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = box(col(R.color.card), col(R.color.stroke), 16)
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            val g = stateView(js1, 18)
            if (js1 == "running") pulse(g, 1000L, 0.25f)
            head.addView(g, lp(dp(18), dp(18)).apply { rightMargin = dp(10) })
            head.addView(tv(j.getString("name"), 15, true), lp(0, -2, 1f))
            val a0 = isoMs(j.str("started_at"))
            val a1 = if (j.str("completed_at").isEmpty()) System.currentTimeMillis() else isoMs(j.str("completed_at"))
            if (a0 > 0) head.addView(tv(fmtDur((a1 - a0) / 1000), 12, false, R.color.muted))
            head.addView(icon(if (expanded) R.drawable.ic_down else R.drawable.ic_right, 20, col(R.color.muted)), lp(dp(20), dp(20)).apply { leftMargin = dp(8) })
            head.setOnClickListener { toggled[id] = !expanded; drawFn() }
            jc.addView(head)

            if (expanded) {
                for (q in 0 until steps.length()) {
                    val s = steps.getJSONObject(q)
                    val ss = stateOf(s.str("status"), s.str("conclusion"))
                    val sr = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(5), 0, dp(5)) }
                    val sg = stateView(ss, 14)
                    if (ss == "running") pulse(sg, 1000L, 0.25f)
                    sr.addView(sg, lp(dp(14), dp(14)).apply { leftMargin = dp(2); rightMargin = dp(12) })
                    val nc = when (ss) { "failure" -> R.color.bad; "skipped", "queued" -> R.color.muted; else -> R.color.fg }
                    sr.addView(tv(s.getString("name"), 13, false, nc), lp(0, -2, 1f))
                    val b0 = isoMs(s.str("started_at")); val b1 = isoMs(s.str("completed_at"))
                    if (b0 > 0 && b1 >= b0) sr.addView(tv(fmtDur((b1 - b0) / 1000), 11, false, R.color.muted))
                    jc.addView(sr, lp(-1, -2).apply { leftMargin = dp(0) })
                }
                val lg = logMap[id] ?: ""
                if (lg.isNotEmpty() && (js1 == "running" || js1 == "failure")) {
                    jc.addView(logBox(lg), lp(-1, -2).apply { topMargin = dp(8) })
                }
            }
            if (js1 == "failure") {
                val jn = j.getString("name")
                jc.addView(ghost("Copy full log", col(R.color.bad)) {
                    val cached = fullLog[id]
                    if (cached != null) copyText("job $jn", "### job: $jn (failed)\n$cached")
                    else {
                        toast("Fetching logs...")
                        bg {
                            val cl = clean(String(http("GET", "/repos/$full/actions/jobs/$id/logs").inputStream.readBytes()))
                            fullLog[id] = cl
                            ui { copyText("job $jn", "### job: $jn (failed)\n$cl") }
                        }
                    }
                }, lp(-2, -2).apply { topMargin = dp(8) })
            }
            l.addView(jc, lp(-1, -2).apply { topMargin = dp(10) })
        }

        // apk
        if (done && st == "success") {
            val ac = card()
            val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            tx.addView(tv("APK", 15, true))
            tx.addView(tv(when (art) {
                1 -> "Downloading from release..."
                2 -> "Saved: " + File(lastDownloadedPath).name
                3 -> "Download failed. Is there a release for this run?"
                else -> "Download the APK from this build's release"
            }, 12, false, if (art == 3) R.color.bad else R.color.muted))
            ac.addView(tx, lp(0, -2, 1f))
            when (art) {
                1 -> ac.addView(tv("\u2026", 18, true, R.color.muted))
                2 -> ac.addView(btn("Install") { installApk(lastDownloadedPath) })
                else -> ac.addView(ghost(if (art == 3) "Retry" else "Download") { bg { dlBlocking(r) } })
            }
            l.addView(ac, lp(-1, -2).apply { topMargin = dp(10) })
        }

        // actions
        val acts = LinearLayout(this)
        if (!done) acts.addView(ghost("Cancel run", col(R.color.bad)) { act("cancel") })
        else {
            acts.addView(ghost("Re-run") { act("rerun") })
            if (st == "failure") acts.addView(ghost("Re-run failed jobs") { act("rerun-failed-jobs") })
        }
        acts.addView(ghost("Open on GitHub") { openUrl(r.getString("html_url")) })
        l.addView(bar(acts), lp(-1, -2).apply { topMargin = dp(14) })

        sv?.post { sv.scrollTo(0, y) }
    }
    drawFn = { draw() }

    bg {
        var wasLive = expectLive
        var waits = 0
        var notified = false
        for (i in 0 until 1200) {
            if (my != live || isDestroyed) return@bg
            val r = try { JSONObject(api("GET", "/repos/$full/actions/runs/$runId")) }
                catch (e: Exception) { if (i == 0) throw e else { Thread.sleep(4000); continue } }
            val jobs = try { JSONObject(api("GET", "/repos/$full/actions/runs/$runId/jobs?per_page=50")).getJSONArray("jobs") } catch (e: Exception) { JSONArray() }
            val done = r.getString("status") == "completed"
            if (!done) wasLive = true

            // log tail for running jobs, full log of failed jobs once
            for (k in 0 until jobs.length()) {
                val j = jobs.getJSONObject(k)
                val jid = j.getLong("id")
                val failedDone = j.getString("status") == "completed" && j.str("conclusion") == "failure"
                if (j.getString("status") == "in_progress" || (failedDone && !fullLog.containsKey(jid))) {
                    try {
                        val cl = clean(String(http("GET", "/repos/$full/actions/jobs/$jid/logs").inputStream.readBytes()))
                        fullLog[jid] = cl
                        logMap[jid] = cl.lines().takeLast(60).joinToString("\n")
                    } catch (e: Exception) { }
                }
            }

            ui { if (my == live) { lastR = r; lastJ = jobs; draw() } }

            if (done) {
                // a re-run takes a moment to start: wait for it instead of showing the old result
                if (!wasLive && expectLive && waits < 5) { waits++; Thread.sleep(3000); continue }
                if (wasLive && !notified) {
                    notified = true
                    val ok = r.str("conclusion") == "success"
                    notifyBuild(full, ok, "#" + r.optInt("run_number"))
                    buzz(if (ok) 60L else 180L)
                    if (ok && ui2.getBoolean("autodl", true)) dlBlocking(r)
                }
                return@bg
            }
            Thread.sleep(ui2.getInt("poll", 3) * 1000L)
        }
    }
}

// ---------- builds tab ----------
fun MainActivity.builds() {
    val repos = localRepos()
    val l = page("Builds", null, 0, pull = true, tab = 1)
    val pl = lastPull
    if (repos.isEmpty()) {
        empty(l, R.drawable.ic_bolt, "No cloned repositories", "Clone a repository first. Its workflow runs show up here.")
        return
    }
    var idx = repos.indexOfFirst { it.first == ui2.getString("buildRepo", "") }
    if (idx < 0) idx = 0
    val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    var req = 0

    fun load() {
        val mine = ++req
        holder.removeAllViews()
        holder.addView(tv("Loading builds...", 14, false, R.color.muted))
        val full = repos[idx].second
        bg {
            try {
                val a = JSONObject(api("GET", "/repos/$full/actions/runs?per_page=25")).getJSONArray("workflow_runs")
                ui {
                    if (mine == req) {
                        pl?.finishRefresh(); holder.removeAllViews()
                        if (a.length() == 0) empty(holder, R.drawable.ic_bolt, "No runs yet", "Push a change or use Run workflow.")
                        for (i in 0 until a.length()) {
                            val j = a.getJSONObject(i)
                            val st = stateOf(j.str("status"), j.str("conclusion"))
                            val c = card()
                            val g = stateView(st, 40).apply {
                                setPadding(dp(11), dp(11), dp(11), dp(11)); background = box(withAlpha(stateColor(st), 36), 0, 22)
                            }
                            if (st == "running") pulse(g, 1000L, 0.35f)
                            c.addView(g, lp(dp(40), dp(40)).apply { rightMargin = dp(12) })
                            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                            val title = j.str("display_title").ifEmpty { j.str("name") }
                            info.addView(tv(title, 14, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
                            info.addView(tv("#" + j.optInt("run_number") + "  \u00B7  " + j.str("head_branch") + "  \u00B7  " + ago(j.str("created_at")), 12, false, R.color.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
                            c.addView(info, lp(0, -2, 1f))
                            val s0 = isoMs(j.str("run_started_at")); val s1 = isoMs(j.str("updated_at"))
                            if (st != "running" && st != "queued" && s0 > 0) c.addView(tv(fmtDur((s1 - s0) / 1000), 12, false, R.color.muted).apply { setPadding(dp(8), 0, dp(4), 0) })
                            else c.addView(chip(stateLabel(st), stateColor(st)), lp(-2, -2).apply { leftMargin = dp(8) })
                            val rid = j.getLong("id")
                            c.setOnClickListener { runScreen(full, rid, st == "running" || st == "queued") { builds() } }
                            add(holder, c)
                        }
                    }
                }
            } catch (e: Exception) {
                ui {
                    pl?.finishRefresh(); holder.removeAllViews()
                    alert("Error Occurred", e.message ?: "Unknown error")
                }
            }
        }
    }

    l.addView(segment(repos.map { it.first }, idx) {
        idx = it; ui2.edit().putString("buildRepo", repos[it].first).apply(); load()
    }, lp(-1, -2).apply { bottomMargin = dp(10) })
    l.addView(bar(
        ghost("Run workflow") { dispatchFlow(repos[idx].second, File(base, repos[idx].first)) },
        ghost("Open files") { val d = File(base, repos[idx].first); browse(d, d) }
    ), lp(-1, -2).apply { bottomMargin = dp(12) })
    l.addView(holder)
    pl?.onRefresh = { load() }
    load()
}

// pick one of the repository's workflows and start it by hand (needs workflow_dispatch in the yml)
fun MainActivity.dispatchFlow(full: String, repo: File) {
    bg {
        val wf = JSONObject(api("GET", "/repos/$full/actions/workflows")).getJSONArray("workflows")
        val items = ArrayList<Pair<String, Long>>()
        for (i in 0 until wf.length()) {
            val w = wf.getJSONObject(i)
            if (w.getString("state") == "active") items.add(w.getString("name") to w.getLong("id"))
        }
        ui {
            if (items.isEmpty()) toast("No active workflows in this repository")
            else menuDlg("Run workflow", items.map { it.first }) { k -> runWorkflow(full, items[k].second, repo) }
        }
    }
}

fun MainActivity.runWorkflow(full: String, wfId: Long, repo: File) {
    bg {
        val br = meta(repo)[1]
        val q = "/repos/$full/actions/workflows/$wfId/runs?event=workflow_dispatch&per_page=1"
        fun latest(): Long {
            val rs = try { JSONObject(api("GET", q)).getJSONArray("workflow_runs") } catch (e: Exception) { return 0L }
            return if (rs.length() > 0) rs.getJSONObject(0).getLong("id") else 0L
        }
        val prev = latest()
        http("POST", "/repos/$full/actions/workflows/$wfId/dispatches", JSONObject().put("ref", br).toString())
        ui { toast("Workflow triggered") }
        for (i in 0 until 10) {
            Thread.sleep(2500)
            val id = latest()
            if (id != 0L && id != prev) {
                ui { runScreen(full, id, true) { builds() } }
                return@bg
            }
        }
        ui { toast("Triggered. Pull down on Builds in a moment.") }
    }
}

// ---------- APK ----------
// APK is published to GitHub Releases by the workflow (tag: build-<run_number>)
fun MainActivity.download(full: String, r: JSONObject) {
    val n = r.optInt("run_number")
    val tag = "build-$n"
    val rel = JSONObject(api("GET", "/repos/$full/releases/tags/$tag"))
    val assets = rel.getJSONArray("assets")
    if (assets.length() == 0) throw Exception("No APK in release $tag")
    val x = assets.getJSONObject(0)
    val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())

    val out = File(base, "artifacts/" + x.getString("name").removeSuffix(".apk") + "_run" + n + "_" + stamp + ".apk")
    out.parentFile?.mkdirs()

    http("GET", "/repos/$full/releases/assets/" + x.getLong("id"), null, "application/octet-stream")
        .inputStream.use { i -> out.outputStream().use { i.copyTo(it) } }
    lastDownloadedPath = out.absolutePath
    lastReleaseTag = tag
    ui { toast("APK downloaded from release $tag") }
}

fun MainActivity.installApk(path: String) {
    val f = File(path)
    if (!f.exists()) { toast("APK file not found"); return }
    if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
        toast("Allow installs from Git Action Build, then tap Install again")
        startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        return
    }
    val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
    startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}
