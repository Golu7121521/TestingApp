package com.example.basicyt

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * Simple ad blocker for the WebView:
 * 1. Network level: requests to known ad hosts get an empty response.
 * 2. Cosmetic level: CSS hides ad containers on the YouTube page.
 * Video-stream ads served from YouTube's own servers can't be blocked this way.
 */
object AdBlocker {

    private val blockedHosts = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "adservice.google.com",
        "imasdk.googleapis.com",
        "2mdn.net"
    )

    private val cosmeticCss = """
        ytd-ad-slot-renderer, ytd-display-ad-renderer, ytd-promoted-sparkles-web-renderer,
        ytd-in-feed-ad-layout-renderer, ytd-banner-promo-renderer, ytd-statement-banner-renderer,
        #masthead-ad, #player-ads, .video-ads, .ytp-ad-module, .ytp-ad-overlay-container,
        ytm-promoted-sparkles-web-renderer, ytm-companion-ad-renderer
        { display: none !important; }
    """.trimIndent().replace("\n", " ")

    fun isBlocked(host: String?): Boolean {
        if (host == null) return false
        return blockedHosts.any { host == it || host.endsWith(".$it") }
    }

    fun emptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    fun cosmeticScript(): String = """
        (function () {
          if (document.getElementById('bytt-adblock-style')) return;
          var s = document.createElement('style');
          s.id = 'bytt-adblock-style';
          s.textContent = '$cosmeticCss';
          (document.head || document.documentElement).appendChild(s);
        })();
    """.trimIndent()
}
