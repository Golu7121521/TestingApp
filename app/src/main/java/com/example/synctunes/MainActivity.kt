package com.example.synctunes

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var nowCard: MaterialCardView
    private lateinit var nowSong: TextView
    private lateinit var statusText: TextView
    private lateinit var playButton: MaterialButton
    private lateinit var pauseButton: MaterialButton
    private lateinit var leaveButton: MaterialButton
    private lateinit var hostButton: MaterialButton
    private lateinit var hostInfoText: TextView
    private lateinit var scanProgress: ProgressBar
    private lateinit var scanText: TextView
    private lateinit var rescanButton: MaterialButton
    private lateinit var emptyText: TextView
    private lateinit var deviceList: RecyclerView
    private lateinit var manualButton: MaterialButton

    private lateinit var adapter: DeviceAdapter
    private lateinit var nsd: NsdHelper

    private var server: HostServer? = null
    private var client: SyncClient? = null
    private var songName = ""
    private val io = Executors.newSingleThreadExecutor()

    private val pickSong = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startHosting(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        nowCard = findViewById(R.id.nowCard)
        nowSong = findViewById(R.id.nowSong)
        statusText = findViewById(R.id.statusText)
        playButton = findViewById(R.id.playButton)
        pauseButton = findViewById(R.id.pauseButton)
        leaveButton = findViewById(R.id.leaveButton)
        hostButton = findViewById(R.id.hostButton)
        hostInfoText = findViewById(R.id.hostInfoText)
        scanProgress = findViewById(R.id.scanProgress)
        scanText = findViewById(R.id.scanText)
        rescanButton = findViewById(R.id.rescanButton)
        emptyText = findViewById(R.id.emptyText)
        deviceList = findViewById(R.id.deviceList)
        manualButton = findViewById(R.id.manualButton)

        adapter = DeviceAdapter { device -> onDeviceClicked(device) }
        deviceList.layoutManager = LinearLayoutManager(this)
        deviceList.adapter = adapter

        nsd = NsdHelper(
            this,
            onDevicesChanged = { list ->
                adapter.submit(list)
                emptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            },
            onScanState = { scanning ->
                scanProgress.visibility = if (scanning) View.VISIBLE else View.GONE
                scanText.text = getString(if (scanning) R.string.scanning else R.string.scan_stopped)
            }
        )

        hostButton.setOnClickListener { pickSong.launch(arrayOf("audio/*")) }
        rescanButton.setOnClickListener { nsd.startScan() }
        manualButton.setOnClickListener { showManualDialog() }
        playButton.setOnClickListener { server?.play() }
        pauseButton.setOnClickListener { server?.pause() }
        leaveButton.setOnClickListener { stopAll() }

        updateButtons()
        nsd.startScan()
    }

    private fun startHosting(uri: Uri) {
        stopAll()
        songName = queryName(uri)
        nowSong.text = songName
        statusText.text = "Preparing song..."
        showNowPlaying(true)

        io.execute {
            try {
                val mime = contentResolver.getType(uri) ?: "audio/mpeg"
                val file = File(cacheDir, "shared_song")
                val input = contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open the song")
                input.use { ins -> file.outputStream().use { outs -> ins.copyTo(outs) } }

                val srv = HostServer(file, mime) { msg ->
                    runOnUiThread { statusText.text = msg }
                }
                srv.start()

                runOnUiThread {
                    server = srv
                    nsd.registerHost(HostServer.CONTROL_PORT, "SyncTunes " + Build.MODEL)
                    hostInfoText.visibility = View.VISIBLE
                    hostInfoText.text = "Visible to nearby phones.\nYour IP: " +
                        localIpv4Addresses().ifEmpty { listOf("not found") }.joinToString(", ")
                    updateButtons()
                    connectTo("127.0.0.1")
                }
            } catch (e: Exception) {
                runOnUiThread { statusText.text = "Error: ${e.message}" }
            }
        }
    }

    private fun onDeviceClicked(device: FoundDevice) {
        if (server != null) {
            toast(getString(R.string.stop_hosting_first))
            return
        }
        joinSession(device.address, device.name)
    }

    private fun joinSession(ip: String, name: String) {
        stopAll()
        nowSong.text = "Joined: $name"
        showNowPlaying(true)
        connectTo(ip)
    }

    private fun showManualDialog() {
        val density = resources.displayMetrics.density
        val pad = (20 * density).toInt()
        val input = EditText(this).apply {
            hint = getString(R.string.ip_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(pad, pad, pad, pad)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.manual_title)
            .setView(input)
            .setPositiveButton(R.string.join_action) { _, _ ->
                val ip = input.text.toString().trim()
                when {
                    ip.isEmpty() -> toast(getString(R.string.enter_ip))
                    server != null -> toast(getString(R.string.stop_hosting_first))
                    else -> joinSession(ip, ip)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun connectTo(ip: String) {
        client?.stop()
        adapter.connectedAddress = ip
        val c = SyncClient(ip) { msg -> statusText.text = msg }
        client = c
        c.connect()
    }

    private fun stopAll() {
        client?.stop()
        client = null
        server?.stop()
        server = null
        nsd.unregisterHost()
        adapter.connectedAddress = null
        hostInfoText.visibility = View.GONE
        showNowPlaying(false)
        statusText.text = getString(R.string.status_idle)
        updateButtons()
    }

    private fun showNowPlaying(visible: Boolean) {
        nowCard.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun updateButtons() {
        val hosting = server != null
        playButton.isEnabled = hosting
        pauseButton.isEnabled = hosting
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private fun queryName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
        }
        return uri.lastPathSegment ?: "song"
    }

    override fun onDestroy() {
        stopAll()
        nsd.release()
        io.shutdownNow()
        super.onDestroy()
    }
}
