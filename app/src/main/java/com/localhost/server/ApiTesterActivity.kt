package com.localhost.server

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Built-in HTTP client so you can test the hosted API without Termux or any other app. */
class ApiTesterActivity : Activity() {

    private data class Preset(val label: String, val method: String, val path: String, val body: String = "")

    private val methods = listOf("GET", "POST", "PUT", "DELETE", "HEAD", "OPTIONS")

    private val presets = listOf(
        Preset("GET /health", "GET", "/health"),
        Preset("GET /search?query=nova", "GET", "/search?query=nova"),
        Preset("GET /search/all?query=ghar", "GET", "/search/all?query=ghar"),
        Preset("GET /home-feed", "GET", "/home-feed"),
        Preset("GET /album?album_id=alb_001", "GET", "/album?album_id=alb_001"),
        Preset("GET /artist?artist_id=art_001", "GET", "/artist?artist_id=art_001"),
        Preset("GET /lyrics?song_id=song_001", "GET", "/lyrics?song_id=song_001"),
        Preset("GET /playlist (404 demo)", "GET", "/playlist?playlist_id=x"),
        Preset("POST /recommendations", "POST", "/recommendations", SAMPLE_REC_BODY),
        Preset("GET /missing (404 demo)", "GET", "/missing")
    )

    private lateinit var presetSpinner: Spinner
    private lateinit var methodSpinner: Spinner
    private lateinit var urlInput: EditText
    private lateinit var headersInput: EditText
    private lateinit var bodyInput: EditText
    private lateinit var responseView: TextView

    companion object {
        private const val SAMPLE_REC_BODY =
            "{\"seed_track\":{\"id\":\"song_001\",\"title\":\"Afterglow\",\"artist\":\"Nova Ridge\"," +
                    "\"album\":\"Afterglow\",\"year\":2022,\"language\":\"english\"},\"exclude_ids\":[],\"top_k\":5}"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ctx = this
        val pad = dp(12)

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(ctx).apply {
            text = "API Tester"
            textSize = 22f
            setTypeface(null, android.graphics.Typeface.BOLD)
        })

        presetSpinner = Spinner(ctx)
        presetSpinner.adapter = ArrayAdapter(
            ctx, android.R.layout.simple_spinner_dropdown_item, presets.map { it.label }
        )
        root.addView(presetSpinner)

        root.addView(Button(ctx).apply {
            text = "Load preset"
            setOnClickListener { loadPreset() }
        })

        methodSpinner = Spinner(ctx)
        methodSpinner.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, methods)
        root.addView(methodSpinner)

        urlInput = EditText(ctx).apply {
            hint = "URL"
            setText("http://localhost:${ServerState.port}/health")
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine(true)
        }
        root.addView(urlInput)

        headersInput = EditText(ctx).apply {
            hint = "Headers, one per line (Key: value)"
            minLines = 2
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        root.addView(headersInput)

        bodyInput = EditText(ctx).apply {
            hint = "Request body (JSON or text)"
            minLines = 4
            gravity = Gravity.TOP or Gravity.START
            typeface = android.graphics.Typeface.MONOSPACE
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        root.addView(bodyInput)

        root.addView(Button(ctx).apply {
            text = "Send request"
            setOnClickListener { send() }
        })

        responseView = TextView(ctx).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setBackgroundColor(0xFFF2F2F2.toInt())
            text = "Response will appear here."
        }
        val scroll = ScrollView(ctx).apply { addView(responseView) }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val outer = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val mainScroll = ScrollView(ctx).apply { addView(root) }
        outer.addView(mainScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(outer)
    }

    private fun loadPreset() {
        val p = presets[presetSpinner.selectedItemPosition]
        methodSpinner.setSelection(methods.indexOf(p.method).coerceAtLeast(0))
        urlInput.setText("http://localhost:${ServerState.port}${p.path}")
        bodyInput.setText(p.body)
        headersInput.setText(if (p.body.isNotEmpty()) "Content-Type: application/json" else "")
    }

    private fun send() {
        val method = methods[methodSpinner.selectedItemPosition]
        val url = urlInput.text.toString().trim()
        val headerLines = headersInput.text.toString().lines()
            .map { it.trim() }
            .filter { it.contains(":") }
        val body = bodyInput.text.toString()

        responseView.text = "Sending $method $url ..."
        Thread {
            val text = execute(method, url, headerLines, body)
            runOnUiThread { responseView.text = text }
        }.start()
    }

    private fun execute(method: String, url: String, headerLines: List<String>, body: String): String {
        val started = System.currentTimeMillis()
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.instanceFollowRedirects = false

            var hasContentType = false
            for (line in headerLines) {
                val key = line.substringBefore(":").trim()
                val value = line.substringAfter(":").trim()
                if (key.equals("content-type", ignoreCase = true)) hasContentType = true
                conn.setRequestProperty(key, value)
            }

            if (body.isNotEmpty() && method != "GET" && method != "HEAD") {
                if (!hasContentType) conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }

            val code = conn.responseCode
            val stream = if (code >= 400) conn.errorStream else conn.inputStream
            val payload = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val elapsed = System.currentTimeMillis() - started

            val headers = conn.headerFields.entries
                .filter { it.key != null }
                .joinToString("\n") { "${it.key}: ${it.value.joinToString(", ")}" }

            "HTTP $code  |  $elapsed ms  |  ${payload.toByteArray(Charsets.UTF_8).size} bytes\n\n" +
                    "--- Headers ---\n$headers\n\n" +
                    "--- Body ---\n${prettyJson(payload)}"
        } catch (e: Exception) {
            "Request failed: ${e.message}\n\n" +
                    "Check that the server is running on the port in the URL (Home screen > Start)."
        }
    }

    private fun prettyJson(text: String): String {
        val t = text.trim()
        return try {
            when {
                t.startsWith("{") -> JSONObject(t).toString(2)
                t.startsWith("[") -> JSONArray(t).toString(2)
                else -> text
            }
        } catch (e: Exception) {
            text
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
