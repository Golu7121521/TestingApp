# Retrofit & OkHttp
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Gson models
-keep class com.neonreel.app.data.remote.dto.** { *; }
-keepclassmembers class com.neonreel.app.data.remote.dto.** { *; }

# Room entities
-keep class com.neonreel.app.data.local.** { *; }

# WebView JavaScript bridge for YouTube player error reporting
-keepclassmembers class com.neonreel.app.ui.screens.trailer.YouTubePlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}
