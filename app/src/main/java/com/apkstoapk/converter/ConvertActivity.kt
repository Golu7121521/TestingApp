package com.apkstoapk.converter

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ConvertActivity : AppCompatActivity(), Converter.Listener {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var ring: CircularProgressIndicator
    private lateinit var appIcon: ImageView
    private lateinit var appName: TextView
    private lateinit var status: TextView
    private lateinit var progress: LinearProgressIndicator
    private lateinit var percent: TextView
    private lateinit var logs: RecyclerView
    private lateinit var logCount: TextView
    private lateinit var resultCard: MaterialCardView

    private val logAdapter = LogAdapter()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var output: Converter.Output? = null
    private var baseStatus = "Starting"
    private var dots = 0
    private var mode = "convert"

    private val dotRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            dots = (dots + 1) % 4
            status.text = baseStatus + ".".repeat(dots)
            handler.postDelayed(this, 380)
        }
    }

    private val pulse = object : Runnable {
        override fun run() {
            if (!running) return
            appIcon.animate().scaleX(0.86f).scaleY(0.86f).setDuration(550).withEndAction {
                appIcon.animate().scaleX(1f).scaleY(1f).setDuration(550).start()
            }.start()
            handler.postDelayed(this, 1150)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_convert)
        toolbar = findViewById(R.id.toolbar)
        ring = findViewById(R.id.ring)
        appIcon = findViewById(R.id.app_icon)
        appName = findViewById(R.id.app_name)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        percent = findViewById(R.id.percent)
        logs = findViewById(R.id.logs)
        logCount = findViewById(R.id.log_count)
        resultCard = findViewById(R.id.result_card)

        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        toolbar.inflateMenu(R.menu.menu_convert)
        toolbar.setOnMenuItemClickListener {
            when (it.itemId) {
                R.id.action_copy_logs -> copyLogs()
                R.id.action_share_logs -> shareLogs()
            }
            true
        }

        logs.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        logs.adapter = logAdapter
        logs.itemAnimator = null

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (running) {
                    MaterialAlertDialogBuilder(this@ConvertActivity)
                        .setTitle("Conversion running")
                        .setMessage("Leaving now will stop showing progress. Leave anyway?")
                        .setPositiveButton("Leave") { _, _ -> finish() }
                        .setNegativeButton("Stay", null).show()
                } else finish()
            }
        })

        mode = intent.getStringExtra("mode") ?: "convert"
        if (mode != "convert") toolbar.title = "Decompiling"
        val pkg = intent.getStringExtra("pkg")
        val uri = intent.data
        val source: Converter.Source = when {
            pkg != null -> {
                try {
                    val ai = packageManager.getApplicationInfo(pkg, 0)
                    appIcon.setImageDrawable(ai.loadIcon(packageManager))
                    appName.text = ai.loadLabel(packageManager)
                } catch (_: Exception) { appName.text = pkg }
                Converter.Source.Installed(pkg)
            }
            uri != null -> {
                appName.text = DocumentFile.fromSingleUri(this, uri)?.name ?: "Selected file"
                Converter.Source.FromUri(uri)
            }
            else -> { finish(); return }
        }

        // entrance animation
        val header = findViewById<View>(R.id.header_card)
        header.alpha = 0f; header.translationY = -40f
        header.animate().alpha(1f).translationY(0f).setDuration(450).setInterpolator(OvershootInterpolator(1.2f)).start()

        start(source)
    }

    private fun start(source: Converter.Source) {
        running = true
        handler.post(dotRunnable)
        handler.post(pulse)
        log(Level.STEP, "APKS to APK v${BuildConfig.VERSION_NAME}")
        log(Level.INFO, "Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Build.SUPPORTED_ABIS.firstOrNull()}")
        log(Level.INFO, "Signature: ${if (Prefs.signEnabled) "ON" else "OFF"}  •  Output: ${Prefs.outputLabel()}")
        lifecycleScope.launch {
            try {
                val out = withContext(Dispatchers.IO) {
                    val c = Converter(applicationContext, this@ConvertActivity)
                    if (mode == "convert") c.run(source) else c.decompile(source, mode == "full")
                }
                onSuccess(out)
            } catch (t: Throwable) {
                onFail(t)
            }
        }
    }

    override fun log(level: Int, msg: String) {
        val line = LogAdapter.Line(timeFmt.format(Date()), level, msg)
        runOnUiThread {
            logAdapter.add(line)
            logs.smoothScrollToPosition(logAdapter.itemCount - 1)
            logCount.text = "${logAdapter.itemCount} lines"
        }
    }

    override fun progress(percent: Int, status: String) {
        runOnUiThread {
            progress.setProgressCompat(percent, true)
            this.percent.text = "$percent%"
            baseStatus = status
        }
    }

    private fun stopAnimations() {
        running = false
        handler.removeCallbacksAndMessages(null)
        ring.hide()
        appIcon.animate().scaleX(1f).scaleY(1f).setDuration(200).start()
    }

    private fun onSuccess(out: Converter.Output) {
        output = out
        stopAnimations()
        status.text = "Completed"
        toolbar.title = "Completed"
        progress.setProgressCompat(100, true)
        percent.text = "100%"
        showResult(true, out.name, "Saved to ${out.savedTo}")
        val folder = out.folder
        if (folder != null) {
            findViewById<MaterialButton>(R.id.btn_install).apply {
                text = "Browse"; setIconResource(R.drawable.ic_folder)
                setOnClickListener { FileBrowserActivity.open(this@ConvertActivity, folder) }
            }
            findViewById<MaterialButton>(R.id.btn_share).setOnClickListener { share(out.file, "application/zip") }
            return
        }
        findViewById<MaterialButton>(R.id.btn_install).apply {
            isEnabled = out.signed
            setOnClickListener { install(out.file) }
        }
        findViewById<MaterialButton>(R.id.btn_share).setOnClickListener { share(out.file) }
        if (Prefs.autoInstall && out.signed) handler.postDelayed({ install(out.file) }, 700)
    }

    private fun onFail(t: Throwable) {
        stopAnimations()
        log(Level.ERROR, "Conversion failed: ${t.javaClass.simpleName}: ${t.message}")
        t.stackTrace.take(6).forEach { log(Level.VERBOSE, "   at $it") }
        status.text = "Failed"
        toolbar.title = "Failed"
        showResult(false, "Conversion failed", t.message ?: t.javaClass.simpleName)
        findViewById<MaterialButton>(R.id.btn_install).visibility = View.GONE
        findViewById<MaterialButton>(R.id.btn_share).apply {
            text = "Share logs"; setOnClickListener { shareLogs() }
        }
    }

    private fun showResult(ok: Boolean, title: String, sub: String) {
        val color = ContextCompat.getColor(this, if (ok) R.color.ok else R.color.fail)
        val icon = findViewById<ImageView>(R.id.result_icon)
        icon.setImageResource(if (ok) R.drawable.ic_check else R.drawable.ic_error)
        icon.imageTintList = ColorStateList.valueOf(color)
        resultCard.strokeColor = color
        resultCard.strokeWidth = (2 * resources.displayMetrics.density).toInt()
        findViewById<TextView>(R.id.result_title).text = title
        findViewById<TextView>(R.id.result_sub).text = sub
        findViewById<MaterialButton>(R.id.btn_done).setOnClickListener { finish() }

        resultCard.visibility = View.VISIBLE
        resultCard.alpha = 0f; resultCard.translationY = 200f
        resultCard.animate().alpha(1f).translationY(0f).setDuration(500)
            .setInterpolator(OvershootInterpolator(1.1f)).start()
        icon.scaleX = 0f; icon.scaleY = 0f; icon.rotation = -90f
        icon.animate().scaleX(1f).scaleY(1f).rotation(0f).setStartDelay(250).setDuration(500)
            .setInterpolator(OvershootInterpolator(2.5f)).start()
    }

    private fun install(f: File) {
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow \"Install unknown apps\" for this app", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.provider", f)
        startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun share(f: File, mime: String = "application/vnd.android.package-archive") {
        val uri = FileProvider.getUriForFile(this, "$packageName.provider", f)
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType(mime)
                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                "Share"
            )
        )
    }

    private fun copyLogs() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("logs", logAdapter.asText()))
        Toast.makeText(this, "Logs copied", Toast.LENGTH_SHORT).show()
    }

    private fun shareLogs() {
        startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, logAdapter.asText()), "Share logs"
        ))
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
