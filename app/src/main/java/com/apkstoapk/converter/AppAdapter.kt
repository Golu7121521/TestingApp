package com.apkstoapk.converter

import android.graphics.drawable.Drawable
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

data class AppItem(
    val label: String, val pkg: String, val version: String, val icon: Drawable,
    val splits: Int, val size: Long, val system: Boolean, val installTime: Long
)

class AppAdapter(private val onClick: (AppItem) -> Unit) : ListAdapter<AppItem, AppAdapter.VH>(DIFF) {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val name: TextView = v.findViewById(R.id.name)
        val pkg: TextView = v.findViewById(R.id.pkg)
        val meta: TextView = v.findViewById(R.id.meta)
        val badge: TextView = v.findViewById(R.id.badge)
    }

    private var lastAnimated = -1
    fun resetAnimation() { lastAnimated = -1 }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

    override fun onBindViewHolder(h: VH, position: Int) {
        val it = getItem(position)
        h.icon.setImageDrawable(it.icon)
        h.name.text = it.label
        h.pkg.text = it.pkg
        h.meta.text = "v${it.version}  •  ${Formatter.formatShortFileSize(h.itemView.context, it.size)}" +
            if (it.system) "  •  System" else ""
        if (it.splits > 0) {
            h.badge.visibility = View.VISIBLE
            h.badge.text = "SPLIT ×${it.splits + 1}"
        } else {
            h.badge.visibility = View.VISIBLE
            h.badge.text = "APK"
            h.badge.alpha = 0.6f
        }
        if (it.splits > 0) h.badge.alpha = 1f
        h.itemView.setOnClickListener { _ ->
            h.itemView.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80).withEndAction {
                h.itemView.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                onClick(it)
            }.start()
        }
        if (position > lastAnimated) {
            lastAnimated = position
            h.itemView.alpha = 0f
            h.itemView.translationY = 60f
            h.itemView.animate().alpha(1f).translationY(0f).setDuration(350)
                .setInterpolator(DecelerateInterpolator(2f)).start()
        } else {
            h.itemView.alpha = 1f; h.itemView.translationY = 0f
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<AppItem>() {
            override fun areItemsTheSame(a: AppItem, b: AppItem) = a.pkg == b.pkg
            override fun areContentsTheSame(a: AppItem, b: AppItem) =
                a.label == b.label && a.version == b.version && a.size == b.size && a.splits == b.splits
        }
    }
}
