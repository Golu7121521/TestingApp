package com.personal.moviebox

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("app", MODE_PRIVATE) }
    private var movies = listOf<Movie>()
    private lateinit var adapter: ArrayAdapter<String>
    private var job: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val search = EditText(this).apply { hint = "Movie ka naam"; isSingleLine = true }
        val go = Button(this).apply { text = "Search"; setOnClickListener { load(search.text.toString()) } }
        val add = Button(this).apply { text = "Addon jodo"; setOnClickListener { addAddon() } }
        val list = ListView(this)
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        list.adapter = adapter
        list.setOnItemClickListener { _, _, i, _ -> openSources(movies[i]) }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            listOf(search, go, add, list).forEach { addView(it) }
        })
        load("")
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun <T> io(block: () -> T, done: (T) -> Unit) {
        job?.cancel()
        job = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(block) }
            result.onSuccess(done).onFailure { toast("Network error: ${it.message}") }
        }
    }

    private fun load(query: String) = io({ Api.movies(query) }) { found ->
        movies = found
        adapter.clear()
        adapter.addAll(found.map { it.title })
        if (found.isEmpty()) toast("Kuch nahi mila")
    }

    private fun addAddon() {
        val input = EditText(this).apply { hint = "https://.../manifest.json" }
        AlertDialog.Builder(this).setTitle("Addon URL").setView(input)
            .setPositiveButton("Save") { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http")) save(addons() + url) else toast("URL galat hai")
            }
            .setNeutralButton("Sab hatao") { _, _ -> save(emptySet()) }
            .show()
    }

    private fun addons(): Set<String> = prefs.getStringSet("addons", emptySet())!!.toSet()
    private fun save(set: Set<String>) = prefs.edit().putStringSet("addons", set).apply()

    private fun openSources(m: Movie) {
        if (addons().isEmpty()) return toast("Pehle addon jodo")
        toast("Sources la raha hoon...")
        io({ Api.sources(m.id, addons()) }) { s ->
            if (s.isEmpty()) return@io toast("Koi source nahi mila")
            AlertDialog.Builder(this).setTitle(m.title)
                .setItems(s.map { it.label }.toTypedArray()) { _, i ->
                    startActivity(Intent(this, PlayerActivity::class.java)
                        .putExtra("url", s[i].url)
                        .putExtra("magnet", s[i].magnet)
                        .putExtra("idx", s[i].fileIdx)
                        .putExtra("headers", s[i].headers))
                }.show()
        }
    }
}
