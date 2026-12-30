# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class com.cinestream.app.data.model.** { *; }
-keep,includedescriptorclasses class com.cinestream.app.data.model.**$$serializer { *; }
-keepclassmembers class com.cinestream.app.data.model.** { *** Companion; }
-keepclasseswithmembers class com.cinestream.app.data.model.** { kotlinx.serialization.KSerializer serializer(...); }

# QuickJS-kt JNI and bindings
-keep class com.dokar.quickjs.** { *; }
-dontwarn com.dokar.quickjs.**

# Media3 ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
