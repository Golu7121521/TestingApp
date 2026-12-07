package com.localhost.server

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private lateinit var logView: TextView
    private lateinit var portInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wwwDirOf(this) // make sure the hosted www folder (with sample page) exists
        buildUi()
        ServerState.listener = { runOnUiThread { refresh() } }
        refresh()

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onDestroy() {
        ServerState.listener = null
        super.onDestroy()
    }

    private fun buildUi() {
        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Local Host Server"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
        })

        statusView = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(12), 0, dp(12))
        }
        root.addView(statusView)

        portInput = EditText(this).apply {
            hint = "Port (1024-65535)"
            setText("8080")
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        root.addView(portInput)

        val serverButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        serverButtons.addView(Button(this).apply {
            text = "Start"
            setOnClickListener { startServer() }
        }, weightParams())
        serverButtons.addView(Button(this).apply {
            text = "Stop"
            setOnClickListener { stopServer() }
        }, weightParams())
        root.addView(serverButtons)

        val toolButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        toolButtons.addView(Button(this).apply {
            text = "API Tester"
            setOnClickListener { startActivity(Intent(this@MainActivity, ApiTesterActivity::class.java)) }
        }, weightParams())
        toolButtons.addView(Button(this).apply {
            text = "Files"
            setOnClickListener { startActivity(Intent(this@MainActivity, FileManagerActivity::class.java)) }
        }, weightParams())
        root.addView(toolButtons)

        logView = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextIsSelectable(true)
            setBackgroundColor(Color.parseColor("#F2F2F2"))
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val scroll = ScrollView(this).apply { addView(logView) }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
    }

    private fun weightParams() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

    private fun startServer() {
        val port = portInput.text.toString().toIntOrNull()
        if (port == null || port !in 1024..65535) {
            ServerState.addLog("Invalid port. Use a number between 1024 and 65535.")
            return
        }
        val intent = Intent(this, ServerService::class.java).putExtra(ServerService.EXTRA_PORT, port)
        startForegroundService(intent)
    }

    private fun stopServer() {
        val intent = Intent(this, ServerService::class.java).setAction(ServerService.ACTION_STOP)
        startService(intent)
    }

    private fun refresh() {
        val running = ServerState.server?.isRunning() == true
        val port = ServerState.port
        statusView.text = if (running) {
            "Status: RUNNING on port $port\nOpen in browser: http://localhost:$port"
        } else {
            "Status: STOPPED"
        }
        logView.text = ServerState.logText()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
