package com.advanced.filemanager

import com.advanced.filemanager.filesystem.SearchCriteria
import com.advanced.filemanager.filesystem.SearchEngine
import com.advanced.filemanager.filesystem.TextIO
import com.advanced.filemanager.filesystem.TextSearch
import com.advanced.filemanager.filesystem.TextSearchOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.regex.PatternSyntaxException

class SearchAndReplaceTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun run(c: SearchCriteria): List<String> = runBlocking {
        val hits = mutableListOf<String>()
        SearchEngine.search(c, { _, _ -> }) { hits.add(it.name) }
        hits.sorted()
    }

    private fun setup(): File {
        val r = tmp.newFolder("root")
        File(r, "Report.txt").writeText("a")
        File(r, "photo.JPG").writeText("b".repeat(2000))
        File(r, ".hidden.txt").writeText("c")
        File(r, "sub").mkdirs()
        File(r, "sub/report2.txt").writeText("d")
        return r
    }

    @Test fun searchByNameCaseInsensitive() {
        assertEquals(listOf("Report.txt", "report2.txt"), run(SearchCriteria(query = "report", root = setup())))
    }

    @Test fun searchCaseSensitive() {
        assertEquals(listOf("Report.txt"), run(SearchCriteria(query = "Report", root = setup(), caseSensitive = true)))
    }

    @Test fun searchByExtensionAndSize() {
        val r = setup()
        assertEquals(listOf("photo.JPG"), run(SearchCriteria(root = r, extensions = "jpg")))
        assertEquals(listOf("photo.JPG"), run(SearchCriteria(root = r, minSize = 1000)))
    }

    @Test fun hiddenFilesOnlyWhenEnabled() {
        val r = setup()
        assertFalse(run(SearchCriteria(query = "hidden", root = r)).contains(".hidden.txt"))
        assertTrue(run(SearchCriteria(query = "hidden", root = r, includeHidden = true)).contains(".hidden.txt"))
    }

    @Test fun replaceAllPlain() {
        val (t, n) = TextSearch.replaceAll("one two one", "one", "1", TextSearchOptions())
        assertEquals("1 two 1", t)
        assertEquals(2, n)
    }

    @Test fun wholeWordAndCase() {
        val o = TextSearchOptions(caseSensitive = true, wholeWord = true)
        assertEquals(2, TextSearch.findAll("cat concat Cat cat_x cat", "cat", o).size)
    }

    @Test fun regexReplaceWithGroups() {
        val (t, n) = TextSearch.replaceAll("a1 b22", "([a-z])(\\d+)", "$2$1", TextSearchOptions(regex = true))
        assertEquals("1a 22b", t)
        assertEquals(2, n)
    }

    @Test fun invalidRegexThrows() {
        try { TextSearch.findAll("x", "(", TextSearchOptions(regex = true)); fail() } catch (e: PatternSyntaxException) {}
    }

    @Test fun replaceSingleOccurrence() {
        val text = "aa bb aa"
        val r = TextSearch.findAll(text, "aa", TextSearchOptions())[1]
        assertEquals("aa bb X", TextSearch.replaceAt(text, r, "aa", "X", TextSearchOptions()))
    }

    @Test fun binaryFilesAreDetected() {
        val bin = tmp.newFile("b.bin").apply { writeBytes(byteArrayOf(1, 2, 0, 3)) }
        val txt = tmp.newFile("t.txt").apply { writeText("plain text") }
        assertTrue(TextIO.isBinary(bin))
        assertFalse(TextIO.isBinary(txt))
    }

    @Test fun saveKeepsCrlfAndEncoding() {
        val f = tmp.newFile("w.txt").apply { writeBytes("line1\r\nline2\r\n".toByteArray()) }
        val l = TextIO.load(f)
        assertEquals("line1\nline2\n", l.text)
        TextIO.save(f, l.text + "line3", l.charset, l.hasBom, l.crlf)
        assertEquals("line1\r\nline2\r\nline3", f.readText())
    }
}
