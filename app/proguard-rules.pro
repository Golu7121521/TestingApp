# R8 is enabled for release builds. Room, DataStore and coroutines ship their own consumer rules.
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlin.Metadata

# Keep Room entities/DAO/database (generated code is referenced reflectively by name)
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *

# Keep stack traces readable enough for crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# OkHttp (M-Lab WebSocket): optional TLS providers are not bundled
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
