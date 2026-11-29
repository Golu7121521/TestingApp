package com.apkstoapk.converter

import android.graphics.Color
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class LogAdapter : RecyclerView.Adapter<LogAdapter.VH>() {
    data class Line(val time: String, val level: Int, val msg: String)

    val items = ArrayList<Line>()
    private var lastAnimated = -1

    class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_log, parent, false) as TextView)

    override fun getItemCount() = items.size

    private fun color(l: Int) = when (l) {
        Level.SUCCESS -> Color.parseColor("#3FB950")
        Level.WARN -> Color.parseColor("#D29922")
        Level.ERROR -> Color.parseColor("#F85149")
        Level.STEP -> Color.parseColor("#58A6FF")
        Level.VERBOSE -> Color.parseColor("#8B949E")
        else -> Color.parseColor("#C9D1D9")
    }

    private fun prefix(l: Int) = when (l) {
        Level.SUCCESS -> "✔ "; Level.WARN -> "⚠ "; Level.ERROR -> "✖ "
        Level.STEP -> "➜ "; Level.VERBOSE -> "· "; else -> "• "
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val l = items[position]
        val sb = SpannableStringBuilder()
        sb.append("${l.time} ", ForegroundColorSpan(Color.parseColor("#6E7681")), 0)
        val start = sb.length
        sb.append(prefix(l.level) + l.msg)
        sb.setSpan(ForegroundColorSpan(color(l.level)), start, sb.length, 0)
        h.tv.text = sb
        if (position > lastAnimated) {
            lastAnimated = position
            h.tv.alpha = 0f
            h.tv.translationX = -80f
            h.tv.animate().alpha(1f).translationX(0f).setDuration(300)
                .setInterpolator(DecelerateInterpolator(1.8f)).start()
        } else {
            h.tv.alpha = 1f; h.tv.translationX = 0f
        }
    }

    fun add(line: Line) {
        items.add(line)
        notifyItemInserted(items.size - 1)
    }

    fun asText() = items.joinToString("\n") { "${it.time} ${prefix(it.level)}${it.msg}" }
}
