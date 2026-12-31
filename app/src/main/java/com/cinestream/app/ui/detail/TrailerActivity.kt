package com.cinestream.app.ui.detail

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.CineStreamTheme

/** Plays a YouTube trailer inside the app using a sleek cinema overlay. */
class TrailerActivity : ComponentActivity() {
    private var web: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        val id = intent.getStringExtra(ID)?.takeIf { it.matches(Regex("[A-Za-z0-9_-]+")) }
            ?: return finish()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finish()
        })

        setContent {
            CineStreamTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val container = FrameLayout(ctx).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                            }
                            val webView = WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                setBackgroundColor(android.graphics.Color.BLACK)
                                webViewClient = WebViewClient()
                                var fullscreenView: View? = null
                                webChromeClient = object : WebChromeClient() {
                                    override fun onShowCustomView(v: View, callback: CustomViewCallback) {
                                        fullscreenView = v
                                        container.addView(v, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                                    }

                                    override fun onHideCustomView() {
                                        fullscreenView?.let { container.removeView(it) }
                                        fullscreenView = null
                                    }
                                }
                            }
                            web = webView
                            container.addView(webView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                            val base = "https://$packageName"
                            val html = "<body style=\"margin:0;background:#000\"><iframe width=\"100%\" height=\"100%\" frameborder=\"0\" " +
                                "referrerpolicy=\"strict-origin-when-cross-origin\" allow=\"autoplay; encrypted-media; fullscreen\" allowfullscreen " +
                                "src=\"https://www.youtube.com/embed/$id?autoplay=1&playsinline=1&origin=$base\"></iframe></body>"
                            webView.loadDataWithBaseURL(base, html, "text/html", "utf-8", null)
                            container
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassIconButton(
                                onClick = { finish() },
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Official Trailer",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CineColors.GlassBg)
                                .border(1.dp, CineColors.GlassBorder, CircleShape)
                                .clickable {
                                    runCatching {
                                        startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id"))
                                        )
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "YouTube",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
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
