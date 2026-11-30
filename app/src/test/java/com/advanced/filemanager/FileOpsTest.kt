package com.advanced.filemanager

import com.advanced.filemanager.filesystem.ConflictAction
import com.advanced.filemanager.filesystem.ConflictDecision
import com.advanced.filemanager.filesystem.FileOps
import com.advanced.filemanager.filesystem.FileOpsException
import com.advanced.filemanager.filesystem.KeepBothResolver
import com.advanced.filemanager.filesystem.OverwriteResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileOpsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun createFile() {
        val f = FileOps.createFile(tmp.root, "a.txt")
        assertTrue(f.isFile)
    }

    @Test fun createFileRejectsDuplicateAndInvalidNames() {
        FileOps.createFile(tmp.root, "a.txt")
        try { FileOps.createFile(tmp.root, "a.txt"); fail() } catch (e: FileOpsException) { assertTrue(e.message!!.contains("exists")) }
        try { FileOps.createFile(tmp.root, "bad/name"); fail() } catch (e: FileOpsException) {}
        try { FileOps.createFile(tmp.root, ""); fail() } catch (e: FileOpsException) {}
    }

    @Test fun createFolder() {
        val d = FileOps.createFolder(tmp.root, "dir")
        assertTrue(d.isDirectory)
    }

    @Test fun renameFile() {
        val f = FileOps.createFile(tmp.root, "a.txt")
        val r = FileOps.rename(f, "b.txt")
        assertFalse(f.exists())
        assertTrue(r.exists())
        assertEquals("b.txt", r.name)
    }

    @Test fun renameToExistingNameFails() {
        val a = FileOps.createFile(tmp.root, "a.txt")
        FileOps.createFile(tmp.root, "b.txt")
        try { FileOps.rename(a, "b.txt"); fail() } catch (e: FileOpsException) {}
        assertTrue(a.exists())
    }

    @Test fun copyFileKeepsOriginal() = runBlocking {
        val src = tmp.newFile("a.txt").apply { writeText("hello") }
        val dest = tmp.newFolder("dest")
        FileOps.transfer(listOf(src), dest, false, KeepBothResolver) { _, _, _ -> }
        assertTrue(src.exists())
        assertEquals("hello", File(dest, "a.txt").readText())
    }

    @Test fun copyFolderRecursively() = runBlocking {
        val src = tmp.newFolder("src")
        File(src, "x").mkdirs()
        File(src, "x/y.txt").writeText("data")
        val dest = tmp.newFolder("dest")
        FileOps.transfer(listOf(src), dest, false, KeepBothResolver) { _, _, _ -> }
        assertEquals("data", File(dest, "src/x/y.txt").readText())
    }

    @Test fun copyIntoItselfIsRejected() = runBlocking {
        val src = tmp.newFolder("src")
        val inner = File(src, "inner").apply { mkdirs() }
        try {
            FileOps.transfer(listOf(src), inner, false, KeepBothResolver) { _, _, _ -> }
            fail()
        } catch (e: FileOpsException) {
            assertTrue(e.message!!.contains("into itself"))
        }
    }

    @Test fun moveFileRemovesOriginal() = runBlocking {
        val src = tmp.newFile("a.txt").apply { writeText("m") }
        val dest = tmp.newFolder("dest")
        FileOps.transfer(listOf(src), dest, true, KeepBothResolver) { _, _, _ -> }
        assertFalse(src.exists())
        assertEquals("m", File(dest, "a.txt").readText())
    }

    @Test fun conflictKeepBothNeverOverwrites() = runBlocking {
        val src = tmp.newFile("a.txt").apply { writeText("new") }
        val dest = tmp.newFolder("dest")
        File(dest, "a.txt").writeText("old")
        FileOps.transfer(listOf(src), dest, false, KeepBothResolver) { _, _, _ -> }
        assertEquals("old", File(dest, "a.txt").readText())
        assertEquals("new", File(dest, "a (1).txt").readText())
    }

    @Test fun conflictOverwriteReplaces() = runBlocking {
        val src = tmp.newFile("a.txt").apply { writeText("new") }
        val dest = tmp.newFolder("dest")
        File(dest, "a.txt").writeText("old")
        FileOps.transfer(listOf(src), dest, false, OverwriteResolver) { _, _, _ -> }
        assertEquals("new", File(dest, "a.txt").readText())
    }

    @Test fun conflictSkipLeavesExisting() = runBlocking {
        val src = tmp.newFile("a.txt").apply { writeText("new") }
        val dest = tmp.newFolder("dest")
        File(dest, "a.txt").writeText("old")
        FileOps.transfer(listOf(src), dest, false, { ConflictDecision(ConflictAction.SKIP) }) { _, _, _ -> }
        assertEquals("old", File(dest, "a.txt").readText())
    }

    @Test fun deleteFileAndFolder() = runBlocking {
        val f = tmp.newFile("a.txt")
        val d = tmp.newFolder("d")
        File(d, "inner.txt").writeText("x")
        FileOps.delete(listOf(f, d)) { _, _, _ -> }
        assertFalse(f.exists())
        assertFalse(d.exists())
    }

    @Test fun uniqueFileNaming() {
        tmp.newFile("a.txt")
        assertEquals("a (1).txt", FileOps.uniqueFile(tmp.root, "a.txt").name)
        assertNotNull(FileOps.uniqueFile(tmp.root, "none.txt"))
    }
}
