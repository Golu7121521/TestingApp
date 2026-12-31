package com.cinestream.app.ui.detail

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

/** Plays a YouTube trailer inside the app using the official embedded player. */
class TrailerActivity : ComponentActivity() {
    private var web: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(ID)?.takeIf { it.matches(Regex("[A-Za-z0-9_-]+")) }
            ?: return finish()
        val root = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            fitsSystemWindows = true
        }
        val view = WebView(this)
        web = view
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.mediaPlaybackRequiresUserGesture = false
        view.setBackgroundColor(android.graphics.Color.BLACK)
        view.webViewClient = WebViewClient()

        var fullscreen: View? = null
        view.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(v: View, callback: CustomViewCallback) {
                fullscreen = v
                root.addView(v, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            }

            override fun onHideCustomView() {
                fullscreen?.let { root.removeView(it) }
                fullscreen = null
            }
        }
        root.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        // Some videos block embedding, so keep a way out to YouTube.
        root.addView(Button(this).apply {
            text = "Open in YouTube"
            setOnClickListener {
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id")))
                }
            }
        }, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finish()
        })

        // The embed needs a referrer, so the page gets an app base URL.
        val base = "https://$packageName"
        val html = "<body style=\"margin:0;background:#000\"><iframe width=\"100%\" height=\"100%\" frameborder=\"0\" " +
            "referrerpolicy=\"strict-origin-when-cross-origin\" allow=\"autoplay; encrypted-media; fullscreen\" allowfullscreen " +
            "src=\"https://www.youtube.com/embed/$id?autoplay=1&playsinline=1&origin=$base\"></iframe></body>"
        view.loadDataWithBaseURL(base, html, "text/html", "utf-8", null)
    }

    override fun onPause() {
        web?.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        web?.onResume()
    }

    override fun onDestroy() {
        web?.destroy()
        super.onDestroy()
    }

    companion object {
        private const val ID = "youtube_id"

        fun open(context: Context, youtubeId: String) {
            context.startActivity(Intent(context, TrailerActivity::class.java).putExtra(ID, youtubeId))
        }
    }
}
