package com.apkstoapk.converter

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Read-only code viewer with syntax highlighting, line numbers and search. */
class ViewerActivity : AppCompatActivity() {
    private lateinit var text: TextView
    private lateinit var scroll: ScrollView
    private var raw = ""
    private var base: CharSequence = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val f = File(intent.getStringExtra("path") ?: run { finish(); return })
        val d = resources.displayMetrics.density
        val rootL = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#0D1117")) }
        val tb = MaterialToolbar(this).apply {
            title = f.name; subtitle = f.parentFile?.name
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationOnClickListener { finish() }
        }
        setSupportActionBar(tb)
        val bar = LinearProgressIndicator(this).apply { isIndeterminate = true }
        text = TextView(this).apply {
            typeface = Typeface.MONOSPACE; textSize = 12f
            setTextColor(Color.parseColor("#C9D1D9")); setTextIsSelectable(true)
            setPadding((8 * d).toInt(), (8 * d).toInt(), (24 * d).toInt(), (48 * d).toInt())
        }
        scroll = ScrollView(this).apply { addView(HorizontalScrollView(this@ViewerActivity).apply { addView(text) }) }
        rootL.addView(tb); rootL.addView(bar)
        rootL.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(rootL)

        lifecycleScope.launch {
            val result = withContext(Dispatchers.Default) {
                val limit = 600 * 1024
                raw = if (f.length() > limit) f.inputStream().use { ins -> val b = ByteArray(limit); var n = 0; while (n < limit) { val r = ins.read(b, n, limit - n); if (r < 0) break; n += r }; String(b, 0, n) } + "\n\n… (file truncated)" else f.readText()
                highlight(raw, f.extension)
            }
            base = result
            text.text = result
            bar.visibility = View.GONE
            text.alpha = 0f; text.animate().alpha(1f).setDuration(300).start()
        }
    }

    private fun highlight(src: String, ext: String): CharSequence {
        val lines = src.split('\n')
        val width = lines.size.toString().length
        val sb = SpannableStringBuilder()
        val gutter = Color.parseColor("#484F58")
        val doColor = src.length < 300_000
        lines.forEachIndexed { i, line ->
            val ln = (i + 1).toString().padStart(width) + "  "
            val s = sb.length
            sb.append(ln); sb.setSpan(ForegroundColorSpan(gutter), s, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val ls = sb.length
            sb.append(line).append('\n')
            if (doColor) colorLine(sb, ls, line, ext)
        }
        return sb
    }

    private val smaliKw = Regex("^\\s*(\\.[a-z-]+|invoke-[a-z/-]+|const[a-z/-]*|move[a-z/-]*|return[a-z-]*|if-[a-z]+|goto[a-z/0-9]*|new-[a-z-]+|[ais](get|put)[a-z-]*|check-cast|throw)")
    private val strRx = Regex("\"(\\\\.|[^\"\\\\])*\"")
    private val tagRx = Regex("</?[A-Za-z_][\\w:.-]*|/?>")
    private val attrRx = Regex("\\s([\\w:.-]+)=")
    private val regRx = Regex("\\b[vp]\\d+\\b")
    private val typeRx = Regex("L[\\w/$]+;")

    private fun span(sb: SpannableStringBuilder, base: Int, r: IntRange, c: String) =
        sb.setSpan(ForegroundColorSpan(Color.parseColor(c)), base + r.first, base + r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

    private fun colorLine(sb: SpannableStringBuilder, base: Int, line: String, ext: String) {
        when (ext) {
            "xml", "html" -> {
                tagRx.findAll(line).forEach { span(sb, base, it.range, "#7EE787") }
                attrRx.findAll(line).forEach { span(sb, base, it.groups[1]!!.range, "#79C0FF") }
                strRx.findAll(line).forEach { span(sb, base, it.range, "#A5D6FF") }
            }
            "smali" -> {
                if (line.trimStart().startsWith("#")) { span(sb, base, line.indices, "#8B949E"); return }
                smaliKw.find(line)?.let { span(sb, base, it.groups[1]!!.range, "#FF7B72") }
                typeRx.findAll(line).forEach { span(sb, base, it.range, "#D2A8FF") }
                regRx.findAll(line).forEach { span(sb, base, it.range, "#FFA657") }
                strRx.findAll(line).forEach { span(sb, base, it.range, "#A5D6FF") }
            }
            "json" -> strRx.findAll(line).forEach { span(sb, base, it.range, "#A5D6FF") }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        val search = menu.add("Search").setIcon(R.drawable.ic_search)
        search.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS or MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW)
        val sv = SearchView(this); sv.queryHint = "Find in file"
        search.actionView = sv
        sv.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(q: String?): Boolean { find(q.orEmpty()); sv.clearFocus(); return true }
            override fun onQueryTextChange(q: String?): Boolean { if (q.isNullOrEmpty()) text.text = base; return true }
        })
        menu.add("Copy all").setIcon(R.drawable.ic_copy).setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.title == "Copy all") {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("code", raw))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show(); return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun find(q: String) {
        if (q.isEmpty()) return
        val sb = SpannableStringBuilder(base)
        val str = sb.toString()
        var idx = str.indexOf(q, ignoreCase = true); var first = -1; var count = 0
        while (idx >= 0 && count < 2000) {
            if (first < 0) first = idx
            sb.setSpan(BackgroundColorSpan(Color.parseColor("#9E6A03")), idx, idx + q.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            count++; idx = str.indexOf(q, idx + q.length, ignoreCase = true)
        }
        text.text = sb
        Toast.makeText(this, "$count match(es)", Toast.LENGTH_SHORT).show()
        if (first >= 0) text.post {
            text.layout?.let { scroll.smoothScrollTo(0, it.getLineTop(it.getLineForOffset(first))) }
        }
    }
}
