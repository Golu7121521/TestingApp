package com.localhost.server

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/** Lists, creates and deletes the files that the server hosts from its www folder. */
class FileManagerActivity : Activity() {

    private lateinit var root: File
    private lateinit var info: TextView
    private lateinit var listView: ListView
    private lateinit var adapter: ArrayAdapter<String>
    private var files: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = wwwDirOf(this)

        val pad = dp(12)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        container.addView(TextView(this).apply {
            text = "Files (hosted)"
            textSize = 22f
            setTypeface(null, android.graphics.Typeface.BOLD)
        })

        info = TextView(this).apply { textSize = 13f; setPadding(0, dp(8), 0, dp(8)) }
        container.addView(info)

        container.addView(Button(this).apply {
            text = "New file"
            setOnClickListener { askNewFile() }
        })

        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, ArrayList<String>())
        listView = ListView(this).apply {
            this.adapter = this@FileManagerActivity.adapter
            setOnItemClickListener { _, _, pos, _ -> openEditor(files[pos]) }
            setOnItemLongClickListener { _, _, pos, _ ->
                confirmDelete(files[pos])
                true
            }
        }
        container.addView(listView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(container)
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        files = root.walkTopDown()
            .filter { it.isFile }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .sorted()
            .toList()
        adapter.clear()
        adapter.addAll(files)
        info.text = "Hosted at http://localhost:${ServerState.port}/<file path>\n" +
                "Tap a file to edit. Long-press to delete. index.html is served at the root URL."
    }

    private fun resolve(name: String): File? {
        if (name.isBlank()) return null
        val base = root.canonicalFile
        val target = File(base, name).canonicalFile
        return if (target.path.startsWith(base.path + File.separator)) target else null
    }

    private fun askNewFile() {
        val input = EditText(this).apply { hint = "e.g. index.html or api/data.json" }
        AlertDialog.Builder(this)
            .setTitle("New file")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim().trimStart('/')
                val file = resolve(name)
                if (file == null) {
                    Toast.makeText(this, "Invalid file name", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                file.parentFile?.mkdirs()
                if (!file.exists()) file.writeText("")
                openEditor(name)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDelete(name: String) {
        AlertDialog.Builder(this)
            .setTitle("Delete file?")
            .setMessage(name)
            .setPositiveButton("Delete") { _, _ ->
                resolve(name)?.delete()
                reload()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openEditor(name: String) {
        startActivity(Intent(this, EditFileActivity::class.java).putExtra("path", name))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
