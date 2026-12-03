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

// ---------- code editor (Sora Editor) ----------
// Colored plain text for every file (keywords, strings, numbers, comments, functions, types)
fun MainActivity.languageFor(f: File): Language = TextColorLanguage()

fun MainActivity.makeEditor(f: File, text: String, fontSp: Float, wrap: Boolean): CodeEditor {
    val dp = resources.displayMetrics.density
    val scheme = EditorColorScheme()
    scheme.setColor(EditorColorScheme.WHOLE_BACKGROUND, col(R.color.bg))
    scheme.setColor(EditorColorScheme.TEXT_NORMAL, col(R.color.fg))
    scheme.setColor(EditorColorScheme.LINE_NUMBER, col(R.color.muted))
    scheme.setColor(EditorColorScheme.LINE_NUMBER_PANEL, col(R.color.bg))
    scheme.setColor(EditorColorScheme.CURRENT_LINE, withAlpha(accent, 30))
    scheme.setColor(EditorColorScheme.KEYWORD, col(R.color.kw))
    scheme.setColor(EditorColorScheme.LITERAL, col(R.color.st))
    scheme.setColor(EditorColorScheme.COMMENT, col(R.color.cm))
    scheme.setColor(EditorColorScheme.ATTRIBUTE_VALUE, col(R.color.nu))
    scheme.setColor(EditorColorScheme.FUNCTION_NAME, col(R.color.fn))
    scheme.setColor(EditorColorScheme.ANNOTATION, col(R.color.ty))

    val ed = CodeEditor(this)
    ed.setColorScheme(scheme)
    ed.setTypefaceText(Typeface.MONOSPACE)
    ed.setTextSizePx(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, fontSp, resources.displayMetrics))
    ed.setLineSpacing(2f, 1.1f)
    ed.setLineNumberEnabled(true)
    ed.setHighlightCurrentLine(true)      // current line background
    ed.setHighlightCurrentBlock(true)     // current code block
    ed.setBlockLineEnabled(true)          // code block lines
    ed.setHighlightBracketPair(true)      // matching bracket pairs
    ed.setWordwrap(wrap)
    ed.setScalable(true)                  // pinch zoom
    ed.setScaleTextSizes(8f * dp, 40f * dp)
    ed.setNonPrintablePaintingFlags(
        CodeEditor.FLAG_DRAW_WHITESPACE_LEADING or CodeEditor.FLAG_DRAW_LINE_SEPARATOR or
            CodeEditor.FLAG_DRAW_WHITESPACE_IN_SELECTION or CodeEditor.FLAG_DRAW_SOFT_WRAP
    )
    ed.props.stickyScroll = true          // header lines of current block stay on top
    ed.props.autoIndent = true
    ed.getComponent(Magnifier::class.java).isEnabled = true
    ed.getComponent(EditorAutoCompletion::class.java).setEnabledAnimation(true)
    ed.setEditorLanguage(languageFor(f))
    ed.setText(text)
    return ed
}

fun MainActivity.edit(repo: File, dir: File, f: File) {
    if (f.length() > 400000) { alert("Error", "File is too large to edit"); return }
    var fontSp = ui2.getFloat("fontSp", 13f)
    var wrap = ui2.getBoolean("wrap", false)
    val ed = makeEditor(f, f.readText(), fontSp, wrap)
    val frame = FrameLayout(this).apply { layoutParams = lp(-1, 0, 1f) }
    // accent flash over the editor after save; the view does not take touches
    val flashView = View(this).apply { setBackgroundColor(col(R.color.ok)); alpha = 0f }
    frame.addView(ed, FrameLayout.LayoutParams(-1, -1))
    frame.addView(flashView, FrameLayout.LayoutParams(-1, -1))

    val status = tv("", 11, false, R.color.muted).apply { typeface = Typeface.MONOSPACE }
    fun updStatus() {
        try {
            status.text = "Ln " + (ed.cursor.leftLine + 1) + ", Col " + (ed.cursor.leftColumn + 1) + "   \u00B7   " + ed.text.lineCount + " lines"
        } catch (e: Exception) { }
    }

    // Unsaved-changes dot on the title, driven by Sora's event system
    var dirty = false
    var title: TextView? = null
    ed.subscribeAlways<ContentChangeEvent> {
        if (!dirty) {
            dirty = true
            title?.text = f.name + " \u2022"
            title?.setTextColor(col(R.color.warn))
        }
        updStatus()
    }
    ed.subscribeAlways<SelectionChangeEvent> { updStatus() }

    fun flashSave() {
        flashView.alpha = 0.18f
        flashView.animate().alpha(0f).setDuration(800).start()
    }
    fun markClean() {
        dirty = false
        title?.text = f.name
        title?.setTextColor(col(R.color.fg))
    }
    fun save() {
        f.writeText(ed.text.toString())
        markClean()
        flashSave()
        slideToast(frame, "Saved")
    }
    // leaving the file (back) saves unsaved changes
    fun autoSave() {
        if (dirty) {
            f.writeText(ed.text.toString())
            markClean()
        }
    }

    // ---- search and replace: Sora's own searcher (undo-friendly, highlights matches) ----
    val searchOpts = EditorSearcher.SearchOptions(
        EditorSearcher.SearchOptions.TYPE_NORMAL, true, RegexBackrefGrammar.DEFAULT
    )
    fun searchNext() {
        try { ed.searcher.gotoNext() } catch (e: IllegalStateException) { e.printStackTrace() }
    }

    root.removeAllViews(); root.gravity = Gravity.TOP; themeBg()
    onBack = { autoSave(); ed.release(); browse(repo, dir) }

    val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(8)) }
    top.addView(iconBtn(R.drawable.ic_back) { autoSave(); ed.release(); browse(repo, dir) }, lp(dp(40), dp(40)).apply { rightMargin = dp(6) })
    val titleView = tv(f.name, 16, true).apply {
        setSingleLine(); ellipsize = TextUtils.TruncateAt.MIDDLE; setPadding(0, 0, dp(8), 0)
    }
    title = titleView
    top.addView(titleView, lp(0, -2, 1f))

    val searchBox = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = box(col(R.color.card), col(R.color.stroke), 16)
        setPadding(dp(12), dp(12), dp(12), dp(12))
        layoutParams = FrameLayout.LayoutParams(-1, -2).apply { gravity = Gravity.TOP; setMargins(dp(10), dp(10), dp(10), dp(10)) }
        visibility = View.GONE
        elevation = dp(6).toFloat()
    }
    // scale from the top-right corner
    searchBox.addOnLayoutChangeListener { v, l, _, r, _, _, _, _, _ ->
        v.pivotX = (r - l) * 0.9f
        v.pivotY = 0f
    }
    val fInput = field("Find...", lastFind).apply {
        textSize = 13f
        layoutParams = lp(-1, -2).apply { bottomMargin = dp(6) }
        addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                lastFind = s?.toString() ?: ""
                if (lastFind.isEmpty()) ed.searcher.stopSearch()
                else ed.searcher.search(lastFind, searchOpts)
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }
    val rInput = field("Replace with...", lastReplace).apply {
        textSize = 13f
        layoutParams = lp(-1, -2).apply { bottomMargin = dp(10) }
        addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { lastReplace = s?.toString() ?: "" }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }
    searchBox.addView(fInput); searchBox.addView(rInput)

    // floating search: fades and scales in / out
    var searchOn = false
    fun setSearch(show: Boolean) {
        if (show == searchOn) return
        searchOn = show
        searchBox.animate().cancel()
        if (show) {
            searchBox.visibility = View.VISIBLE
            searchBox.alpha = 0f; searchBox.scaleX = 0.9f; searchBox.scaleY = 0.9f
            searchBox.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(200)
                .setInterpolator(DecelerateInterpolator()).start()
        } else {
            searchBox.animate().alpha(0f).scaleX(0.9f).scaleY(0.9f).setDuration(160)
                .withEndAction {
                    searchBox.visibility = View.GONE
                    searchBox.alpha = 1f; searchBox.scaleX = 1f; searchBox.scaleY = 1f
                }.start()
        }
    }
    val sBtnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
    sBtnRow.addView(smallBtn("Next") { searchNext() })
    sBtnRow.addView(smallBtn("Replace") {
        try { ed.searcher.replaceCurrentMatch(rInput.text.toString()) } catch (e: IllegalStateException) { e.printStackTrace() }
    })
    sBtnRow.addView(smallBtn("All") {
        try { ed.searcher.replaceAll(rInput.text.toString()) } catch (e: IllegalStateException) { e.printStackTrace() }
    })
    sBtnRow.addView(smallBtn("Close") {
        ed.searcher.stopSearch()
        setSearch(false)
    })
    searchBox.addView(sBtnRow)

    // top actions: undo, redo, save, overflow
    top.addView(iconBtn(R.drawable.ic_undo) { ed.undo() })
    top.addView(iconBtn(R.drawable.ic_redo) { ed.redo() })
    top.addView(btn("Save") { save() }, lp(-2, dp(40)).apply { leftMargin = dp(4) })
    top.addView(iconBtn(R.drawable.ic_more) {
        menuDlg(f.name, listOf(
            "Find & replace",
            if (wrap) "Word wrap: on" else "Word wrap: off",
            "Bigger text",
            "Smaller text",
            "Go to line",
            "Commit & push this file"
        )) { w ->
            when (w) {
                0 -> setSearch(!searchOn)
                1 -> { wrap = !wrap; ed.setWordwrap(wrap); ui2.edit().putBoolean("wrap", wrap).apply() }
                2, 3 -> {
                    fontSp = (fontSp + (if (w == 2) 1f else -1f)).coerceIn(8f, 28f)
                    ed.setTextSizePx(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, fontSp, resources.displayMetrics))
                    ui2.edit().putFloat("fontSp", fontSp).apply()
                }
                4 -> ask("Go to line", "", "line number") { s ->
                    val n = s.toIntOrNull()
                    if (n != null && n > 0) {
                        try { ed.setSelection(minOf(n, ed.text.lineCount) - 1, 0) } catch (e: Exception) { }
                    }
                }
                5 -> askCommit("Update " + f.relativeTo(repo).path) { m ->
                    save()
                    ed.release()
                    pushOne(repo, f, m)
                }
            }
        }
    })
    root.addView(top)

    frame.addView(searchBox)
    root.addView(frame)

    // status line + symbol keys (hard to reach on a phone keyboard)
    val info = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(6), dp(14), dp(4)) }
    info.addView(status, lp(0, -2, 1f))
    info.addView(chip(f.extension.ifEmpty { "txt" }.uppercase(), accent))
    root.addView(info)

    val keys = LinearLayout(this)
    val pairs = mapOf("{" to "{}", "(" to "()", "[" to "[]", "\"" to "\"\"", "'" to "''")
    val symbols = listOf("TAB", "{", "}", "(", ")", "[", "]", "<", ">", ";", ":", "=", "\"", "'", "/", "\\", "#", "$", "&", "|", "!", "?", "_", "-", "+", "*")
    for (sym in symbols) {
        val k = tv(sym, 14, true).apply {
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
            background = box(col(R.color.card), col(R.color.stroke), 8)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            press(this, 0.9f)
            setOnClickListener {
                val ins = if (sym == "TAB") "    " else (pairs[sym] ?: sym)
                val off = if (pairs.containsKey(sym)) 1 else ins.length
                ed.insertText(ins, off)
            }
        }
        keys.addView(k, lp(-2, -2).apply { setMargins(dp(3), 0, dp(3), 0) })
    }
    root.addView(HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false; setPadding(dp(8), dp(4), dp(8), dp(8)); addView(keys)
    })
    updStatus()
    anim(depthOf(repo, dir) + 1)
}
