# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cinestream.app.model.**$$serializer { *; }
-keepclassmembers class com.cinestream.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.cinestream.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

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

# Coil 3
-keep class coil3.** { *; }
-dontwarn coil3.**
