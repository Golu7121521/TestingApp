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

// Repository list: search, filters, clone and open.

private var repoQuery = ""
private var curHolder: LinearLayout? = null
private var repoFilter = 0 // 0 all, 1 private, 2 public, 3 cloned

fun MainActivity.repos() {
    val l = page("Repositories", null, 0, pull = true, tab = 0)
    val pl = lastPull
    val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    curHolder = holder

    val search = field("Search repositories", repoQuery)
    search.addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { repoQuery = s?.toString()?.trim() ?: ""; renderRepos(holder) }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })
    l.addView(search, lp(-1, -2).apply { bottomMargin = dp(10) })
    l.addView(segment(listOf("All", "Private", "Public", "Cloned"), repoFilter) { repoFilter = it; renderRepos(holder) },
        lp(-1, -2).apply { bottomMargin = dp(12) })
    l.addView(holder)

    pl?.onRefresh = { loadRepos(holder, pl) }
    // fetched once per app start; after that the cached list is shown and only a pull-down refreshes
    if (repoCache != null) renderRepos(holder) else loadRepos(holder, pl)
}

fun MainActivity.loadRepos(holder: LinearLayout, pl: PullLayout?) {
    if (reposLoading) { pl?.finishRefresh(); return }
    reposLoading = true
    if (repoCache == null) holder.addView(tv("Loading repositories...", 14, false, R.color.muted))
    bg {
        try {
            val a = JSONArray(api("GET", "/user/repos?per_page=100&sort=updated"))
            if (userLogin.isEmpty()) {
                try { userLogin = JSONObject(api("GET", "/user")).getString("login") } catch (e: Exception) { }
            }
            ui { reposLoading = false; repoCache = a; renderRepos(curHolder ?: holder); pl?.finishRefresh() }
        } catch (e: Exception) {
            ui {
                reposLoading = false
                pl?.finishRefresh()
                if (repoCache == null) holder.removeAllViews()
                alert("Error Occurred", e.message ?: "Unknown error")
            }
        }
    }
}

fun MainActivity.renderRepos(holder: LinearLayout) {
    holder.removeAllViews()
    val a = repoCache ?: return
    var shown = 0
    for (i in 0 until a.length()) {
        val j = a.getJSONObject(i)
        val name = j.getString("name")
        val dir = File(base, name)
        val priv = j.getBoolean("private")
        val desc = j.str("description")
        if (repoQuery.isNotEmpty() && !name.contains(repoQuery, true) && !desc.contains(repoQuery, true)) continue
        if (repoFilter == 1 && !priv) continue
        if (repoFilter == 2 && priv) continue
        if (repoFilter == 3 && !dir.exists()) continue
        shown++

        val c = card()
        c.addView(tvc(name.take(1).uppercase(), 18, true, -1).apply {
            gravity = Gravity.CENTER; background = box(avatarColor(name), 0, 14)
        }, lp(dp(44), dp(44)).apply { rightMargin = dp(14) })

        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(tv(name, 16, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END }, lp(-2, -2))
        head.addView(chip(if (priv) "Private" else "Public", col(if (priv) R.color.warn else R.color.muted)),
            lp(-2, -2).apply { leftMargin = dp(8) })
        info.addView(head)
        // always one line so every card has the same height
        info.addView(tv(if (desc.isEmpty()) "No description" else desc, 12, false, R.color.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END },
            lp(-1, -2).apply { topMargin = dp(2) })

        val meta = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val lang = j.str("language")
        if (lang.isNotEmpty()) { meta.addView(dot(langColor(lang))); meta.addView(tv("$lang   ", 12, false, R.color.muted)) }
        val bits = ArrayList<String>()
        val stars = j.optInt("stargazers_count")
        if (stars > 0) bits.add("$stars stars")
        bits.add(j.str("default_branch"))
        val upd = ago(j.str("pushed_at"))
        if (upd.isNotEmpty()) bits.add(upd)
        meta.addView(tv(bits.joinToString("  \u00B7  "), 12, false, R.color.muted))
        info.addView(meta, lp(-2, -2).apply { topMargin = dp(6) })
        c.addView(info, lp(0, -2, 1f))

        var b: Button? = null
        val doClone = {
            val bt = b
            bt?.text = pbar(0); bt?.isEnabled = false; bt?.typeface = Typeface.MONOSPACE
            bg {
                try {
                    val conn = http("GET", "/repos/" + j.getString("full_name") + "/zipball")
                    val total = conn.contentLengthLong
                    var lastP = -1
                    val src = CountIn(conn.inputStream) { got ->
                        if (total > 0) {
                            val p = (got * 100 / total).toInt()
                            if (p != lastP) { lastP = p; ui { b?.text = pbar(p) } }
                        }
                    }
                    unzip(src, dir)
                    File(dir, ".gab").writeText(j.getString("full_name") + "\n" + j.getString("default_branch"))
                    saveSnap(dir, takeSnap(dir))
                    ui { browse(dir, dir) }
                } catch (e: Exception) { dir.deleteRecursively(); ui { repos(); toast("Clone failed") } }
            }
        }
        val actBtn: Button = if (dir.exists()) ghost("Open") { browse(dir, dir) } else btn("Clone") { doClone() }
        b = actBtn
        c.setOnClickListener { if (dir.exists()) browse(dir, dir) else toast("Tap Clone to download this repository") }
        c.addView(actBtn)
        c.addView(dots {
            val names = arrayListOf("Open on GitHub", "Copy clone URL")
            if (dir.exists()) names.add("Delete local copy")
            menuDlg(name, names) { w ->
                when (w) {
                    0 -> openUrl(j.getString("html_url"))
                    1 -> copyText("clone URL", j.getString("clone_url"))
                    else -> dlg("Delete local copy", tv("Remove $name from this device? Unpushed changes are lost. The GitHub repository is not touched.", 14, false, R.color.muted), "Delete") {
                        dir.deleteRecursively(); renderRepos(holder)
                    }
                }
            }
        })
        add(holder, c)
    }
    if (shown == 0) empty(holder, R.drawable.ic_inbox, "No repositories", "Nothing matches this search or filter.")
}
