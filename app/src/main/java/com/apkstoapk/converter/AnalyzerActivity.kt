package com.apkstoapk.converter

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.text.format.Formatter
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Shows detailed information about an installed app or an APK / APKS / XAPK file. */
class AnalyzerActivity : AppCompatActivity() {
    private lateinit var container: LinearLayout
    private var index = 0

    private class Report(
        val icon: Drawable?, val label: String, val pi: PackageInfo, val apkFiles: List<File>,
        val abis: Set<String>, val dexCount: Int, val entries: Int, val totalSize: Long, val sha: List<String>
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        findViewById<MaterialToolbar>(R.id.toolbar).apply { title = "APK Analyzer"; setNavigationOnClickListener { finish() } }
        findViewById<View>(R.id.recycler).visibility = View.GONE
        findViewById<View>(R.id.scroll).visibility = View.VISIBLE
        container = findViewById(R.id.container)
        val bar = LinearProgressIndicator(this).apply { isIndeterminate = true }
        container.addView(bar)

        lifecycleScope.launch {
            val rep = try { withContext(Dispatchers.IO) { analyze() } } catch (t: Throwable) { null }
            container.removeAllViews()
            if (rep == null) {
                findViewById<TextView>(R.id.empty).apply { text = "Could not read this APK"; visibility = View.VISIBLE }
            } else render(rep)
        }
    }

    private fun flags(): Int {
        var f = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or PackageManager.GET_META_DATA
        f = f or if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        return f
    }

    private fun analyze(): Report {
        val pm = packageManager
        val pkg = intent.getStringExtra("pkg")
        val apks = mutableListOf<File>()
        val pi: PackageInfo
        if (pkg != null) {
            pi = pm.getPackageInfo(pkg, flags())
            apks.add(File(pi.applicationInfo!!.sourceDir))
            pi.applicationInfo!!.splitSourceDirs?.forEach { apks.add(File(it)) }
        } else {
            val uri = intent.data ?: throw IllegalStateException("no input")
            val dir = File(cacheDir, "analyze").apply { deleteRecursively(); mkdirs() }
            val input = File(dir, "input.bin")
            contentResolver.openInputStream(uri)!!.use { i -> input.outputStream().use { i.copyTo(it) } }
            ZipFile(input).use { z ->
                if (z.getEntry("AndroidManifest.xml") != null) apks.add(input.renameToApk())
                else z.entries().toList().filter { !it.isDirectory && it.name.endsWith(".apk", true) }.forEach { e ->
                    val f = File(dir, e.name.substringAfterLast('/'))
                    z.getInputStream(e).use { i -> f.outputStream().use { i.copyTo(it) } }
                    apks.add(f)
                }
            }
            if (apks.isEmpty()) throw IllegalStateException("no apk")
            // base apk = the one that has a package name but no split name, else the largest
            val base = apks.firstOrNull { it.name.equals("base.apk", true) } ?: apks.maxBy { it.length() }
            apks.remove(base); apks.add(0, base)
            pi = pm.getPackageArchiveInfo(base.absolutePath, flags()) ?: throw IllegalStateException("parse failed")
            pi.applicationInfo?.let { it.sourceDir = base.absolutePath; it.publicSourceDir = base.absolutePath }
        }
        val abis = sortedSetOf<String>(); var dex = 0; var entries = 0
        apks.forEach { f ->
            try {
                ZipFile(f).use { z ->
                    z.entries().toList().forEach { e ->
                        entries++
                        if (e.name.startsWith("lib/")) e.name.split('/').getOrNull(1)?.let { abis.add(it) }
                        if (e.name.matches(Regex("classes\\d*\\.dex"))) dex++
                    }
                }
            } catch (_: Exception) {}
            Regex("config\\.(arm64_v8a|armeabi_v7a|x86_64|x86)").find(f.name)?.let { abis.add(it.groupValues[1].replace('_', '-')) }
        }
        val certs: List<ByteArray> = if (Build.VERSION.SDK_INT >= 28) {
            pi.signingInfo?.let { si -> (if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory)?.map { it.toByteArray() } }.orEmpty()
        } else @Suppress("DEPRECATION") pi.signatures?.map { it.toByteArray() }.orEmpty()
        val sha = certs.map { c -> MessageDigest.getInstance("SHA-256").digest(c).joinToString(":") { "%02X".format(it) } }
        val ai = pi.applicationInfo
        return Report(
            ai?.loadIcon(pm), ai?.loadLabel(pm)?.toString() ?: pi.packageName, pi, apks.toList(),
            abis, dex, entries, apks.sumOf { it.length() }, sha
        )
    }

    private fun File.renameToApk(): File { val t = File(parentFile, "base.apk"); renameTo(t); return t }

    private fun render(r: Report) {
        val pi = r.pi
        val head = LayoutInflater.from(this).inflate(R.layout.item_app, container, false)
        head.findViewById<ImageView>(R.id.icon).setImageDrawable(r.icon)
        head.findViewById<TextView>(R.id.name).text = r.label
        head.findViewById<TextView>(R.id.pkg).text = pi.packageName
        head.findViewById<TextView>(R.id.meta).text = "v${pi.versionName}  •  ${Formatter.formatShortFileSize(this, r.totalSize)}"
        head.findViewById<TextView>(R.id.badge).text = if (r.apkFiles.size > 1) "SPLIT ×${r.apkFiles.size}" else "APK"
        add(head)

        val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        val ai = pi.applicationInfo
        section("General")
        row(R.drawable.ic_info, "Version", "${pi.versionName} (code $code)")
        row(R.drawable.ic_cpu, "SDK", "Min ${ai?.minSdkVersion ?: "?"}  •  Target ${ai?.targetSdkVersion ?: "?"}")
        row(R.drawable.ic_cpu, "Native ABIs", if (r.abis.isEmpty()) "None (pure Java/Kotlin)" else r.abis.joinToString(", "))
        row(R.drawable.ic_code, "Dex files", "${r.dexCount} dex  •  ${r.entries} zip entries")
        if (pi.firstInstallTime > 0) row(R.drawable.ic_history, "Installed", DateFormat.format("dd MMM yyyy, HH:mm", pi.lastUpdateTime).toString())
        row(R.drawable.ic_layers, "APK files (${r.apkFiles.size})", r.apkFiles.joinToString("\n") {
            "${it.name}  ${Formatter.formatShortFileSize(this, it.length())}" })

        section("Components")
        listRow(R.drawable.ic_signature, "Permissions", pi.requestedPermissions?.toList().orEmpty())
        listRow(R.drawable.ic_apps, "Activities", pi.activities?.map { it.name }.orEmpty())
        listRow(R.drawable.ic_settings, "Services", pi.services?.map { it.name }.orEmpty())
        listRow(R.drawable.ic_share, "Receivers", pi.receivers?.map { it.name }.orEmpty())
        listRow(R.drawable.ic_folder, "Providers", pi.providers?.map { it.name }.orEmpty())

        section("Signature")
        if (r.sha.isEmpty()) row(R.drawable.ic_error, "Certificate", "Not signed / unavailable")
        r.sha.forEachIndexed { i, s -> row(R.drawable.ic_signature, "SHA-256 #${i + 1}", s) }
    }

    private fun section(title: String) {
        val tv = TextView(this)
        tv.text = title
        val t = TypedValue(); theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, t, true)
        tv.setTextColor(t.data); tv.textSize = 14f; tv.setTypeface(tv.typeface, Typeface.BOLD)
        val d = resources.displayMetrics.density
        tv.setPadding((20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt(), (4 * d).toInt())
        add(tv)
    }

    private fun row(icon: Int, title: String, summary: String, click: (() -> Unit)? = null) {
        val v = LayoutInflater.from(this).inflate(R.layout.item_setting, container, false)
        v.findViewById<ImageView>(R.id.icon).setImageResource(icon)
        v.findViewById<TextView>(R.id.title).text = title
        v.findViewById<TextView>(R.id.summary).apply { text = summary; setTextIsSelectable(click == null) }
        click?.let { c -> v.setOnClickListener { c() } }
        add(v)
    }

    private fun listRow(icon: Int, title: String, items: List<String>) {
        row(icon, "$title (${items.size})", if (items.isEmpty()) "None" else "Tap to view") {
            if (items.isNotEmpty()) MaterialAlertDialogBuilder(this).setTitle("$title (${items.size})")
                .setItems(items.sorted().map { it.substringAfterLast("android.permission.").let { s -> if (s != it) "★ $s" else it } }.toTypedArray(), null)
                .setPositiveButton("Close", null).show()
        }
    }

    private fun add(v: View) {
        container.addView(v)
        v.alpha = 0f; v.translationY = 30f
        v.animate().alpha(1f).translationY(0f).setStartDelay((index++ * 35L).coerceAtMost(600)).setDuration(300).start()
    }
}
