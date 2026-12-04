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

// Settings tab: account, accent color, build behavior, storage, about.

private val ACCENTS = intArrayOf(0xFF6C5CE7.toInt(), 0xFF3B82F6.toInt(), 0xFF10B981.toInt(), 0xFFF97316.toInt(), 0xFFEC4899.toInt(), 0xFF14B8A6.toInt())

private fun MainActivity.section(l: LinearLayout, title: String): LinearLayout {
    l.addView(tv(title.uppercase(), 11, true, R.color.muted).apply { setPadding(dp(6), dp(16), 0, dp(6)); letterSpacing = 0.08f })
    val c = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = box(col(R.color.card), col(R.color.stroke), 16)
        setPadding(dp(16), dp(8), dp(16), dp(8))
    }
    l.addView(c, lp(-1, -2))
    return c
}

private fun MainActivity.switchRow(parent: LinearLayout, title: String, desc: String, key: String, def: Boolean) {
    val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(10), 0, dp(10)) }
    val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    tx.addView(tv(title, 15, true))
    tx.addView(tv(desc, 12, false, R.color.muted))
    r.addView(tx, lp(0, -2, 1f))
    r.addView(Switch(this).apply {
        isChecked = ui2.getBoolean(key, def)
        setOnCheckedChangeListener { _, on -> ui2.edit().putBoolean(key, on).apply() }
    })
    parent.addView(r)
}

fun MainActivity.settings() {
    val l = page("Settings", null, 0, tab = 2)

    // account
    val acc = section(l, "Account")
    val who = tv(if (userLogin.isEmpty()) "Checking token..." else "@$userLogin", 17, true)
    val ar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
    val avatar = tvc((if (userLogin.isEmpty()) "?" else userLogin.take(1).uppercase()), 18, true, -1).apply {
        gravity = Gravity.CENTER; background = box(avatarColor(userLogin), 0, 22)
    }
    ar.addView(avatar, lp(dp(44), dp(44)).apply { rightMargin = dp(14) })
    val at = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    at.addView(who)
    at.addView(tv("Token \u2022\u2022\u2022\u2022" + tok.takeLast(4), 12, false, R.color.muted))
    ar.addView(at, lp(0, -2, 1f))
    acc.addView(ar)
    acc.addView(bar(
        ghost("Change token") { tokenScreen() },
        ghost("Sign out", col(R.color.bad)) {
            dlg("Sign out", tv("The saved token is removed from this device. Cloned files stay.", 14, false, R.color.muted), "Sign out") {
                sp.edit().remove("t").apply(); userLogin = ""; repoCache = null; tokenScreen()
            }
        }
    ), lp(-1, -2).apply { bottomMargin = dp(6) })
    if (userLogin.isEmpty()) {
        bg {
            try {
                val u = JSONObject(api("GET", "/user")).getString("login")
                ui { userLogin = u; who.text = "@$u"; avatar.text = u.take(1).uppercase(); avatar.background = box(avatarColor(u), 0, 22) }
            } catch (e: Exception) { ui { who.text = "Token not accepted" } }
        }
    }

    // appearance
    val look = section(l, "Appearance")
    look.addView(tv("Accent color", 15, true).apply { setPadding(0, dp(10), 0, dp(10)) })
    val sw = LinearLayout(this)
    for (c in ACCENTS) {
        val on = c == accent
        sw.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(c)
                if (on) setStroke(dp(3), col(R.color.fg))
            }
            setOnClickListener {
                accent = c; spinnerColor = c
                ui2.edit().putInt("accent", c).apply()
                setAppIcon(ACCENTS.indexOf(c))
                settings()
            }
        }, lp(dp(36), dp(36)).apply { rightMargin = dp(12) })
    }
    look.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(sw) }, lp(-1, -2).apply { bottomMargin = dp(12) })
    look.addView(tv("Light and dark follow your phone's setting.", 12, false, R.color.muted).apply { setPadding(0, 0, 0, dp(8)) })

    // builds
    val bld = section(l, "Builds")
    switchRow(bld, "Build notifications", "Notify when a build passes or fails", "notify", true)
    switchRow(bld, "Auto-download APK", "Fetch the APK from the release when a build passes", "autodl", true)
    bld.addView(tv("Refresh interval", 15, true).apply { setPadding(0, dp(10), 0, dp(8)) })
    val opts = listOf(3, 5, 10)
    bld.addView(segment(opts.map { "${it}s" }, maxOf(0, opts.indexOf(ui2.getInt("poll", 3)))) { ui2.edit().putInt("poll", opts[it]).apply() },
        lp(-1, -2).apply { bottomMargin = dp(10) })

    // storage
    val sto = section(l, "Storage")
    val art = File(base, "artifacts"); val exp = File(base, "Exports")
    sto.addView(tv(base.path, 12, false, R.color.muted).apply { setPadding(0, dp(10), 0, dp(4)); setTextIsSelectable(true) })
    fun storRow(name: String, dir: File) {
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
        val tx = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tx.addView(tv(name, 15, true))
        val sizeTv = tv(fmtSize(dirSize(dir)), 12, false, R.color.muted)
        tx.addView(sizeTv)
        r.addView(tx, lp(0, -2, 1f))
        r.addView(ghost("Clear", col(R.color.bad)) {
            dlg("Clear $name", tv("Delete everything in $name?", 14, false, R.color.muted), "Clear") {
                dir.deleteRecursively(); sizeTv.text = fmtSize(0)
            }
        })
        sto.addView(r)
    }
    storRow("Downloaded APKs", art)
    storRow("Exports", exp)

    // about
    val abt = section(l, "About")
    val ver = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (e: Exception) { "" }
    abt.addView(tv("Git Action Build  v$ver", 15, true).apply { setPadding(0, dp(10), 0, dp(2)) })
    abt.addView(tv("Edit, push and watch GitHub Actions builds from your phone.", 12, false, R.color.muted).apply { setPadding(0, 0, 0, dp(10)) })
}

// launcher icon follows the accent: one activity-alias per color, only one enabled
fun MainActivity.setAppIcon(idx: Int) {
    if (idx < 0) return
    val pm = packageManager
    try {
        pm.setComponentEnabledSetting(ComponentName(this, "com.gitactionbuild.Icon$idx"),
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
        for (i in 0 until ACCENTS.size) if (i != idx) pm.setComponentEnabledSetting(ComponentName(this, "com.gitactionbuild.Icon$i"),
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
    } catch (e: Exception) { }
}
