package com.example.synctunes

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var hostInfoText: TextView
    private lateinit var statusText: TextView
    private lateinit var ipInput: EditText
    private lateinit var playButton: Button
    private lateinit var pauseButton: Button

    private var server: HostServer? = null
    private var client: SyncClient? = null
    private var songName: String = ""
    private val io = Executors.newSingleThreadExecutor()

    private val pickSong = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startHosting(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        hostInfoText = findViewById(R.id.hostInfoText)
        statusText = findViewById(R.id.statusText)
        ipInput = findViewById(R.id.ipInput)
        playButton = findViewById(R.id.playButton)
        pauseButton = findViewById(R.id.pauseButton)

        findViewById<Button>(R.id.hostButton).setOnClickListener {
            pickSong.launch(arrayOf("audio/*"))
        }

        findViewById<Button>(R.id.joinButton).setOnClickListener {
            val ip = ipInput.text.toString().trim()
            if (ip.isEmpty()) {
                Toast.makeText(this, "Enter the host IP address", Toast.LENGTH_SHORT).show()
            } else {
                stopAll()
                connectTo(ip)
            }
        }

        playButton.setOnClickListener { server?.play() }
        pauseButton.setOnClickListener { server?.pause() }
        findViewById<Button>(R.id.stopButton).setOnClickListener { stopAll() }

        updateButtons()
    }

    private fun startHosting(uri: Uri) {
        stopAll()
        statusText.text = "Preparing song..."
        songName = queryName(uri)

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
                    hostInfoText.text = "Hosting: $songName\nOther phones join using IP: ${localIpv4()}"
                    updateButtons()
                    connectTo("127.0.0.1")
                }
            } catch (e: Exception) {
                runOnUiThread { statusText.text = "Error: ${e.message}" }
            }
        }
    }

    private fun connectTo(ip: String) {
        client?.stop()
        val c = SyncClient(ip) { msg -> statusText.text = msg }
        client = c
        c.connect()
    }

    private fun stopAll() {
        client?.stop()
        client = null
        server?.stop()
        server = null
        hostInfoText.text = ""
        statusText.text = "Stopped."
        updateButtons()
    }

    private fun updateButtons() {
        val hosting = server != null
        playButton.isEnabled = hosting
        pauseButton.isEnabled = hosting
    }

    private fun queryName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
        }
        return uri.lastPathSegment ?: "song"
    }

    private fun localIpv4(): String = try {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .flatMap { Collections.list(it.inetAddresses) }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .joinToString(", ") { it.hostAddress ?: "" }
            .ifEmpty { "not found (connect to Wi-Fi or hotspot first)" }
    } catch (e: Exception) {
        "unknown"
    }

    override fun onDestroy() {
        stopAll()
        io.shutdownNow()
        super.onDestroy()
    }
}
