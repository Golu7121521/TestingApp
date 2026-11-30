package com.advanced.filemanager

import com.advanced.filemanager.filesystem.ConflictAction
import com.advanced.filemanager.filesystem.ConflictDecision
import com.advanced.filemanager.filesystem.FileOpsException
import com.advanced.filemanager.filesystem.KeepBothResolver
import com.advanced.filemanager.filesystem.ZipEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipEngineTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun sampleSource(): File {
        val d = tmp.newFolder("project")
        File(d, "a.txt").writeText("alpha")
        File(d, "sub").mkdirs()
        File(d, "sub/b.txt").writeText("beta")
        return d
    }

    @Test fun createAndListZip() = runBlocking {
        val zip = File(tmp.root, "out.zip")
        ZipEngine.create(listOf(sampleSource()), zip) { _, _, _ -> }
        val names = ZipEngine.list(zip).map { it.name }
        assertTrue(names.contains("project/a.txt"))
        assertTrue(names.contains("project/sub/b.txt"))
    }

    @Test fun extractAll() = runBlocking {
        val zip = File(tmp.root, "out.zip")
        ZipEngine.create(listOf(sampleSource()), zip) { _, _, _ -> }
        val dest = tmp.newFolder("dest")
        val r = ZipEngine.extract(zip, dest, null, KeepBothResolver) { _, _, _ -> }
        assertEquals(2, r.extracted)
        assertEquals("beta", File(dest, "project/sub/b.txt").readText())
    }

    @Test fun extractSelectedOnly() = runBlocking {
        val zip = File(tmp.root, "out.zip")
        ZipEngine.create(listOf(sampleSource()), zip) { _, _, _ -> }
        val dest = tmp.newFolder("dest")
        ZipEngine.extract(zip, dest, setOf("project/a.txt"), KeepBothResolver) { _, _, _ -> }
        assertTrue(File(dest, "project/a.txt").exists())
        assertFalse(File(dest, "project/sub/b.txt").exists())
    }

    @Test fun pathTraversalIsBlocked() = runBlocking {
        val zip = File(tmp.root, "evil.zip")
        ZipOutputStream(zip.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("../evil.txt")); z.write("x".toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("ok.txt")); z.write("y".toByteArray()); z.closeEntry()
        }
        val dest = tmp.newFolder("safe")
        val r = ZipEngine.extract(zip, dest, null, KeepBothResolver) { _, _, _ -> }
        assertEquals(1, r.blocked)
        assertEquals(1, r.extracted)
        assertFalse(File(tmp.root, "evil.txt").exists())
        assertTrue(File(dest, "ok.txt").exists())
    }

    @Test fun existingFilesAreNotSilentlyOverwritten() = runBlocking {
        val zip = File(tmp.root, "out.zip")
        ZipEngine.create(listOf(sampleSource()), zip) { _, _, _ -> }
        val dest = tmp.newFolder("dest")
        File(dest, "project").mkdirs()
        File(dest, "project/a.txt").writeText("mine")
        ZipEngine.extract(zip, dest, null, { ConflictDecision(ConflictAction.SKIP) }) { _, _, _ -> }
        assertEquals("mine", File(dest, "project/a.txt").readText())
    }

    @Test fun corruptedArchiveReportsError() {
        val bad = tmp.newFile("bad.zip").apply { writeText("this is not a zip") }
        try { ZipEngine.list(bad); fail() } catch (e: FileOpsException) {
            assertTrue(e.message!!.contains("corrupted"))
        }
    }
}
