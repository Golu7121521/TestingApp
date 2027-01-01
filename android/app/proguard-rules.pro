# Flutter & App
-keep class com.cinestream.app.** { *; }
-keep class io.flutter.** { *; }
-dontwarn io.flutter.**

# QuickJS-kt
-keep class com.dokar.quickjs.** { *; }
-dontwarn com.dokar.quickjs.**

# libtorrent4j
-keep class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
