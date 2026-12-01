package com.gitactionbuild

import android.content.Intent
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

fun MainActivity.browse(repo: File, dir: File) {
    val rel = dir.relativeTo(repo).path
    val gabFile = File(repo, ".gab")
    val gabLines = if (gabFile.exists()) gabFile.readLines() else emptyList()
    val branch = gabLines.getOrNull(1) ?: "main"
    val fullRepo = gabLines.getOrNull(0) ?: repo.name

    val topRight = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    topRight.addView(smallBtn("CI Runs", false) { showWorkflowRuns(repo, fullRepo) })
    topRight.addView(smallBtn(getString(R.string.s_repos_e77ec8), false) { repos() })

    val l = page(
        repo.name,
        topRight,
        depthOf(repo, dir),
        pull = true,
        sub = "branch: $branch  |  /${if (rel.isEmpty()) "" else rel}"
    )
    val pl = lastPull
    pl?.onRefresh = { h.postDelayed({ l.removeAllViews(); fillDir(l, repo, dir); pl?.finishRefresh() }, 300L) }
    fillDir(l, repo, dir)
}

fun MainActivity.fillDir(l: LinearLayout, repo: File, dir: File) {
    onBack = { if (dir != repo) browse(repo, dir.parentFile!!) else repos() }

    val gabFile = File(repo, ".gab")
    val gabLines = if (gabFile.exists()) gabFile.readLines() else emptyList()
    val fullRepo = gabLines.getOrNull(0) ?: ""
    val currentBranch = gabLines.getOrNull(1) ?: "main"

    l.addView(bar(
        btn(getString(R.string.s_new_file_681e10), true) {
            ask(getString(R.string.s_file_name_340826)) {
                if (it.isNotEmpty()) {
                    val f = File(dir, it)
                    f.parentFile?.mkdirs()
                    f.createNewFile()
                    edit(repo, f.parentFile!!, f)
                }
            }
        },
        btn(getString(R.string.s_new_folder_0d0a9c), false) {
            ask(getString(R.string.s_folder_name_710417)) {
                if (it.isNotEmpty()) {
                    val f = File(dir, it)
                    f.mkdirs()
                    browse(repo, f)
                }
            }
        },
        btn(getString(R.string.s_import_72d6d7), false) { pickRepo = repo; pickDir = dir; importFile() },
        btn(getString(R.string.s_search_133484), false) {
            ask(getString(R.string.s_search_files_61aef9)) { if (it.isNotEmpty()) search(repo, it) }
        },
        btn("Branch ($currentBranch)", false) {
            if (fullRepo.isNotEmpty()) switchBranchDialog(repo, dir, fullRepo, currentBranch)
            else toast("Repository metadata not linked yet")
        },
        btn("+ CI YAML", false) {
            createStarterWorkflow(repo)
        },
        btn(getString(R.string.s_push_all_371255), true) {
            dlg(getString(R.string.s_push_all_371255), tv(getString(R.string.s_all_existing_files_in_the_github_reposit_fc30c1), 14, false, R.color.muted), getString(R.string.s_push_9c6a9d)) { pushAll(repo) }
        }
    ), lp(-1, -2).apply { bottomMargin = dp(12) })

    val rel = dir.relativeTo(repo).path
    if (rel.isNotEmpty()) {
        val crumbBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = box(col(R.color.p_soft), 0, 10)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        crumbBar.addView(tv("${repo.name} / $rel", 12, true, R.color.p1).apply {
            setSingleLine(); ellipsize = TextUtils.TruncateAt.START
        })
        l.addView(crumbBar, lp(-1, -2).apply { bottomMargin = dp(10) })
    }

    if (dir != repo) {
        val c = card().apply { setOnClickListener { browse(repo, dir.parentFile!!) } }
        c.addView(tv(getString(R.string.s_parent_folder_2adec3), 14, true, R.color.muted))
        add(l, c)
    }

    val children = dir.listFiles()?.filter { !it.name.startsWith(".gab") }
        ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()

    if (children.isEmpty()) {
        l.addView(tv("This folder is empty. Tap '+ File' or 'Import' to add code.", 14, false, R.color.muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, dp(28))
        })
        return
    }

    children.forEach { f ->
        val c = card()
        var rowRef: SwipeRow? = null
        c.setOnClickListener {
            val rr = rowRef
            if (rr != null && rr.open) rr.close()
            else if (f.isDirectory) browse(repo, f)
            else edit(repo, dir, f)
        }
        val ext = if (f.isDirectory) "DIR" else f.extension.uppercase().take(4).ifEmpty { "FILE" }
        val badgeBg = when {
            f.isDirectory -> gradBox(col(R.color.p1), col(R.color.p2), 10)
            ext in listOf("KT", "JAVA", "PY", "JS", "TS") -> box(col(R.color.p_soft), 0, 10)
            ext in listOf("YML", "YAML", "JSON", "XML") -> box(col(R.color.warn_soft), 0, 10)
            else -> box(col(R.color.stroke), 0, 10)
        }
        val badgeFg = when {
            f.isDirectory -> R.color.white
            ext in listOf("KT", "JAVA", "PY", "JS", "TS") -> R.color.p1
            ext in listOf("YML", "YAML", "JSON", "XML") -> R.color.warn
            else -> R.color.fg
        }

        c.addView(tv(ext, 10, true, badgeFg).apply {
            gravity = Gravity.CENTER
            background = badgeBg
        }, lp(dp(44), dp(36)).apply { rightMargin = dp(12) })

        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(tv(f.name, 15, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE })
        info.addView(tv(sz(f), 12, false, R.color.muted))
        c.addView(info, lp(0, -2, 1f))
        c.addView(dots { menu(repo, dir, f) })

        val row = SwipeRow(this, c, swipeActions(repo, dir, f) { rowRef?.close() }, dp(148).toFloat())
        rowRef = row
        add(l, row)
    }
}

fun MainActivity.swipeActions(repo: File, dir: File, f: File, close: () -> Unit): View {
    val v = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
        setPadding(0, 0, dp(4), 0)
    }
    v.addView(actIcon("\u270E", "Rename", R.color.p1) { close(); renameFile(repo, dir, f) })
    v.addView(actIcon("\u2715", "Delete", R.color.bad) { close(); deleteFile(repo, dir, f) })
    return v
}

fun MainActivity.actIcon(icon: String, label: String, colorRes: Int, f: () -> Unit): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = box(col(colorRes), 0, 12)
        addView(tv(icon, 15, true, R.color.white).apply { gravity = Gravity.CENTER })
        addView(tv(label, 10, false, R.color.white).apply { gravity = Gravity.CENTER })
        layoutParams = lp(dp(64), -1, 0f, 0).apply { setMargins(dp(3), dp(2), dp(3), dp(12)) }
        setOnClickListener { f() }
    }
}

fun MainActivity.renameFile(repo: File, dir: File, f: File) {
    ask(getString(R.string.s_new_name_f97f85), f.name) { if (it.isNotEmpty()) { f.renameTo(File(dir, it)); browse(repo, dir) } }
}

fun MainActivity.deleteFile(repo: File, dir: File, f: File) {
    dlg(getString(R.string.s_delete_f2a6c4), tv("Delete " + f.name + "? This cannot be undone.", 14, false, R.color.muted), getString(R.string.s_delete_f2a6c4)) {
        f.deleteRecursively(); browse(repo, dir)
    }
}

fun MainActivity.menu(repo: File, dir: File, f: File) {
    menuDlg(f.name, listOf("Rename", "Delete", "Push this file", "Export to device")) { w ->
        when (w) {
            0 -> renameFile(repo, dir, f)
            1 -> deleteFile(repo, dir, f)
            2 -> if (f.isFile) pushOne(repo, f) else toast(getString(R.string.s_use_push_all_for_folders_e6c270))
            3 -> bg {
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

fun MainActivity.importFile() {
    startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true), 7)
}

fun MainActivity.search(repo: File, q: String) {
    val l = page("Search: $q", btn(getString(R.string.s_back_0557fa), false) { browse(repo, repo) }, depthOf(repo, repo) + 1)
    onBack = { browse(repo, repo) }
    l.addView(tv(getString(R.string.s_searching_1243da), 14, false, R.color.muted))
    bg {
        val res = ArrayList<Pair<File, String>>()
        for (f in files(repo)) {
            if (f.relativeTo(repo).path.contains(q, true)) res.add(f to "File name match")
            else if (f.length() < 300000) {
                val ln = try { f.readLines().indexOfFirst { it.contains(q, true) } } catch (e: Exception) { -1 }
                if (ln >= 0) res.add(f to "Line " + (ln + 1))
            }
            if (res.size >= 100) break
        }
        ui {
            l.removeAllViews()
            if (res.isEmpty()) l.addView(tv(getString(R.string.s_no_results_found_e576c2), 14, false, R.color.muted))
            for ((f, why) in res) {
                val c = card().apply { setOnClickListener { edit(repo, f.parentFile!!, f) } }
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                info.addView(tv(f.relativeTo(repo).path, 15, true)); info.addView(tv(why, 12, false, R.color.muted))
                c.addView(info); add(l, c)
            }
        }
    }
}

fun MainActivity.switchBranchDialog(repo: File, dir: File, fullRepo: String, currentBranch: String) {
    toast("Fetching branches...")
    bg {
        val arr = JSONArray(api("GET", "/repos/$fullRepo/branches"))
        val branches = ArrayList<String>()
        for (i in 0 until arr.length()) branches.add(arr.getJSONObject(i).getString("name"))
        ui {
            menuDlg("Active Branch: $currentBranch", branches) { idx ->
                val chosen = branches[idx]
                File(repo, ".gab").writeText("$fullRepo\n$chosen")
                toast("Switched target branch to $chosen")
                browse(repo, dir)
            }
        }
    }
}

fun MainActivity.createStarterWorkflow(repo: File) {
    val wfDir = File(repo, ".github/workflows").apply { mkdirs() }
    val wfFile = File(wfDir, "build.yml")
    if (wfFile.exists()) {
        edit(repo, wfDir, wfFile)
        return
    }
    val template = """
name: Build APK via GitHub Actions
on:
  push:
    branches: [main]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - name: Build Debug APK
        run: chmod +x gradlew && ./gradlew assembleDebug --no-daemon
    """.trimIndent() + "\n"
    wfFile.writeText(template)
    toast("Created .github/workflows/build.yml")
    edit(repo, wfDir, wfFile)
}

fun MainActivity.showWorkflowRuns(repo: File, fullRepo: String) {
    val l = page("Workflow Runs", btn(getString(R.string.s_back_0557fa), false) { browse(repo, repo) }, 3, pull = true, sub = fullRepo)
    onBack = { browse(repo, repo) }
    val pl = lastPull

    fun fetchRuns() {
        l.removeAllViews()
        l.addView(tv("Fetching GitHub Actions history...", 14, false, R.color.muted))
        bg {
            val res = JSONObject(api("GET", "/repos/$fullRepo/actions/runs?per_page=20"))
            val runs = res.getJSONArray("workflow_runs")
            ui {
                l.removeAllViews()
                pl?.finishRefresh()
                if (runs.length() == 0) {
                    l.addView(tv("No workflow runs found for $fullRepo.", 14, false, R.color.muted))
                    return@ui
                }
                for (i in 0 until runs.length()) {
                    val r = runs.getJSONObject(i)
                    val runId = r.getLong("id")
                    val runNum = r.getInt("run_number")
                    val wfName = r.optString("name", "Workflow")
                    val status = r.getString("status")
                    val conclusion = r.optString("conclusion").let { if (it == "null") "" else it }
                    val branch = r.optString("head_branch", "main")
                    val sha = r.optString("head_sha", "")
                    val ago = formatTimeAgo(r.optString("created_at", ""))

                    val (pillTxt, pillFg, pillBg) = when {
                        status != "completed" -> Triple("RUNNING", R.color.warn, R.color.warn_soft)
                        conclusion == "success" -> Triple("PASSED", R.color.ok, R.color.ok_soft)
                        conclusion == "failure" -> Triple("FAILED", R.color.bad, R.color.bad_soft)
                        else -> Triple(conclusion.uppercase().ifEmpty { "DONE" }, R.color.muted, R.color.stroke)
                    }

                    val c = card()
                    val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    info.addView(tv("#$runNum  $wfName", 15, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END })

                    val meta = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(5), 0, 0) }
                    meta.addView(pill(pillTxt, pillFg, pillBg), lp(-2, -2).apply { rightMargin = dp(6) })
                    meta.addView(pill(branch, R.color.p1, R.color.p_soft), lp(-2, -2).apply { rightMargin = dp(6) })
                    meta.addView(tv("${sha.take(7)} | $ago", 11, false, R.color.muted))
                    info.addView(meta)
                    c.addView(info, lp(0, -2, 1f))

                    c.addView(smallBtn("Re-run", false) {
                        toast("Triggering re-run #$runNum...")
                        bg {
                            api("POST", "/repos/$fullRepo/actions/runs/$runId/rerun", "{}")
                            ui {
                                val my = ++live
                                val termLayout = term("gh run rerun $runId", my, matrix = true) { live++; browse(repo, repo) }
                                watch(fullRepo, sha, repo, termLayout, my)
                            }
                        }
                    })

                    c.setOnClickListener {
                        val my = ++live
                        val termLayout = term("gh run view $runId", my, matrix = status != "completed") { live++; showWorkflowRuns(repo, fullRepo) }
                        watch(fullRepo, sha, repo, termLayout, my)
                    }
                    add(l, c)
                }
            }
        }
    }

    pl?.onRefresh = { fetchRuns() }
    fetchRuns()
}
