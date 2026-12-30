set -e
flutter create --platforms=android --org com.stremio --project-name stremio_client .
rm -rf test
K=android/app/src/main/kotlin
mkdir -p $K/com/stremio/client
cp -r native/data $K/com/stremio/client/
cp native/MainActivity.kt $K/com/stremio/stremio_client/MainActivity.kt
sed -i 's|<application|<uses-permission android:name="android.permission.INTERNET"/>\n    <application android:usesCleartextTraffic="true"|' android/app/src/main/AndroidManifest.xml
sed -i -E 's|^( *)id\("org.jetbrains.kotlin.android"\) version "([^"]+)" apply false|&\n\1id("org.jetbrains.kotlin.plugin.serialization") version "\2" apply false|' android/settings.gradle.kts
sed -i '0,/plugins {/s//plugins {\n    id("org.jetbrains.kotlin.plugin.serialization")/' android/app/build.gradle.kts
cat >> android/app/build.gradle.kts <<'G'

dependencies {
    implementation("org.libtorrent4j:libtorrent4j:2.1.0-31")
    implementation("org.libtorrent4j:libtorrent4j-android-arm64:2.1.0-31")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
G
flutter pub get
flutter build apk --release --target-platform android-arm64
