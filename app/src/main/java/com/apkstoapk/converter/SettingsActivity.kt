package com.apkstoapk.converter

import android.content.Intent
import android.os.Bundle
import android.text.format.Formatter
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import java.io.File

class SettingsActivity : AppCompatActivity() {
    private lateinit var container: LinearLayout
    private var index = 0

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}
            Prefs.outputUri = uri.toString()
            build()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        findViewById<MaterialToolbar>(R.id.toolbar).apply { title = "Settings"; setNavigationOnClickListener { finish() } }
        findViewById<View>(R.id.recycler).visibility = View.GONE
        findViewById<View>(R.id.scroll).visibility = View.VISIBLE
        container = findViewById(R.id.container)
        build()
    }

    private fun build() {
        container.removeAllViews(); index = 0
        section("Appearance")
        row(R.drawable.ic_palette, "Theme", arrayOf("System default", "Light", "Dark")[Prefs.theme]) {
            MaterialAlertDialogBuilder(this).setTitle("Theme")
                .setSingleChoiceItems(arrayOf("System default", "Light", "Dark"), Prefs.theme) { d, w ->
                    Prefs.theme = w; d.dismiss(); App.applyTheme(); build()
                }.show()
        }
        toggle(R.drawable.ic_palette, "Dynamic colors", "Use wallpaper colors (Android 12+). Restart app to apply",
            Prefs.dynamicColors) { Prefs.dynamicColors = it }

        section("Conversion")
        toggle(R.drawable.ic_signature, "Sign output APK", "Sign merged APK (v1+v2+v3) so it can be installed",
            Prefs.signEnabled) { Prefs.signEnabled = it }
        toggle(R.drawable.ic_cpu, "Device ABI only", "Skip native library splits for other CPU architectures",
            Prefs.deviceAbiOnly) { Prefs.deviceAbiOnly = it }
        toggle(R.drawable.ic_install, "Open installer when done", "Launch the installer automatically after conversion",
            Prefs.autoInstall) { Prefs.autoInstall = it }
        toggle(R.drawable.ic_sort, "Verbose logs", "Show detailed logs from the merge engine",
            Prefs.verboseLogs) { Prefs.verboseLogs = it }
        toggle(R.drawable.ic_delete, "Delete temp files", "Remove working files after each conversion",
            Prefs.deleteTemp) { Prefs.deleteTemp = it }

        section("App list")
        toggle(R.drawable.ic_apps, "Show system apps", "Include pre-installed system apps in the list",
            Prefs.showSystem) { Prefs.showSystem = it }

        section("Storage")
        row(R.drawable.ic_folder, "Output folder", Prefs.outputLabel()) {
            MaterialAlertDialogBuilder(this).setTitle("Output folder").setMessage(Prefs.outputLabel())
                .setPositiveButton("Change") { _, _ -> pickFolder.launch(null) }
                .setNeutralButton("Reset to default") { _, _ -> Prefs.outputUri = null; build() }
                .setNegativeButton("Close", null).show()
        }
        row(R.drawable.ic_delete, "Clear cache", "Used: ${Formatter.formatShortFileSize(this, dirSize(cacheDir))}") {
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            build()
        }

        section("About")
        row(R.drawable.ic_info, "Version", BuildConfig.VERSION_NAME) {}
        row(R.drawable.ic_layers, "Merge engine", "REAndroid ARSCLib (APKEditor) • apksig") {}
    }

    private fun dirSize(f: File): Long = if (f.isFile) f.length() else f.listFiles()?.sumOf { dirSize(it) } ?: 0L

    private fun section(title: String) {
        val tv = TextView(this)
        tv.text = title
        val tv2 = TypedValue()
        theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv2, true)
        tv.setTextColor(tv2.data)
        tv.textSize = 14f
        tv.setTypeface(tv.typeface, android.graphics.Typeface.BOLD)
        val d = resources.displayMetrics.density
        tv.setPadding((20 * d).toInt(), (22 * d).toInt(), (20 * d).toInt(), (6 * d).toInt())
        add(tv)
    }

    private fun base(icon: Int, title: String, summary: String): View {
        val v = LayoutInflater.from(this).inflate(R.layout.item_setting, container, false)
        v.findViewById<ImageView>(R.id.icon).setImageResource(icon)
        v.findViewById<TextView>(R.id.title).text = title
        v.findViewById<TextView>(R.id.summary).text = summary
        return v
    }

    private fun row(icon: Int, title: String, summary: String, onClick: () -> Unit) {
        val v = base(icon, title, summary)
        v.setOnClickListener { onClick() }
        add(v)
    }

    private fun toggle(icon: Int, title: String, summary: String, value: Boolean, onChange: (Boolean) -> Unit) {
        val v = base(icon, title, summary)
        val sw = v.findViewById<MaterialSwitch>(R.id.sw)
        sw.visibility = View.VISIBLE
        sw.isChecked = value
        v.setOnClickListener { sw.isChecked = !sw.isChecked; onChange(sw.isChecked) }
        add(v)
    }

    private fun add(v: View) {
        container.addView(v)
        v.alpha = 0f; v.translationX = 60f
        v.animate().alpha(1f).translationX(0f).setStartDelay((index++ * 25L).coerceAtMost(500)).setDuration(300).start()
    }
}
