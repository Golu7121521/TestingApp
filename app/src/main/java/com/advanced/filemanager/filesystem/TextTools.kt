package com.advanced.filemanager.filesystem

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class TextSearchOptions(
    val caseSensitive: Boolean = false,
    val wholeWord: Boolean = false,
    val regex: Boolean = false
)

object TextSearch {
    /** Throws java.util.regex.PatternSyntaxException for invalid regular expressions. */
    fun compile(query: String, o: TextSearchOptions): Regex {
        require(query.isNotEmpty()) { "Empty query" }
        var p = if (o.regex) query else Regex.escape(query)
        if (o.wholeWord) p = "(?<![\\w])(?:" + p + ")(?![\\w])"
        val opts = if (o.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        return Regex(p, opts)
    }

    fun findAll(text: String, query: String, o: TextSearchOptions): List<IntRange> {
        if (query.isEmpty()) return emptyList()
        return compile(query, o).findAll(text).filter { it.value.isNotEmpty() }.map { it.range }.toList()
    }

    fun replaceAll(text: String, query: String, replacement: String, o: TextSearchOptions): Pair<String, Int> {
        if (query.isEmpty()) return text to 0
        val regex = compile(query, o)
        val count = regex.findAll(text).count { it.value.isNotEmpty() }
        if (count == 0) return text to 0
        val rep = if (o.regex) replacement else Regex.escapeReplacement(replacement)
        return regex.replace(text, rep) to count
    }

    /** Replaces the match located exactly at [range]. Returns null if no such match exists. */
    fun replaceAt(text: String, range: IntRange, query: String, replacement: String, o: TextSearchOptions): String? {
        val regex = compile(query, o)
        val m = regex.find(text, range.first) ?: return null
        if (m.range != range) return null
        val rep = if (o.regex) m.value.replaceFirst(regex, replacement) else replacement
        return text.substring(0, range.first) + rep + text.substring(range.last + 1)
    }
}

data class LoadedText(val text: String, val charset: Charset, val hasBom: Boolean, val crlf: Boolean, val truncated: Boolean)

object TextIO {
    const val MAX_EDIT_BYTES = 1024 * 1024

    fun isBinary(file: File): Boolean {
        val buf = ByteArray(8192)
        val n = file.inputStream().use { it.read(buf) }
        if (n <= 0) return false
        if (n >= 2) {
            val a = buf[0].toInt() and 0xFF
            val b = buf[1].toInt() and 0xFF
            if ((a == 0xFF && b == 0xFE) || (a == 0xFE && b == 0xFF)) return false
        }
        for (i in 0 until n) if (buf[i].toInt() == 0) return true
        return false
    }

    fun load(file: File, maxBytes: Int = MAX_EDIT_BYTES): LoadedText {
        val length = file.length()
        val truncated = length > maxBytes
        val want = if (truncated) maxBytes else length.toInt()
        var bytes = ByteArray(want)
        file.inputStream().use { input ->
            var off = 0
            while (off < want) {
                val n = input.read(bytes, off, want - off)
                if (n < 0) break
                off += n
            }
            if (off < want) bytes = bytes.copyOf(off)
        }
        var start = 0
        var charset: Charset = Charsets.UTF_8
        var bom = false
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            start = 3; bom = true
        } else if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            start = 2; bom = true; charset = Charsets.UTF_16LE
        } else if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            start = 2; bom = true; charset = Charsets.UTF_16BE
        }
        var end = bytes.size
        if (truncated && charset == Charsets.UTF_8) {
            var guard = 0
            while (end > start && guard < 4 && (bytes[end - 1].toInt() and 0xC0) == 0x80) { end--; guard++ }
            if (end > start && (bytes[end - 1].toInt() and 0x80) != 0) end--
        }
        val slice = ByteBuffer.wrap(bytes, start, end - start)
        var text: String
        try {
            text = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(slice).toString()
        } catch (e: CharacterCodingException) {
            charset = Charsets.ISO_8859_1
            text = String(bytes, start, end - start, charset)
        }
        val crlf = text.contains("\r\n")
        if (crlf) text = text.replace("\r\n", "\n")
        return LoadedText(text, charset, bom, crlf, truncated)
    }

    fun save(file: File, text: String, charset: Charset, bom: Boolean, crlf: Boolean) {
        val content = if (crlf) text.replace("\n", "\r\n") else text
        val body = content.toByteArray(charset)
        val prefix = if (!bom) ByteArray(0) else when (charset) {
            Charsets.UTF_8 -> byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
            Charsets.UTF_16LE -> byteArrayOf(0xFF.toByte(), 0xFE.toByte())
            Charsets.UTF_16BE -> byteArrayOf(0xFE.toByte(), 0xFF.toByte())
            else -> ByteArray(0)
        }
        val tmp = File(file.absoluteFile.parentFile, file.name + ".part")
        try {
            tmp.outputStream().use { it.write(prefix); it.write(body) }
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: Exception) {
            tmp.delete()
            throw FileOpsException("Could not save \"${file.name}\": ${e.message}")
        }
    }
}
