# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.cinestream.app.data.model.** { *; }
-keep,includedescriptorclasses class com.cinestream.app.data.model.**$$serializer { *; }
-keepclassmembers class com.cinestream.app.data.model.** { *** Companion; }
-keepclasseswithmembers class com.cinestream.app.data.model.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.cinestream.app.data.download.** { *; }
-keep,includedescriptorclasses class com.cinestream.app.data.download.**$$serializer { *; }
-keepclassmembers class com.cinestream.app.data.download.** { *** Companion; }
-keepclasseswithmembers class com.cinestream.app.data.download.** { kotlinx.serialization.KSerializer serializer(...); }

# QuickJS-kt JNI and bindings
-keep class com.dokar.quickjs.** { *; }
-dontwarn com.dokar.quickjs.**

# libtorrent4j JNI and SWIG bindings
-keep class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**

# Media3 ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
