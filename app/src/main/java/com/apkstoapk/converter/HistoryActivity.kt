package com.apkstoapk.converter

import android.os.Bundle
import android.text.format.DateUtils
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.json.JSONObject

class HistoryActivity : AppCompatActivity() {
    private lateinit var recycler: RecyclerView
    private lateinit var empty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        val tb = findViewById<MaterialToolbar>(R.id.toolbar)
        tb.title = "Conversion History"
        tb.setNavigationOnClickListener { finish() }
        tb.inflateMenu(R.menu.menu_history)
        tb.setOnMenuItemClickListener {
            MaterialAlertDialogBuilder(this).setTitle("Clear history?")
                .setPositiveButton("Clear") { _, _ -> Prefs.clearHistory(); load() }
                .setNegativeButton("Cancel", null).show()
            true
        }
        recycler = findViewById(R.id.recycler)
        empty = findViewById(R.id.empty)
        recycler.layoutManager = LinearLayoutManager(this)
        load()
    }

    private fun load() {
        val items = Prefs.history()
        empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        recycler.adapter = Adapter(items)
        recycler.scheduleLayoutAnimation()
    }

    private class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val name: TextView = v.findViewById(R.id.name)
        val pkg: TextView = v.findViewById(R.id.pkg)
        val meta: TextView = v.findViewById(R.id.meta)
        val badge: TextView = v.findViewById(R.id.badge)
    }

    private inner class Adapter(val items: List<JSONObject>) : RecyclerView.Adapter<VH>() {
        override fun onCreateViewHolder(p: ViewGroup, t: Int) =
            VH(LayoutInflater.from(p.context).inflate(R.layout.item_app, p, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(h: VH, pos: Int) {
            val o = items[pos]
            h.icon.setImageResource(R.drawable.ic_layers)
            h.name.text = o.optString("label")
            h.pkg.text = o.optString("path")
            h.meta.text = Formatter.formatShortFileSize(this@HistoryActivity, o.optLong("size")) + "  •  " +
                DateUtils.getRelativeTimeSpanString(o.optLong("time"))
            h.badge.text = if (o.optBoolean("signed")) "SIGNED" else "UNSIGNED"
        }
    }
}
