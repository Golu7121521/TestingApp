package com.netspeed.tester.ui

object Legal {
    const val PRIVACY = """NetSpeed Privacy Policy

NetSpeed does not collect, store on servers, or sell any personal information, and it contains no analytics or advertising.

What the app does:
• To measure speed, the app sends HTTP requests to a public speed test server (Cloudflare speed.cloudflare.com by default). Like any web request, this exposes your IP address to that server. Random test data is uploaded; nothing from your device is sent.
• Your test history and settings are stored only on your device and can be cleared at any time from Settings.

Permissions: Internet (to run tests) and Network State (to show your connection type)."""

    const val LICENSES = """NetSpeed is built with the following open source software, each licensed under the Apache License 2.0:

• Kotlin and Kotlin Coroutines (JetBrains)
• AndroidX: Core, Activity, Lifecycle, Navigation, Room, DataStore
• Jetpack Compose and Material 3 (Google)
• Material Icons (Google)

Apache License 2.0 full text: https://www.apache.org/licenses/LICENSE-2.0"""

    const val DESCRIPTION = "NetSpeed measures your real internet download speed, upload speed and HTTP latency using live transfers, and keeps a local history of your tests."
}
