package com.gitactionbuild

import android.graphics.Typeface
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private var repoFilterQuery = ""
private var repoFilterTab = 0
private var cachedRepos: JSONArray? = null

fun MainActivity.repos() {
    val topActions = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    topActions.addView(smallBtn("APKs", false) { showArtifactsVault() })
    topActions.addView(smallBtn("+ Repo", true) { createNewRepoDialog() })
    topActions.addView(smallBtn(getString(R.string.s_token_459a6f), false) { tokenScreen() })

    val l = page(getString(R.string.s_repositories_de1f88), topActions, 0, pull = true, sub = "GitHub CI/CD Studio")
    val pl = lastPull
    pl?.onRefresh = { loadRepos(l, pl, false) }
    loadRepos(l, pl, true)
}

fun MainActivity.loadRepos(l: LinearLayout, pl: PullLayout?, first: Boolean) {
    if (first && cachedRepos == null) {
        l.addView(tv(getString(R.string.s_loading_repositories_217447), 14, false, R.color.muted))
    } else if (cachedRepos != null) {
        renderRepoWorkspace(l, cachedRepos!!)
    }

    bg {
        try {
            if (ghUserLogin.isEmpty()) {
                try {
                    val u = JSONObject(api("GET", "/user"))
                    ghUserLogin = u.optString("login", "")
                    ghUserName = u.optString("name", "").let { if (it == "null" || it.isEmpty()) ghUserLogin else it }
                } catch (_: Exception) { }
            }
            val a = JSONArray(api("GET", "/user/repos?per_page=100&sort=updated"))
            cachedRepos = a
            ui {
                renderRepoWorkspace(l, a)
                pl?.finishRefresh()
            }
        } catch (e: Exception) {
            ui {
                pl?.finishRefresh()
                if (first && cachedRepos == null) l.removeAllViews()
                alert(getString(R.string.s_error_occurred_e31971), e.message ?: "Unknown error")
            }
        }
    }
}

fun MainActivity.renderRepoWorkspace(l: LinearLayout, a: JSONArray) {
    l.removeAllViews()

    var clonedCount = 0
    for (i in 0 until a.length()) {
        val name = a.getJSONObject(i).getString("name")
        if (File(base, name).exists()) clonedCount++
    }
    val apkDir = File(base, "artifacts")
    val apkCount = apkDir.listFiles()?.count { it.extension.equals("apk", true) } ?: 0

    // Hero Workspace Summary Card
    val hero = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = gradBox(col(R.color.p1), col(R.color.p2), 16)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        elevation = dp(3).toFloat()
    }
    val userLabel = if (ghUserLogin.isNotEmpty()) "@$ghUserLogin" else "Connected Account"
    hero.addView(tv(userLabel, 12, true, R.color.white).apply { alpha = 0.85f })
    hero.addView(tv(if (ghUserName.isNotEmpty()) ghUserName else "GitHub Developer", 19, true, R.color.white).apply {
        setPadding(0, dp(2), 0, dp(12))
    })

    val statsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    fun statBadge(num: String, label: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(0x26FFFFFF, 0, 10)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(tv(num, 16, true, R.color.white))
            addView(tv(label, 11, false, R.color.white).apply { alpha = 0.85f })
        }
    }
    statsRow.addView(statBadge(a.length().toString(), "Repositories"), lp(0, -2, 1f).apply { rightMargin = dp(8) })
    statsRow.addView(statBadge(clonedCount.toString(), "Cloned Local"), lp(0, -2, 1f).apply { rightMargin = dp(8) })
    statsRow.addView(statBadge(apkCount.toString(), "Built APKs").apply {
        setOnClickListener { showArtifactsVault() }
    }, lp(0, -2, 1f))
    hero.addView(statsRow)
    l.addView(hero, lp(-1, -2).apply { bottomMargin = dp(14) })

    // Live Search Bar
    val searchInput = EditText(this).apply {
        hint = "Filter ${a.length()} repositories..."
        setText(repoFilterQuery)
        setSingleLine()
        textSize = 14f
        setTextColor(col(R.color.fg))
        setHintTextColor(col(R.color.muted))
        background = box(col(R.color.card), col(R.color.stroke), 12)
        setPadding(dp(14), dp(11), dp(14), dp(11))
    }
    l.addView(searchInput, lp(-1, -2).apply { bottomMargin = dp(10) })

    // Filter Chips Row
    val chipsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    val listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    fun rebuildChipsAndList() {
        chipsRow.removeAllViews()
        chipsRow.addView(chipBtn("All (${a.length()})", repoFilterTab == 0) { repoFilterTab = 0; rebuildChipsAndList() })
        chipsRow.addView(chipBtn("Cloned ($clonedCount)", repoFilterTab == 1) { repoFilterTab = 1; rebuildChipsAndList() })
        chipsRow.addView(chipBtn("Private", repoFilterTab == 2) { repoFilterTab = 2; rebuildChipsAndList() })
        populateRepoCards(listContainer, a)
    }

    searchInput.addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(s: Editable?) {
            repoFilterQuery = s?.toString()?.trim() ?: ""
            populateRepoCards(listContainer, a)
        }
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    })

    l.addView(chipsRow, lp(-1, -2).apply { bottomMargin = dp(12) })
    l.addView(listContainer, lp(-1, -2))
    rebuildChipsAndList()
}

private fun MainActivity.populateRepoCards(listContainer: LinearLayout, a: JSONArray) {
    listContainer.removeAllViews()
    var shown = 0
    for (i in 0 until a.length()) {
        val j = a.getJSONObject(i)
        val name = j.getString("name")
        val fullName = j.getString("full_name")
        val isPriv = j.getBoolean("private")
        val branch = j.getString("default_branch")
        val lang = j.optString("language").let { if (it == "null" || it.isEmpty()) "" else it }
        val updated = formatTimeAgo(j.optString("updated_at", ""))
        val dir = File(base, name)
        val isCloned = dir.exists()

        if (repoFilterTab == 1 && !isCloned) continue
        if (repoFilterTab == 2 && !isPriv) continue
        if (repoFilterQuery.isNotEmpty() && !name.contains(repoFilterQuery, ignoreCase = true) && !lang.contains(repoFilterQuery, ignoreCase = true)) continue

        shown++
        val c = card()
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val titleRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        titleRow.addView(tv(name, 16, true).apply {
            setSingleLine(); ellipsize = TextUtils.TruncateAt.END
        }, lp(0, -2, 1f).apply { rightMargin = dp(6) })
        info.addView(titleRow)

        val metaRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(5), 0, 0)
        }
        metaRow.addView(
            pill(if (isPriv) "Private" else "Public", if (isPriv) R.color.warn else R.color.ok, if (isPriv) R.color.warn_soft else R.color.ok_soft),
            lp(-2, -2).apply { rightMargin = dp(6) }
        )
        metaRow.addView(
            pill(branch, R.color.p1, R.color.p_soft),
            lp(-2, -2).apply { rightMargin = dp(6) }
        )
        val extraInfo = listOfNotNull(lang.ifEmpty { null }, updated.ifEmpty { null }).joinToString(" | ")
        if (extraInfo.isNotEmpty()) {
            metaRow.addView(tv(extraInfo, 11, false, R.color.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
        }
        info.addView(metaRow)
        c.addView(info, lp(0, -2, 1f))

        var b: Button? = null
        fun startClone(targetDir: File) {
            b?.text = pbar(0); b?.isEnabled = false; b?.typeface = Typeface.MONOSPACE
            bg {
                try {
                    targetDir.deleteRecursively()
                    val conn = http("GET", "/repos/$fullName/zipball")
                    val total = conn.contentLengthLong
                    var lastP = -1
                    val src = CountIn(conn.inputStream) { got ->
                        if (total > 0) {
                            val p = (got * 100 / total).toInt()
                            if (p != lastP) { lastP = p; ui { b?.text = pbar(p) } }
                        }
                    }
                    unzip(src, targetDir)
                    File(targetDir, ".gab").writeText("$fullName\n$branch")
                    ui { browse(targetDir, targetDir) }
                } catch (e: Exception) {
                    targetDir.deleteRecursively()
                    ui { repos(); toast(getString(R.string.s_clone_failed_e76ad0)) }
                }
            }
        }

        b = if (isCloned) {
            btn(getString(R.string.s_open_c3bf44), true) { browse(dir, dir) }
        } else {
            btn(getString(R.string.s_clone_ff2459), false) { startClone(dir) }
        }
        c.addView(b)

        if (isCloned) {
            c.addView(dots {
                menuDlg(name, listOf("Open Workspace", "Pull / Re-sync from GitHub", "View Workflow Runs", "Delete Local Clone")) { w ->
                    when (w) {
                        0 -> browse(dir, dir)
                        1 -> dlg("Pull Latest", tv("Overwrite local files in $name with latest GitHub snapshot?", 14, false, R.color.muted), "Pull") {
                            startClone(dir)
                        }
                        2 -> showWorkflowRuns(dir, fullName)
                        3 -> dlg("Delete Local Clone", tv("Remove local folder $name? Your GitHub repository remains untouched.", 14, false, R.color.muted), "Delete") {
                            dir.deleteRecursively()
                            repos()
                            toast("Removed local copy")
                        }
                    }
                }
            })
        }

        c.setOnClickListener {
            if (dir.exists()) browse(dir, dir)
            else b?.performClick()
        }
        add(listContainer, c)
    }

    if (shown == 0) {
        listContainer.addView(tv("No matching repositories found.", 14, false, R.color.muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(24))
        })
    }
}

fun MainActivity.createNewRepoDialog() {
    val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val nameEd = EditText(this).apply {
        hint = "Repository name (e.g. my-android-app)"
        setSingleLine(); textSize = 14f; setTextColor(col(R.color.fg)); setHintTextColor(col(R.color.muted))
        background = box(col(R.color.bg), col(R.color.stroke), 10); setPadding(dp(12), dp(11), dp(12), dp(11))
    }
    val descEd = EditText(this).apply {
        hint = "Description (optional)"
        setSingleLine(); textSize = 14f; setTextColor(col(R.color.fg)); setHintTextColor(col(R.color.muted))
        background = box(col(R.color.bg), col(R.color.stroke), 10); setPadding(dp(12), dp(11), dp(12), dp(11))
    }
    val privCheck = android.widget.CheckBox(this).apply {
        text = "Private repository"
        isChecked = true
        setTextColor(col(R.color.fg))
        textSize = 14f
    }
    wrap.addView(nameEd, lp(-1, -2).apply { bottomMargin = dp(10) })
    wrap.addView(descEd, lp(-1, -2).apply { bottomMargin = dp(10) })
    wrap.addView(privCheck, lp(-1, -2))

    dlg("Create GitHub Repository", wrap, "Create") {
        val rName = nameEd.text.toString().trim()
        if (rName.isEmpty()) { toast("Repository name required"); return@dlg }
        toast("Creating $rName...")
        bg {
            val payload = JSONObject()
                .put("name", rName)
                .put("description", descEd.text.toString().trim())
                .put("private", privCheck.isChecked)
                .put("auto_init", true)
            val created = JSONObject(api("POST", "/user/repos", payload.toString()))
            val full = created.getString("full_name")
            val br = created.getString("default_branch")
            val dir = File(base, rName)
            dir.mkdirs()
            File(dir, "README.md").writeText("# $rName\n\n${descEd.text.toString().trim()}\n")
            File(dir, ".gab").writeText("$full\n$br")
            ui {
                toast("Created & initialized $rName")
                browse(dir, dir)
            }
        }
    }
}

fun MainActivity.showArtifactsVault() {
    val l = page("Built APKs Vault", btn(getString(R.string.s_repos_e77ec8), false) { repos() }, 1, sub = "/GitActonBuild/artifacts")
    onBack = { repos() }
    val apkDir = File(base, "artifacts").apply { mkdirs() }
    val apks = apkDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()

    if (apks.isEmpty()) {
        l.addView(tv("No compiled APKs downloaded yet. Trigger a successful GitHub Actions release build to auto-download APKs here.", 14, false, R.color.muted).apply {
            setPadding(0, dp(24), 0, 0)
        })
        return
    }

    for (apk in apks) {
        val c = card()
        c.addView(tv("APK", 11, true, R.color.white).apply {
            gravity = Gravity.CENTER
            background = gradBox(col(R.color.ok), col(R.color.p2), 10)
        }, lp(dp(44), dp(38)).apply { rightMargin = dp(12) })

        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(tv(apk.name, 14, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE })
        val mb = String.format(java.util.Locale.US, "%.2f MB", apk.length() / (1024.0 * 1024.0))
        info.addView(tv("$mb  |  Saved locally", 12, false, R.color.muted))
        c.addView(info, lp(0, -2, 1f))

        c.addView(smallBtn("Delete", false) {
            dlg("Delete APK", tv("Delete ${apk.name}?", 14, false, R.color.muted), "Delete") {
                apk.delete()
                showArtifactsVault()
            }
        })
        add(l, c)
    }
}
