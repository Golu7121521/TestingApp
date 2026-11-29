package com.apkstoapk.converter

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var drawer: DrawerLayout
    private lateinit var toolbar: MaterialToolbar
    private lateinit var recycler: RecyclerView
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var loading: CircularProgressIndicator
    private lateinit var emptyView: View
    private lateinit var fab: ExtendedFloatingActionButton
    private lateinit var nav: NavigationView
    private lateinit var adapter: AppAdapter
    private var signSwitch: MaterialSwitch? = null

    private var allApps: List<AppItem> = emptyList()
    private var query = ""
    private var filter = 0
    private var lastShowSystem = Prefs.showSystem

    private var pickMode = "convert"
    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        when (pickMode) {
            "decompile" -> chooseDecompile { m -> openConvert(fileUri = uri, mode = m) }
            "analyze" -> startActivity(Intent(this, AnalyzerActivity::class.java).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            else -> openConvert(fileUri = uri)
        }
    }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}
            Prefs.outputUri = uri.toString()
            updateHeader()
            snack("Output folder: ${Prefs.outputLabel()}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        drawer = findViewById(R.id.drawer_layout)
        toolbar = findViewById(R.id.toolbar)
        recycler = findViewById(R.id.recycler)
        swipe = findViewById(R.id.swipe)
        loading = findViewById(R.id.loading)
        emptyView = findViewById(R.id.empty_view)
        fab = findViewById(R.id.fab_pick)
        nav = findViewById(R.id.nav_view)

        setSupportActionBar(toolbar)
        val toggle = ActionBarDrawerToggle(this, drawer, toolbar, R.string.drawer_open, R.string.drawer_close)
        drawer.addDrawerListener(toggle)
        toggle.syncState()

        adapter = AppAdapter { showAppDialog(it) }
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter
        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy > 8 && fab.isExtended) fab.shrink() else if (dy < -8 && !fab.isExtended) fab.extend()
            }
        })

        swipe.setOnRefreshListener { loadApps() }
        fab.setOnClickListener { pickInput() }
        fab.alpha = 0f; fab.scaleX = 0.5f; fab.scaleY = 0.5f
        fab.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(300).setDuration(400)
            .setInterpolator(android.view.animation.OvershootInterpolator()).start()

        findViewById<ChipGroup>(R.id.chip_group).setOnCheckedStateChangeListener { _, ids ->
            filter = when (ids.firstOrNull()) { R.id.chip_split -> 1; R.id.chip_single -> 2; else -> 0 }
            applyFilter(true)
        }

        setupDrawer()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawer.isDrawerOpen(GravityCompat.START)) drawer.closeDrawer(GravityCompat.START)
                else { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
            }
        })

        loadApps()
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_VIEW && i.data != null) {
            val d = i.data!!
            i.data = null
            openConvert(fileUri = d)
        }
    }

    override fun onResume() {
        super.onResume()
        signSwitch?.isChecked = Prefs.signEnabled
        updateHeader()
        if (lastShowSystem != Prefs.showSystem) { lastShowSystem = Prefs.showSystem; loadApps() }
    }

    // ---------- drawer ----------

    private fun setupDrawer() {
        val signItem = nav.menu.findItem(R.id.nav_signature)
        signSwitch = signItem.actionView as? MaterialSwitch
        signSwitch?.isChecked = Prefs.signEnabled
        signSwitch?.setOnCheckedChangeListener { _, c ->
            Prefs.signEnabled = c
            snack(if (c) "APK signature enabled" else "APK signature disabled")
        }
        nav.setNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_signature -> { signSwitch?.toggle(); return@setNavigationItemSelectedListener true }
                R.id.nav_output -> outputDialog()
                R.id.nav_pick -> pickInput()
                R.id.nav_decompile -> pickInput("decompile")
                R.id.nav_analyzer -> pickInput("analyze")
                R.id.nav_projects -> FileBrowserActivity.open(this, File(filesDir, "decompiled").apply { mkdirs() }, "Decompiled Projects")
                R.id.nav_history -> startActivity(Intent(this, HistoryActivity::class.java))
                R.id.nav_settings -> startActivity(Intent(this, SettingsActivity::class.java))
                R.id.nav_about -> aboutDialog()
            }
            drawer.closeDrawer(GravityCompat.START)
            true
        }
        updateHeader()
    }

    private fun updateHeader() {
        if (nav.headerCount > 0)
            nav.getHeaderView(0).findViewById<TextView>(R.id.header_output).text = "Output: ${Prefs.outputLabel()}"
    }

    private fun outputDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Output Folder")
            .setIcon(R.drawable.ic_folder)
            .setMessage("Converted APKs are saved to:\n\n${Prefs.outputLabel()}")
            .setPositiveButton("Change") { _, _ -> pickFolder.launch(null) }
            .setNeutralButton("Reset to default") { _, _ ->
                Prefs.outputUri = null; updateHeader(); snack("Output folder reset to default")
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun aboutDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.app_name))
            .setIcon(R.mipmap.ic_launcher)
            .setMessage(
                "Version ${BuildConfig.VERSION_NAME}\n\n" +
                    "Convert split APK bundles (APKS, XAPK, APKM, ZIP) and installed split apps into a single installable APK.\n\n" +
                    "Merge engine: REAndroid ARSCLib (APKEditor)\nSigning: Android apksig"
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun pickInput(mode: String = "convert") {
        pickMode = mode
        pickFile.launch(arrayOf("application/octet-stream", "application/zip", "application/vnd.android.package-archive", "*/*"))
    }

    // ---------- options menu / search ----------

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        val sv = menu.findItem(R.id.action_search).actionView as SearchView
        sv.queryHint = getString(R.string.search_hint)
        sv.maxWidth = Int.MAX_VALUE
        sv.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(q: String?): Boolean { sv.clearFocus(); return true }
            override fun onQueryTextChange(q: String?): Boolean { query = q.orEmpty(); applyFilter(false); return true }
        })
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_refresh -> { swipe.isRefreshing = true; loadApps() }
            R.id.action_sort -> MaterialAlertDialogBuilder(this)
                .setTitle("Sort by")
                .setSingleChoiceItems(arrayOf("Name", "Size", "Install date"), Prefs.sort) { d, w ->
                    Prefs.sort = w; applyFilter(true); d.dismiss()
                }.show()
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    // ---------- app list ----------

    private fun loadApps() {
        if (allApps.isEmpty()) loading.visibility = View.VISIBLE
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) {
                val pm = packageManager
                pm.getInstalledPackages(0).mapNotNull { pi ->
                    val ai = pi.applicationInfo ?: return@mapNotNull null
                    val sys = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0
                    if (sys && !Prefs.showSystem) return@mapNotNull null
                    if (pi.packageName == packageName) return@mapNotNull null
                    try {
                        var size = File(ai.sourceDir).length()
                        ai.splitSourceDirs?.forEach { size += File(it).length() }
                        AppItem(
                            ai.loadLabel(pm).toString(), pi.packageName, pi.versionName ?: "?",
                            ai.loadIcon(pm), ai.splitSourceDirs?.size ?: 0, size, sys, pi.firstInstallTime
                        )
                    } catch (_: Throwable) { null }
                }
            }
            allApps = list
            loading.visibility = View.GONE
            swipe.isRefreshing = false
            applyFilter(true)
        }
    }

    private fun applyFilter(animate: Boolean) {
        val q = query.trim().lowercase()
        var l = allApps.filter {
            (q.isEmpty() || it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q)) &&
                when (filter) { 1 -> it.splits > 0; 2 -> it.splits == 0; else -> true }
        }
        l = when (Prefs.sort) {
            1 -> l.sortedByDescending { it.size }
            2 -> l.sortedByDescending { it.installTime }
            else -> l.sortedBy { it.label.lowercase() }
        }
        if (animate) { adapter.resetAnimation(); adapter.submitList(null) }
        adapter.submitList(l) { if (animate) recycler.scrollToPosition(0) }
        emptyView.visibility = if (l.isEmpty() && loading.visibility != View.VISIBLE) View.VISIBLE else View.GONE
        val splitCount = l.count { it.splits > 0 }
        toolbar.subtitle = "${l.size} apps  •  $splitCount split"
    }

    private fun showAppDialog(app: AppItem) {
        val split = app.splits > 0
        MaterialAlertDialogBuilder(this)
            .setIcon(app.icon)
            .setTitle(app.label)
            .setMessage(
                "Package: ${app.pkg}\nVersion: ${app.version}\nSize: ${Formatter.formatShortFileSize(this, app.size)}\n" +
                    "Type: " + if (split) "Split APK (base + ${app.splits} splits)" else "Single APK"
            )
            .setPositiveButton(if (split) "Convert to APK" else "Extract APK") { _, _ -> openConvert(pkg = app.pkg) }
            .setNeutralButton("More") { _, _ -> moreDialog(app) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun moreDialog(app: AppItem) {
        MaterialAlertDialogBuilder(this)
            .setTitle(app.label)
            .setItems(arrayOf("Decompile APK", "Analyze APK", "App info")) { _, w ->
                when (w) {
                    0 -> chooseDecompile { m -> openConvert(pkg = app.pkg, mode = m) }
                    1 -> startActivity(Intent(this, AnalyzerActivity::class.java).putExtra("pkg", app.pkg))
                    else -> startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}")))
                }
            }.show()
    }

    private fun chooseDecompile(onPick: (String) -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Decompile mode")
            .setIcon(R.drawable.ic_code)
            .setItems(arrayOf("Full (resources XML + smali code)", "Resources only (XML, raw dex)")) { _, w ->
                onPick(if (w == 0) "full" else "res")
            }.show()
    }

    private fun openConvert(pkg: String? = null, fileUri: Uri? = null, mode: String = "convert") {
        val i = Intent(this, ConvertActivity::class.java).putExtra("mode", mode)
        if (pkg != null) i.putExtra("pkg", pkg)
        if (fileUri != null) { i.data = fileUri; i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        startActivity(i)
    }

    private fun snack(msg: String) = Snackbar.make(findViewById(R.id.recycler), msg, Snackbar.LENGTH_SHORT).show()
}
