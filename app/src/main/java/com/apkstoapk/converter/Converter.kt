package com.apkstoapk.converter

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.format.Formatter
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.io.PrintStream
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.regex.Pattern
import java.util.zip.ZipFile

object Level {
    const val INFO = 0; const val SUCCESS = 1; const val WARN = 2
    const val ERROR = 3; const val STEP = 4; const val VERBOSE = 5
}

class Converter(private val ctx: Context, private val ui: Listener) {

    interface Listener {
        fun log(level: Int, msg: String)
        fun progress(percent: Int, status: String)
    }

    sealed class Source {
        class Installed(val pkg: String) : Source()
        class FromUri(val uri: Uri) : Source()
    }

    data class Output(val file: File, val name: String, val savedTo: String, val label: String, val signed: Boolean, val folder: File? = null)

    private fun log(l: Int, m: String) = ui.log(l, m)
    private fun size(f: File) = Formatter.formatShortFileSize(ctx, f.length())

    fun run(source: Source): Output {
        val work = File(ctx.cacheDir, "work/${System.currentTimeMillis()}").apply { mkdirs() }
        val splits = File(work, "splits").apply { mkdirs() }
        val t0 = System.currentTimeMillis()
        try {
            ui.progress(3, "Preparing workspace")
            log(Level.STEP, "Preparing workspace")
            log(Level.VERBOSE, work.absolutePath)

            when (source) {
                is Source.Installed -> collectInstalled(source.pkg, splits)
                is Source.FromUri -> collectFromUri(source.uri, work, splits)
            }

            var apks = splits.listFiles { f -> f.name.endsWith(".apk", true) }?.sortedBy { it.name }.orEmpty()
            if (apks.isEmpty()) throw IllegalStateException("No APK files found in the input")
            apks = filterAbi(apks)
            log(Level.INFO, "Found ${apks.size} APK file(s):")
            apks.forEach { log(Level.INFO, "   ${it.name}  (${size(it)})") }

            val merged = File(work, "merged.apk")
            if (apks.size == 1) {
                ui.progress(55, "Single APK, no merge needed")
                log(Level.WARN, "Only one APK found - skipping merge")
                apks[0].copyTo(merged, true)
            } else {
                merge(splits, merged)
            }
            log(Level.SUCCESS, "Merged APK size: ${size(merged)}")

            var final = merged
            val signed = Prefs.signEnabled
            if (signed) {
                ui.progress(80, "Signing APK")
                log(Level.STEP, "Signing APK (v1 + v2 + v3)")
                val s = File(work, "signed.apk")
                Signer.sign(ctx, merged, s)
                final = s
                log(Level.SUCCESS, "APK signed successfully")
            } else {
                log(Level.WARN, "Signature is OFF - output APK is unsigned and cannot be installed directly")
            }

            ui.progress(90, "Saving output")
            log(Level.STEP, "Reading APK info")
            val (label, version) = readInfo(final)
            val clean = label.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').ifEmpty { "app" }
            val name = "${clean}_v${version.replace(Regex("[^A-Za-z0-9._-]+"), "_")}${if (signed) "" else "_unsigned"}.apk"

            val outDir = File(ctx.cacheDir, "out").apply { deleteRecursively(); mkdirs() }
            val outFile = File(outDir, name)
            final.copyTo(outFile, true)

            log(Level.STEP, "Saving to output folder")
            val savedTo = save(outFile, name)
            log(Level.SUCCESS, "Saved: $savedTo")

            val secs = (System.currentTimeMillis() - t0) / 1000.0
            log(Level.SUCCESS, "Done in ${"%.1f".format(secs)}s")
            ui.progress(100, "Completed")

            Prefs.addHistory(JSONObject().apply {
                put("name", name); put("label", label); put("path", savedTo)
                put("size", outFile.length()); put("time", System.currentTimeMillis()); put("signed", signed)
            })
            return Output(outFile, name, savedTo, label, signed)
        } finally {
            if (Prefs.deleteTemp) work.deleteRecursively()
        }
    }

    // ---------- decompile ----------

    fun decompile(source: Source, full: Boolean): Output {
        val work = File(ctx.cacheDir, "work/${System.currentTimeMillis()}").apply { mkdirs() }
        val splits = File(work, "splits").apply { mkdirs() }
        val t0 = System.currentTimeMillis()
        try {
            ui.progress(3, "Preparing workspace")
            log(Level.STEP, "Mode: ${if (full) "Full decompile (resources + smali)" else "Resources only (XML)"}")
            when (source) {
                is Source.Installed -> collectInstalled(source.pkg, splits)
                is Source.FromUri -> collectFromUri(source.uri, work, splits)
            }
            val apks = splits.listFiles { f -> f.name.endsWith(".apk", true) }?.sortedBy { it.name }.orEmpty()
            if (apks.isEmpty()) throw IllegalStateException("No APK files found in the input")
            val input = if (apks.size == 1) apks[0] else {
                log(Level.INFO, "${apks.size} split APKs found - merging before decompile")
                File(work, "merged.apk").also { merge(splits, it) }
            }
            val (label, version) = readInfo(input)
            val clean = label.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').ifEmpty { "app" }
            val name = "${clean}_v${version.replace(Regex("[^A-Za-z0-9._-]+"), "_")}_src"
            val outDir = File(ctx.filesDir, "decompiled/$name")
            outDir.deleteRecursively()

            ui.progress(55, "Decompiling")
            log(Level.STEP, "Decompiling ${input.name} (${size(input)})")
            decode(input, outDir, full)

            val files = outDir.walkTopDown().filter { it.isFile }.toList()
            if (files.isEmpty()) throw IllegalStateException("Decompiler produced no files")
            log(Level.SUCCESS, "Decompiled ${files.size} files")
            val smali = files.count { it.name.endsWith(".smali") }
            val xml = files.count { it.name.endsWith(".xml") }
            log(Level.INFO, "XML files: $xml  •  Smali files: $smali")

            ui.progress(85, "Packing project zip")
            log(Level.STEP, "Packing project into zip")
            val outBase = File(ctx.cacheDir, "out").apply { deleteRecursively(); mkdirs() }
            val zip = File(outBase, "$name.zip")
            zipDir(outDir, zip)
            log(Level.SUCCESS, "Zip size: ${size(zip)}")

            ui.progress(93, "Saving output")
            val savedTo = save(zip, zip.name, "application/zip")
            log(Level.SUCCESS, "Saved: $savedTo")
            log(Level.SUCCESS, "Done in ${"%.1f".format((System.currentTimeMillis() - t0) / 1000.0)}s")
            ui.progress(100, "Completed")
            Prefs.addHistory(JSONObject().apply {
                put("name", zip.name); put("label", "$label (decompiled)"); put("path", savedTo)
                put("size", zip.length()); put("time", System.currentTimeMillis()); put("signed", false); put("type", "decompile")
            })
            return Output(zip, zip.name, savedTo, label, false, outDir)
        } finally {
            if (Prefs.deleteTemp) work.deleteRecursively()
        }
    }

    private fun decode(apk: File, out: File, full: Boolean) {
        val args = mutableListOf("d", "-i", apk.absolutePath, "-o", out.absolutePath, "-f")
        if (!full) args.add("-dex")
        if (runEditorCli(args) && out.walkTopDown().any { it.isFile }) return
        log(Level.WARN, "CLI decoder unavailable, using resource decoder fallback")
        out.deleteRecursively(); out.mkdirs()
        try {
            val modCls = Class.forName("com.reandroid.apk.ApkModule")
            val mod = modCls.getMethod("loadApkFile", File::class.java).invoke(null, apk)!!
            val decCls = Class.forName("com.reandroid.apk.ApkModuleXmlDecoder")
            val ctor = decCls.constructors.first { it.parameterTypes.size == 1 && it.parameterTypes[0].isInstance(mod) }
            val dec = ctor.newInstance(mod)
            Refl.call(dec, "decode", out)
            log(Level.SUCCESS, "Resources decoded to XML")
            if (full) log(Level.WARN, "Smali output not supported by fallback decoder - raw dex files kept")
            return
        } catch (t: Throwable) {
            val e = if (t is InvocationTargetException) t.targetException ?: t else t
            log(Level.ERROR, "Resource decoder failed: ${e.message}")
        }
        log(Level.WARN, "Extracting raw APK contents instead")
        out.deleteRecursively(); out.mkdirs()
        ZipFile(apk).use { z ->
            z.entries().toList().filter { !it.isDirectory && !it.name.contains("..") }.forEach { e ->
                val f = File(out, e.name); f.parentFile?.mkdirs()
                z.getInputStream(e).use { i -> f.outputStream().use { i.copyTo(it) } }
            }
        }
    }

    private class LineStream(val onLine: (String) -> Unit) : OutputStream() {
        private val buf = StringBuilder()
        override fun write(b: Int) {
            if (b == '\n'.code) { val l = buf.toString().trimEnd(); buf.setLength(0); if (l.isNotBlank()) onLine(l) }
            else buf.append(b.toChar())
        }
    }

    private fun runEditorCli(args: List<String>): Boolean {
        val cls = try { Class.forName("com.reandroid.apkeditor.Main") } catch (_: Throwable) { return false }
        val m = cls.methods.firstOrNull {
            it.name == "execute" && Modifier.isStatic(it.modifiers) &&
                it.parameterTypes.size == 1 && it.parameterTypes[0] == Array<String>::class.java
        } ?: return false
        val oldOut = System.out; val oldErr = System.err
        val ps = PrintStream(LineStream { line ->
            val lvl = if (line.contains("error", true) || line.contains("exception", true)) Level.ERROR else Level.INFO
            if (lvl == Level.ERROR || Prefs.verboseLogs || !line.startsWith("  ")) log(lvl, line)
        }, true)
        System.setOut(ps); System.setErr(ps)
        return try {
            log(Level.VERBOSE, "APKEditor ${args.joinToString(" ")}")
            val r = m.invoke(null, args.toTypedArray() as Any)
            r == null || r == 0
        } catch (t: Throwable) {
            val e = if (t is InvocationTargetException) t.targetException ?: t else t
            log(Level.ERROR, "Decoder error: ${e.message}")
            false
        } finally {
            ps.flush(); System.setOut(oldOut); System.setErr(oldErr)
        }
    }

    private fun zipDir(dir: File, zip: File) {
        ZipOutputStream(zip.outputStream().buffered()).use { zos ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                zos.putNextEntry(ZipEntry(dir.name + "/" + f.relativeTo(dir).path))
                f.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    // ---------- input collection ----------

    private fun collectInstalled(pkg: String, splits: File) {
        val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
        log(Level.STEP, "Reading installed app: $pkg")
        val files = mutableListOf(File(ai.sourceDir))
        ai.splitSourceDirs?.forEach { files.add(File(it)) }
        files.forEachIndexed { i, f ->
            ui.progress(5 + (30 * (i + 1) / files.size), "Copying APK files")
            val dest = File(splits, if (i == 0) "base.apk" else f.name)
            f.copyTo(dest, true)
            log(Level.INFO, "Copied ${dest.name} (${size(dest)})")
        }
    }

    private fun collectFromUri(uri: Uri, work: File, splits: File) {
        val name = DocumentFile.fromSingleUri(ctx, uri)?.name ?: uri.lastPathSegment ?: "input"
        log(Level.STEP, "Reading file: $name")
        val input = File(work, "input.bin")
        ui.progress(8, "Copying input file")
        ctx.contentResolver.openInputStream(uri)?.use { i -> input.outputStream().use { i.copyTo(it, 1 shl 16) } }
            ?: throw IllegalStateException("Cannot open the selected file")
        log(Level.INFO, "Input size: ${size(input)}")

        val zip = try { ZipFile(input) } catch (e: Exception) {
            throw IllegalStateException("Not a valid archive. APKM files from APKMirror may be encrypted.")
        }
        zip.use { z ->
            if (z.getEntry("AndroidManifest.xml") != null) {
                log(Level.INFO, "Input is a normal APK")
                input.copyTo(File(splits, "base.apk"), true)
                return
            }
            ui.progress(15, "Extracting archive")
            log(Level.STEP, "Extracting archive")
            val entries = z.entries().toList().filter { !it.isDirectory && it.name.endsWith(".apk", true) }
            var obb = false
            z.entries().toList().forEach { if (it.name.endsWith(".obb", true)) obb = true }
            entries.forEachIndexed { i, e ->
                var base = e.name.substringAfterLast('/')
                var out = File(splits, base)
                var n = 1
                while (out.exists()) { out = File(splits, "${n++}_$base") }
                z.getInputStream(e).use { inp -> out.outputStream().use { inp.copyTo(it, 1 shl 16) } }
                log(Level.INFO, "Extracted ${out.name} (${size(out)})")
                ui.progress(15 + 20 * (i + 1) / entries.size, "Extracting archive")
            }
            if (obb) log(Level.WARN, "Archive contains OBB data - OBB files are not part of the APK, copy them manually")
        }
    }

    private val abiOrder = listOf("arm64_v8a", "armeabi_v7a", "x86_64", "x86", "armeabi", "mips64", "mips")

    private fun abiOf(f: File): String? {
        val n = f.name.lowercase().replace('-', '_')
        if (!n.contains("config")) return null
        return abiOrder.firstOrNull { n.contains("config.$it.") || n.contains("config_$it.") || n.endsWith(".$it.apk") }
            ?.replace('_', '-')
    }

    private fun filterAbi(apks: List<File>): List<File> {
        if (!Prefs.deviceAbiOnly) return apks
        val present = apks.mapNotNull { abiOf(it) }.toSet()
        if (present.size <= 1) return apks
        val chosen = Build.SUPPORTED_ABIS.firstOrNull { it in present } ?: return apks
        log(Level.STEP, "Device ABI filter: keeping $chosen only")
        return apks.filter {
            val a = abiOf(it)
            val keep = a == null || a == chosen
            if (!keep) { log(Level.WARN, "Skipping ${it.name}"); it.delete() }
            keep
        }
    }

    // ---------- merge (REAndroid ARSCLib) ----------

    private fun merge(dir: File, out: File) {
        ui.progress(40, "Loading split modules")
        log(Level.STEP, "Loading split modules")
        val bundle = Class.forName("com.reandroid.apk.ApkBundle").getDeclaredConstructor().newInstance()
        attachLogger(bundle)
        if (!Refl.attempt(bundle, "loadApkDirectory", dir) && !Refl.attempt(bundle, "loadApkDirectory", dir, false))
            Refl.call(bundle, "loadApkDirectory", dir)

        ui.progress(50, "Merging resources & dex")
        log(Level.STEP, "Merging modules (resources, dex, native libs, assets)")
        val module = Refl.call(bundle, "mergeModules")
            ?: throw IllegalStateException("Merge engine returned nothing")

        ui.progress(62, "Cleaning manifest")
        log(Level.STEP, "Removing old signatures")
        val sig = Pattern.compile("^META-INF/.+\\.(([MS]F)|(RSA)|(DSA)|(EC))$")
        if (!Refl.attempt(Refl.tryCall(module, "getZipEntryMap"), "removeIf", sig))
            log(Level.VERBOSE, "Signature removal not supported by engine (will be replaced when signing)")
        cleanManifest(module)

        ui.progress(68, "Writing merged APK")
        log(Level.STEP, "Writing merged APK")
        Refl.call(module, "writeApk", out)
        Refl.attempt(module, "close")
        Refl.attempt(bundle, "close")
    }

    private fun attachLogger(bundle: Any) {
        try {
            val cls = Class.forName("com.reandroid.apk.APKLogger")
            val proxy = Proxy.newProxyInstance(cls.classLoader, arrayOf(cls)) { p, m, a ->
                when (m.name) {
                    "toString" -> "APKLogger"
                    "hashCode" -> System.identityHashCode(p)
                    "equals" -> p === a?.getOrNull(0)
                    else -> {
                        val msg = a?.getOrNull(0)?.toString().orEmpty()
                        when {
                            m.name.contains("error", true) -> {
                                val t = a?.getOrNull(1) as? Throwable
                                log(Level.ERROR, msg + (t?.message?.let { ": $it" } ?: ""))
                            }
                            m.name.contains("verbose", true) -> if (Prefs.verboseLogs && msg.isNotBlank()) log(Level.VERBOSE, msg)
                            msg.isNotBlank() -> log(Level.INFO, msg)
                        }
                        null
                    }
                }
            }
            if (!Refl.attempt(bundle, "setAPKLogger", proxy)) log(Level.VERBOSE, "Engine logger not available")
        } catch (t: Throwable) {
            log(Level.VERBOSE, "Engine logger not available")
        }
    }

    private val splitMeta = setOf(
        "com.android.vending.splits.required", "com.android.vending.splits",
        "com.android.stamp.source", "com.android.stamp.type",
        "com.android.vending.derived.apk.id", "com.android.dynamic.apk.fused.modules"
    )
    private val splitAttrs = setOf("isSplitRequired", "requiredSplitTypes", "splitTypes", "isFeatureSplit", "split")

    private fun cleanManifest(module: Any) {
        log(Level.STEP, "Patching AndroidManifest.xml")
        val manifest = Refl.tryCall(module, "getAndroidManifest") ?: Refl.tryCall(module, "getAndroidManifestBlock")
        if (manifest == null) { log(Level.WARN, "Manifest not accessible, skipping patch"); return }
        var removed = 0
        val manifestEl = Refl.tryCall(manifest, "getManifestElement")
        val appEl = Refl.tryCall(manifest, "getApplicationElement")
        listOfNotNull(manifestEl, appEl).forEach { removed += removeAttrs(it) }

        if (appEl != null) {
            val children = Refl.asList(Refl.tryCall(appEl, "listElements", "meta-data"))
                .ifEmpty { Refl.asList(Refl.tryCall(appEl, "listElements")).filter { tagOf(it) == "meta-data" } }
            children.forEach { el ->
                val nameAttr = attrs(el).firstOrNull { attrName(it) == "name" }
                val value = nameAttr?.let { (Refl.tryCall(it, "getValueAsString") ?: Refl.tryCall(it, "getValueString"))?.toString() }
                if (value != null && value in splitMeta) {
                    if (Refl.attempt(appEl, "removeElement", el) || Refl.attempt(el, "removeSelf")) {
                        removed++; log(Level.INFO, "Removed meta-data: $value")
                    }
                }
            }
        }
        Refl.attempt(manifest, "setExtractNativeLibs", true)
        Refl.attempt(manifest, "refresh")
        log(Level.SUCCESS, "Manifest patched ($removed item(s) removed)")
    }

    private fun tagOf(el: Any): String? =
        (Refl.tryCall(el, "getName") ?: Refl.tryCall(el, "getTag"))?.toString()?.substringAfter(':')

    private fun attrs(el: Any): List<Any> =
        Refl.asList(Refl.tryCall(el, "listAttributes")).ifEmpty { Refl.asList(Refl.tryCall(el, "getAttributes")) }

    private fun attrName(a: Any): String? = Refl.tryCall(a, "getName")?.toString()?.substringAfter(':')

    private fun removeAttrs(el: Any): Int {
        var n = 0
        attrs(el).filter { attrName(it) in splitAttrs }.forEach { a ->
            if (Refl.attempt(el, "removeAttribute", a)) { n++; log(Level.INFO, "Removed attribute: ${attrName(a)}") }
        }
        return n
    }

    // ---------- output ----------

    private fun readInfo(apk: File): Pair<String, String> {
        val pm = ctx.packageManager
        val pi = pm.getPackageArchiveInfo(apk.absolutePath, 0) ?: return "app" to "0"
        val ai = pi.applicationInfo
        var label = pi.packageName ?: "app"
        if (ai != null) {
            ai.sourceDir = apk.absolutePath; ai.publicSourceDir = apk.absolutePath
            label = try { ai.loadLabel(pm).toString() } catch (_: Throwable) { label }
        }
        log(Level.INFO, "Package: ${pi.packageName}  Version: ${pi.versionName}")
        return label to (pi.versionName ?: "0")
    }

    private fun save(file: File, name: String, mime: String = "application/vnd.android.package-archive"): String {
        Prefs.outputUri?.let { s ->
            try {
                val tree = DocumentFile.fromTreeUri(ctx, Uri.parse(s))
                if (tree != null && tree.canWrite()) {
                    tree.findFile(name)?.delete()
                    val doc = tree.createFile(mime, name)
                        ?: throw IllegalStateException("createFile failed")
                    ctx.contentResolver.openOutputStream(doc.uri)!!.use { o -> file.inputStream().use { it.copyTo(o) } }
                    return "${Prefs.outputLabel()}/${doc.name ?: name}"
                }
                log(Level.WARN, "Output folder not writable, using default folder")
            } catch (e: Exception) {
                log(Level.WARN, "Could not save to chosen folder (${e.message}), using default folder")
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ApksToApk")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Cannot create file in Downloads")
            ctx.contentResolver.openOutputStream(uri)!!.use { o -> file.inputStream().use { it.copyTo(o) } }
            return "Download/ApksToApk/$name"
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ApksToApk")
        val target = try { dir.mkdirs(); File(dir, name).also { file.copyTo(it, true) } } catch (e: Exception) {
            File(ctx.getExternalFilesDir("output"), name).also { file.copyTo(it, true) }
        }
        return target.absolutePath
    }
}
