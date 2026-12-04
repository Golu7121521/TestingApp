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

// App shell: design system (colors, cards, buttons, sheets), navigation, GitHub API access.

fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k)

class MainActivity : ComponentActivity() {
    val base = File("/storage/emulated/0/GitActonBuild")
    // GitHub token lives in encrypted storage. A token saved by an older build is moved over once.
    val sp: SharedPreferences by lazy { securePrefs() }

    private fun securePrefs(): SharedPreferences {
        val masterKey = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        val secure = EncryptedSharedPreferences.create(
            "secure_prefs",
            masterKey,
            this,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val old = getSharedPreferences("g", 0)
        val oldToken = old.getString("t", null)
        if (oldToken != null) {
            secure.edit().putString("t", oldToken).apply()
            old.edit().remove("t").apply()
        }
        return secure
    }
    val tok get() = sp.getString("t", "") ?: ""
    val ui2: SharedPreferences get() = getSharedPreferences("ui", 0)

    lateinit var root: LinearLayout
    val h = Handler(Looper.getMainLooper())
    var onBack: (() -> Unit)? = null
    var pickRepo: File? = null; var pickDir: File? = null
    var live = 0                       // bumped whenever a screen with background work is left
    var curDepth = 0
    var lastPull: PullLayout? = null
    val rnd = java.util.Random()
    var accent = 0
    var userLogin = ""
    var repoCache: JSONArray? = null
    var reposLoading = false
    val logMap = ConcurrentHashMap<Long, String>()
    val fullLog = ConcurrentHashMap<Long, String>()
    var lastFind = ""
    var lastReplace = ""
    var lastDownloadedPath = ""
    var lastReleaseTag = ""

    // ---------- helpers ----------
    val isNight get() = (resources.configuration.uiMode and 0x30) == 0x20
    fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    fun col(i: Int) = getColor(i)
    fun ui(f: () -> Unit) = runOnUiThread(f)
    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    fun withAlpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)
    fun openUrl(u: String) = startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))

    fun bars() {
        var fl = 0x100 or 0x400 or 0x200
        if (!isNight) fl = fl or 0x2000 or 0x10
        window.decorView.systemUiVisibility = fl
    }
    fun themeBg() { root.setBackgroundColor(col(R.color.bg)); bars() }

    fun depthOf(repo: File, dir: File): Int {
        val r = dir.relativeTo(repo).path
        return 2 + (if (r.isEmpty()) 0 else r.split("/").size * 2)
    }

    // slide animation between pages (forward = from right, back = from left); the bottom bar stays put
    fun anim(d: Int) {
        val s = if (d >= curDepth) 1 else -1
        curDepth = d
        val w = resources.displayMetrics.widthPixels * 0.35f
        for (i in 0 until root.childCount) {
            val v = root.getChildAt(i)
            if (v.tag == "nav") continue
            v.alpha = 0f; v.translationX = s * w
            v.animate().alpha(1f).translationX(0f).setDuration(260).setInterpolator(DecelerateInterpolator(1.6f)).start()
        }
    }

    fun press(v: View, s: Float = 0.95f) {
        v.setOnTouchListener { x, e ->
            val a = e.actionMasked
            if (a == MotionEvent.ACTION_DOWN) x.animate().scaleX(s).scaleY(s).setDuration(90).start()
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) x.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
            false
        }
    }

    // Background work runs on IO and is cancelled when the activity is destroyed
    fun bg(f: () -> Unit) = lifecycleScope.launch(Dispatchers.IO) {
        try { f() } catch (e: Exception) { ui { alert("Error Occurred", e.message ?: "Unknown error") } }
    }

    fun lp(w: Int = -2, hh: Int = -2, wt: Float = 0f, m: Int = 0) = LinearLayout.LayoutParams(w, hh, wt).apply { setMargins(dp(m), dp(m), dp(m), dp(m)) }
    fun box(fill: Int, stroke: Int, r: Int) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(r).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    // list items fade + slide up with a small stagger
    fun add(l: LinearLayout, v: View) {
        l.addView(v, lp(-1, -2).apply { bottomMargin = dp(10) })
        v.alpha = 0f; v.translationY = dp(20).toFloat()
        v.animate().alpha(1f).translationY(0f).setDuration(300)
            .setStartDelay(minOf(l.childCount, 10) * 35L)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    // ---------- text and small widgets ----------
    fun tvc(t: String, s: Int = 14, bold: Boolean = false, c: Int) = TextView(this).apply {
        text = t; textSize = s.toFloat(); setTextColor(c)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    fun tv(t: String, s: Int = 14, bold: Boolean = false, c: Int = R.color.fg) = tvc(t, s, bold, col(c))

    fun mono(t: String, s: Float = 12f, c: Int) = TextView(this).apply {
        text = t; textSize = s; typeface = Typeface.MONOSPACE; setTextColor(c)
    }

    // small rounded label, e.g. Private, M, FAILED
    fun chip(t: String, c: Int) = tvc(t, 11, true, c).apply {
        background = box(withAlpha(c, 38), 0, 20)
        setPadding(dp(8), dp(2), dp(8), dp(2)); gravity = Gravity.CENTER
    }

    fun dot(c: Int, size: Int = 8) = View(this).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
        layoutParams = lp(dp(size), dp(size)).apply { rightMargin = dp(6) }
    }

    fun space(h: Int) = View(this).apply { layoutParams = lp(-1, dp(h)) }

    // primary button
    fun btn(t: String, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; textSize = 13f; setTextColor(-1)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0; stateListAnimator = null
        setPadding(dp(16), dp(10), dp(16), dp(10))
        background = box(accent, 0, 12)
        layoutParams = lp(-2, -2, 0f, 0).apply { setMargins(dp(4), 0, dp(4), 0) }
        press(this)
        setOnClickListener { f() }
    }

    // tonal button
    fun ghost(t: String, c: Int = 0, f: () -> Unit) = Button(this).apply {
        val cc = if (c == 0) accent else c
        text = t; isAllCaps = false; textSize = 13f; setTextColor(cc)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0; stateListAnimator = null
        setPadding(dp(14), dp(9), dp(14), dp(9))
        background = box(withAlpha(cc, 34), 0, 12)
        layoutParams = lp(-2, -2, 0f, 0).apply { setMargins(dp(4), 0, dp(4), 0) }
        press(this)
        setOnClickListener { f() }
    }

    fun smallBtn(t: String, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; textSize = 12f; setTextColor(-1)
        minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0; stateListAnimator = null
        setPadding(dp(12), dp(6), dp(12), dp(6))
        background = box(accent, 0, 10)
        layoutParams = lp(-2, -2, 0f, 0).apply { setMargins(dp(3), 0, dp(3), 0) }
        press(this)
        setOnClickListener { f() }
    }

    // vector icon tinted at runtime
    fun icon(res: Int, size: Int = 20, c: Int = col(R.color.fg)) = ImageView(this).apply {
        setImageResource(res); setColorFilter(c)
        layoutParams = lp(dp(size), dp(size))
    }

    // round icon button
    fun iconBtn(res: Int, f: () -> Unit) = FrameLayout(this).apply {
        background = box(col(R.color.card), col(R.color.stroke), 20)
        addView(icon(res, 20), FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
        layoutParams = lp(dp(40), dp(40)).apply { setMargins(dp(3), 0, dp(3), 0) }
        press(this)
        setOnClickListener { f() }
    }

    fun dots(f: () -> Unit) = icon(R.drawable.ic_more, 22, col(R.color.muted)).apply {
        setPadding(dp(6), dp(6), dp(2), dp(6)); layoutParams = lp(dp(30), dp(34)); setOnClickListener { f() }
    }

    fun card() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL; background = box(col(R.color.card), col(R.color.stroke), 16)
        setPadding(dp(14), dp(12), dp(12), dp(12))
        press(this, 0.98f)
    }

    fun bar(vararg v: View) = HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        addView(LinearLayout(this@MainActivity).apply { v.forEach { addView(it) } })
    }

    fun flat(t: String, f: () -> Unit) = TextView(this).apply {
        text = t; textSize = 14f; setTextColor(col(R.color.muted)); typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(dp(14), dp(8), dp(14), dp(8)); setOnClickListener { f() }
    }

    fun field(hint: String = "", init: String = "", single: Boolean = true) = EditText(this).apply {
        this.hint = hint; setText(init); if (single) setSingleLine()
        setTextColor(col(R.color.fg)); setHintTextColor(col(R.color.muted)); textSize = 15f
        setPadding(dp(14), dp(12), dp(14), dp(12)); background = box(col(R.color.bg), col(R.color.stroke), 12)
    }

    // row of pill choices; the callback gets the index that was tapped
    fun segment(opts: List<String>, sel: Int, onSel: (Int) -> Unit): View {
        val row = LinearLayout(this)
        val cells = ArrayList<TextView>()
        fun paint(s: Int) {
            cells.forEachIndexed { i, c ->
                val on = i == s
                c.setTextColor(if (on) -1 else col(R.color.muted))
                c.background = if (on) box(accent, 0, 20) else box(col(R.color.card), col(R.color.stroke), 20)
            }
        }
        opts.forEachIndexed { i, o ->
            val c = tv(o, 13, true).apply { setPadding(dp(14), dp(7), dp(14), dp(7)); setOnClickListener { paint(i); onSel(i) } }
            cells.add(c); row.addView(c, lp(-2, -2).apply { rightMargin = dp(8) })
        }
        paint(sel)
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }
    }

    // ---------- sheets ----------
    fun dlg(title: String, v: View?, ok: String?, cancel: String? = "Cancel", wide: Boolean = false, onOk: () -> Unit = {}): Dialog {
        val d = Dialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val r24 = dp(24).toFloat()
        val b = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(col(R.color.card)); cornerRadii = floatArrayOf(r24, r24, r24, r24, 0f, 0f, 0f, 0f) }
            setPadding(dp(22), dp(12), dp(22), dp(18))
        }
        b.addView(View(this).apply { background = box(col(R.color.stroke), 0, 3) },
            lp(dp(40), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(16) })
        b.addView(tv(title, 19, true).apply { setPadding(0, 0, 0, dp(12)) })
        if (v != null) b.addView(v, if (wide) lp(-1, 0, 1f) else lp(-1, -2))
        val r = LinearLayout(this).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL; setPadding(0, dp(16), 0, 0) }
        if (cancel != null) r.addView(flat(cancel) { d.dismiss() })
        if (ok != null) r.addView(btn(ok) { d.dismiss(); onOk() })
        b.addView(r); d.setContentView(b)
        d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        d.window?.setGravity(Gravity.BOTTOM)
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val m = resources.displayMetrics
        d.window?.setLayout(-1, if (wide) (m.heightPixels * 0.85).toInt() else -2)
        d.show()
        b.translationY = dp(80).toFloat(); b.alpha = 0f
        b.animate().translationY(0f).alpha(1f).setDuration(240).setInterpolator(DecelerateInterpolator(1.5f)).start()
        return d
    }

    fun alert(title: String, msg: String) = ui {
        dlg(title, tv(msg, 14, false, R.color.muted).apply { setTextIsSelectable(true) }, "OK", null) {}
    }

    fun menuDlg(title: String, names: List<String>, pick: (Int) -> Unit) {
        var d: Dialog? = null
        val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        names.forEachIndexed { i, n ->
            v.addView(tv(n, 16, false).apply {
                setPadding(dp(4), dp(14), dp(4), dp(14))
                setOnClickListener { d?.dismiss(); pick(i) }
            }, lp(-1, -2))
            if (i < names.size - 1) v.addView(View(this).apply { setBackgroundColor(col(R.color.stroke)) }, lp(-1, 1))
        }
        d = dlg(title, v, null, "Close")
    }

    fun ask(t: String, init: String = "", hint: String = "", f: (String) -> Unit) {
        val e = field(hint, init).apply { requestFocus() }
        dlg(t, e, "OK") { f(e.text.toString().trim()) }
    }

    // ---------- pages ----------
    // pull = true wraps the list in a PullLayout (pull-to-refresh); the instance is kept in lastPull
    fun page(t: String, act: View? = null, d: Int = 0, pull: Boolean = false, sub: String? = null, tab: Int = -1, back: (() -> Unit)? = null): LinearLayout {
        onBack = null; root.removeAllViews(); root.gravity = Gravity.TOP; themeBg()
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(if (back != null) 10 else 20), dp(14), dp(16), dp(10)) }
        if (back != null) top.addView(iconBtn(R.drawable.ic_back) { back() }, lp(dp(40), dp(40)).apply { rightMargin = dp(8) })
        val tcol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tcol.addView(tv(t, if (back != null) 20 else 26, true).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.END })
        if (sub != null) tcol.addView(tv(sub, 12, false, R.color.muted).apply { setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE })
        top.addView(tcol, lp(0, -2, 1f))
        if (act != null) top.addView(act)
        root.addView(top)
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(2), dp(16), dp(20)) }
        if (pull) {
            val pl = PullLayout(this)
            pl.setContent(l)
            lastPull = pl
            root.addView(pl, lp(-1, 0, 1f))
        } else {
            lastPull = null
            root.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(l) }, lp(-1, 0, 1f))
        }
        if (tab >= 0) root.addView(bottomNav(tab))
        anim(d)
        return l
    }

    // thin bottom bar: icons only, the selected tab shows its name in an accent pill
    fun bottomNav(sel: Int): View {
        val bar = LinearLayout(this).apply {
            tag = "nav"; gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), dp(8))
            background = box(col(R.color.card), col(R.color.stroke), 0)
            elevation = dp(6).toFloat()
        }
        val items = listOf(R.drawable.ic_repos to "Repos", R.drawable.ic_bolt to "Builds", R.drawable.ic_settings to "Settings")
        items.forEachIndexed { i, (g, n) ->
            val on = i == sel
            val c = if (on) accent else col(R.color.muted)
            val cell = LinearLayout(this).apply {
                gravity = Gravity.CENTER; setPadding(dp(12), dp(8), dp(12), dp(8))
                if (on) background = box(withAlpha(accent, 34), 0, 20)
                addView(icon(g, 20, c))
                if (on) addView(tvc(n, 12, true, c).apply { setPadding(dp(6), 0, 0, 0) })
                press(this, 0.92f)
                setOnClickListener {
                    if (!on) { live++; when (i) { 0 -> repos(); 1 -> builds(); else -> settings() } }
                }
            }
            bar.addView(cell, lp(0, dp(46), 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        return bar
    }

    fun center(title: String, msg: String): LinearLayout {
        onBack = null; root.removeAllViews(); root.gravity = Gravity.CENTER; themeBg()
        val b = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = box(col(R.color.card), col(R.color.stroke), 24); setPadding(dp(24), dp(30), dp(24), dp(30))
        }
        b.addView(tvc("G", 30, true, -1).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(accent, col(R.color.p2))).apply { cornerRadius = dp(20).toFloat() }
        }, lp(dp(64), dp(64)).apply { bottomMargin = dp(18) })
        b.addView(tv(title, 22, true))
        b.addView(tv(msg, 14, false, R.color.muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(22)) })
        root.addView(b, lp(-1, -2, 0f, 16))
        anim(0)
        return b
    }

    // friendly empty state
    fun empty(l: LinearLayout, glyph: Int, title: String, msg: String) {
        val b = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(20), dp(40), dp(20), dp(40)) }
        b.addView(icon(glyph, 40, col(R.color.muted)))
        b.addView(tv(title, 17, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(4)) })
        b.addView(tv(msg, 13, false, R.color.muted).apply { gravity = Gravity.CENTER })
        l.addView(b, lp(-1, -2))
    }

    // ---------- effects ----------
    fun buzz(ms: Long) {
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(ms)
        }
    }

    fun shake(v: View) {
        val a = dp(12).toFloat(); val b = dp(7).toFloat(); val c = dp(3).toFloat()
        ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0f, -a, a, -b, b, -c, c, 0f).apply { duration = 520; start() }
    }

    // infinite alpha pulse; the animator is returned so the caller can stop it
    fun pulse(v: View, period: Long, lo: Float): ObjectAnimator {
        val a = ObjectAnimator.ofFloat(v, View.ALPHA, 1f, lo)
        a.duration = period / 2
        a.repeatCount = ObjectAnimator.INFINITE
        a.repeatMode = ObjectAnimator.REVERSE
        a.interpolator = AccelerateDecelerateInterpolator()
        a.start()
        if (Build.VERSION.SDK_INT >= 26) a.currentPlayTime = System.currentTimeMillis() % period
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) {}
            override fun onViewDetachedFromWindow(x: View) { a.cancel() }
        })
        return a
    }

    // run / job / step state: running, queued, success, failure, cancelled, skipped
    fun stateOf(status: String, concl: String): String = when {
        status == "in_progress" -> "running"
        status == "queued" || status == "waiting" || status == "pending" || status == "requested" -> "queued"
        concl == "success" -> "success"
        concl == "failure" || concl == "timed_out" || concl == "startup_failure" -> "failure"
        concl == "cancelled" -> "cancelled"
        else -> "skipped"
    }
    fun stateColor(s: String) = when (s) {
        "running" -> col(R.color.warn); "success" -> col(R.color.ok); "failure" -> col(R.color.bad)
        else -> col(R.color.muted)
    }
    fun stateLabel(s: String) = when (s) {
        "running" -> "RUNNING"; "success" -> "PASSED"; "failure" -> "FAILED"
        "queued" -> "QUEUED"; "cancelled" -> "CANCELLED"; else -> "SKIPPED"
    }
    fun stateIcon(s: String) = when (s) {
        "running" -> R.drawable.ic_dot; "success" -> R.drawable.ic_check; "failure" -> R.drawable.ic_close
        "queued" -> R.drawable.ic_ring; else -> R.drawable.ic_dash
    }
    fun stateView(s: String, size: Int = 18) = icon(stateIcon(s), size, stateColor(s))

    // bottom toast that slides up, waits, then slides away
    fun slideToast(parent: FrameLayout, msg: String) {
        val t = TextView(this).apply {
            text = msg; textSize = 13f; setTextColor(-1)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = box(col(R.color.ok), 0, 20)
            setPadding(dp(16), dp(9), dp(16), dp(9))
        }
        parent.addView(t, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(20) })
        val off = dp(90).toFloat()
        t.translationY = off; t.alpha = 0f
        t.animate().translationY(0f).alpha(1f).setDuration(260).setInterpolator(DecelerateInterpolator()).withEndAction {
            h.postDelayed({
                t.animate().translationY(off).alpha(0f).setDuration(260).withEndAction { parent.removeView(t) }.start()
            }, 1100L)
        }.start()
    }

    fun copyText(label: String, text: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText(label, text))
        toast("Copied: $label")
    }

    // ---------- lifecycle ----------
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        accent = ui2.getInt("accent", col(R.color.p1)); spinnerColor = accent
        bars()
        window.statusBarColor = 0; window.navigationBarColor = 0
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(col(R.color.bg))
            setOnApplyWindowInsetsListener { v, i ->
                v.setPadding(0, i.systemWindowInsetTop, 0, i.systemWindowInsetBottom); i
            }
        }
        setContentView(root)
        // system back: a screen's own back action first, otherwise the default (leave the app)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val b = onBack
                if (b != null) {
                    b()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
    }
    override fun onResume() { super.onResume(); if (root.childCount == 0 || !granted()) start() }
    override fun onRequestPermissionsResult(c: Int, p: Array<String>, g: IntArray) { start() }

    fun granted() = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun start() {
        if (!granted()) {
            val b = center("Storage access", "Git Action Build needs storage access to create and manage the GitActonBuild folder on your device.")
            b.addView(btn("Allow access") {
                if (Build.VERSION.SDK_INT >= 30) startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                else requestPermissions(arrayOf("android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.READ_EXTERNAL_STORAGE"), 1)
            })
        } else { base.mkdirs(); askNotificationPermission(); if (tok.isEmpty()) tokenScreen() else repos() }
    }

    // Pass / fail notification for a finished build. Tapping it opens the app.
    @Suppress("DEPRECATION")
    fun notifyBuild(repoName: String, ok: Boolean, detail: String = "") {
        if (!ui2.getBoolean("notify", true)) return
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("builds", "Builds", NotificationManager.IMPORTANCE_DEFAULT))
            Notification.Builder(this, "builds")
        } else {
            Notification.Builder(this)
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = builder
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(if (ok) "Build passed" else "Build failed")
            .setContentText(if (detail.isEmpty()) repoName else "$repoName  \u2022  $detail")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(repoName.hashCode(), n)
        } catch (e: SecurityException) {
            Log.w("GAB", "Notification blocked", e)
        }
    }

    // Android 13+ asks for notification permission; asked once so it does not nag on every start
    fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        val prefs = getSharedPreferences("ui", 0)
        if (prefs.getBoolean("asked_notif", false)) return
        prefs.edit().putBoolean("asked_notif", true).apply()
        requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
    }

    fun tokenScreen() {
        val b = center("Connect GitHub", "Paste a personal access token with repo and workflow scopes. It is stored encrypted on this device.")
        if (tok.isNotEmpty()) onBack = { settings() }   // changing the token: back goes to Settings
        val e = field("ghp_...")
        b.addView(e, lp(-1, -2).apply { bottomMargin = dp(16) })
        b.addView(btn("Connect") {
            val t = e.text.toString().trim()
            if (t.isEmpty()) return@btn
            sp.edit().putString("t", t).apply()
            bg {
                try {
                    userLogin = JSONObject(api("GET", "/user")).getString("login")
                    ui { repos() }
                } catch (ex: Exception) {
                    sp.edit().remove("t").apply()
                    ui { toast("GitHub rejected this token") }
                }
            }
        })
        b.addView(flat("Create a token on GitHub") { openUrl("https://github.com/settings/tokens/new?scopes=repo,workflow&description=GitActionBuild") })
    }

    override fun onActivityResult(rq: Int, rc: Int, d: Intent?) {
        super.onActivityResult(rq, rc, d)
        if (rq != 7 || rc != RESULT_OK || d == null) return
        val uris = ArrayList<Uri>()
        val cd = d.clipData
        if (cd != null) { for (i in 0 until cd.itemCount) uris.add(cd.getItemAt(i).uri) } else d.data?.let { uris.add(it) }
        bg {
            for (u in uris) {
                var n = "imported_" + System.currentTimeMillis()
                contentResolver.query(u, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) { val ix = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (ix >= 0) n = c.getString(ix) }
                }
                contentResolver.openInputStream(u)?.use { i -> File(pickDir, n).outputStream().use { i.copyTo(it) } }
            }
            ui { toast("Imported " + uris.size + " file(s)"); browse(pickRepo!!, pickDir!!) }
        }
    }

    // ---------- GitHub API ----------
    fun http(m: String, u: String, body: String? = null, accept: String = "application/vnd.github+json"): HttpURLConnection {
        val c = URL(if (u.startsWith("http")) u else "https://api.github.com$u").openConnection() as HttpURLConnection
        c.requestMethod = m
        c.setRequestProperty("Authorization", "Bearer $tok")
        c.setRequestProperty("Accept", accept)
        if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
        if (c.responseCode >= 400) throw Exception(c.responseCode.toString() + " " + c.errorStream?.bufferedReader()?.readText())
        return c
    }
    fun api(m: String, u: String, body: String? = null) = http(m, u, body).inputStream.bufferedReader().readText()

    fun meta(repo: File): List<String> {
        val m = File(repo, ".gab")
        if (!m.exists()) {
            val a = JSONArray(api("GET", "/user/repos?per_page=100"))
            var found = false
            for (i in 0 until a.length()) {
                val j = a.getJSONObject(i)
                if (j.getString("name").equals(repo.name, ignoreCase = true)) {
                    m.writeText(j.getString("full_name") + "\n" + j.getString("default_branch"))
                    found = true
                    break
                }
            }
            if (!found) throw Exception("Repository not found on GitHub. Push feature requires a valid connected repository.")
        }
        return m.readLines()
    }

    // cloned repositories: folder name to "owner/name"
    fun localRepos(): List<Pair<String, String>> =
        (base.listFiles() ?: emptyArray()).filter { it.isDirectory && File(it, ".gab").exists() }
            .sortedBy { it.name.lowercase() }
            .map { it.name to (File(it, ".gab").readLines().firstOrNull() ?: it.name) }
}
