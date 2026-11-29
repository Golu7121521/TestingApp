package com.apkstoapk.converter

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File

class FileBrowserActivity : AppCompatActivity() {

    companion object {
        fun open(c: Context, dir: File, title: String? = null) {
            c.startActivity(Intent(c, FileBrowserActivity::class.java)
                .putExtra("root", dir.absolutePath).putExtra("title", title ?: dir.name))
        }
        val TEXT_EXT = setOf("xml", "smali", "json", "txt", "java", "kt", "properties", "html", "css", "js",
            "md", "yml", "yaml", "cfg", "pro", "gradle", "csv", "MF", "SF", "version")
    }

    private lateinit var root: File
    private lateinit var current: File
    private lateinit var toolbar: MaterialToolbar
    private lateinit var recycler: RecyclerView
    private lateinit var empty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        root = File(intent.getStringExtra("root") ?: filesDir.absolutePath)
        current = root
        toolbar = findViewById(R.id.toolbar)
        toolbar.title = intent.getStringExtra("title") ?: root.name
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        recycler = findViewById(R.id.recycler)
        empty = findViewById(R.id.empty)
        recycler.layoutManager = LinearLayoutManager(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (current != root) { current = current.parentFile ?: root; show(-1) } else finish()
            }
        })
        show(0)
    }

    private fun show(direction: Int) {
        val rel = current.relativeTo(root).path
        toolbar.subtitle = if (rel.isEmpty()) "/" else "/$rel"
        val list = current.listFiles()?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
        empty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        recycler.adapter = Adapter(list)
        recycler.translationX = if (direction >= 0) 120f else -120f
        recycler.alpha = 0f
        recycler.animate().translationX(0f).alpha(1f).setDuration(260).start()
    }

    private fun openFile(f: File) {
        val ext = f.extension
        if (ext in TEXT_EXT || ext.isEmpty() && f.length() < 512 * 1024) {
            startActivity(Intent(this, ViewerActivity::class.java).putExtra("path", f.absolutePath))
        } else {
            MaterialAlertDialogBuilder(this).setTitle(f.name)
                .setMessage("Size: ${Formatter.formatShortFileSize(this, f.length())}")
                .setPositiveButton("Open as text") { _, _ ->
                    startActivity(Intent(this, ViewerActivity::class.java).putExtra("path", f.absolutePath))
                }
                .setNeutralButton("Share") { _, _ -> share(f) }
                .setNegativeButton("Close", null).show()
        }
    }

    private fun share(f: File) {
        try {
            val tmp = File(cacheDir, "out/${f.name}").apply { parentFile?.mkdirs() }
            f.copyTo(tmp, true)
            val uri = FileProvider.getUriForFile(this, "$packageName.provider", tmp)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("*/*")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share"))
        } catch (_: Exception) {}
    }

    private fun dirInfo(f: File): String {
        val n = f.list()?.size ?: 0
        return "$n item${if (n == 1) "" else "s"}"
    }

    private inner class Adapter(val items: List<File>) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun onCreateViewHolder(p: ViewGroup, t: Int) =
            object : RecyclerView.ViewHolder(LayoutInflater.from(p.context).inflate(R.layout.item_setting, p, false)) {}

        override fun getItemCount() = items.size

        override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
            val f = items[pos]
            val v = h.itemView
            v.findViewById<ImageView>(R.id.icon).setImageResource(
                when {
                    f.isDirectory -> R.drawable.ic_folder
                    f.extension == "smali" || f.extension == "java" -> R.drawable.ic_code
                    else -> R.drawable.ic_file
                })
            v.findViewById<TextView>(R.id.title).text = f.name
            v.findViewById<TextView>(R.id.summary).text =
                if (f.isDirectory) dirInfo(f) else Formatter.formatShortFileSize(this@FileBrowserActivity, f.length())
            v.setOnClickListener {
                if (f.isDirectory) { current = f; show(1) } else openFile(f)
            }
            v.setOnLongClickListener {
                MaterialAlertDialogBuilder(this@FileBrowserActivity).setTitle("Delete ${f.name}?")
                    .setPositiveButton("Delete") { _, _ -> f.deleteRecursively(); show(0) }
                    .setNegativeButton("Cancel", null).show()
                true
            }
        }
    }
}
