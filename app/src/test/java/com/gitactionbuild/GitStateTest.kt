package com.gitactionbuild

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GitStateTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun kinds(repo: File) = changesOf(repo).associate { it.path to it.kind }

    @Test
    fun cleanRepoHasNoChanges() {
        val repo = tmp.newFolder("r1")
        File(repo, "a.txt").writeText("one")
        saveSnap(repo, takeSnap(repo))
        assertTrue(changesOf(repo).isEmpty())
    }

    @Test
    fun detectsAddedModifiedAndDeleted() {
        val repo = tmp.newFolder("r2")
        File(repo, "keep.txt").writeText("same")
        File(repo, "edit.txt").writeText("old")
        File(repo, "gone.txt").writeText("bye")
        saveSnap(repo, takeSnap(repo))

        File(repo, "edit.txt").writeText("a much longer new text")
        File(repo, "gone.txt").delete()
        File(repo, "sub").mkdirs()
        File(repo, "sub/new.txt").writeText("hello")

        val k = kinds(repo)
        assertEquals(3, k.size)
        assertEquals('M', k["edit.txt"])
        assertEquals('D', k["gone.txt"])
        assertEquals('A', k["sub/new.txt"])
    }

    @Test
    fun touchedFileWithSameContentIsNotAChange() {
        val repo = tmp.newFolder("r3")
        val f = File(repo, "a.txt")
        f.writeText("content")
        saveSnap(repo, takeSnap(repo))
        f.setLastModified(f.lastModified() + 60000)
        assertTrue(changesOf(repo).isEmpty())
    }

    @Test
    fun markCleanClearsOneFile() {
        val repo = tmp.newFolder("r4")
        File(repo, "a.txt").writeText("x")
        File(repo, "b.txt").writeText("y")
        saveSnap(repo, takeSnap(repo))
        File(repo, "a.txt").writeText("changed text")
        File(repo, "b.txt").writeText("changed text too")
        markClean(repo, File(repo, "a.txt"))
        val k = kinds(repo)
        assertEquals(1, k.size)
        assertEquals('M', k["b.txt"])
    }

    @Test
    fun repoWithoutSnapshotStartsClean() {
        val repo = tmp.newFolder("r5")
        File(repo, "a.txt").writeText("x")
        assertTrue(changesOf(repo).isEmpty())
        assertNotNull(loadSnap(repo))
    }

    @Test
    fun agoReadsHumanTimes() {
        val t = isoMs("2026-01-01T00:00:00Z")
        assertTrue(t > 0)
        assertEquals("just now", ago("2026-01-01T00:00:00Z", t + 5000))
        assertEquals("5m ago", ago("2026-01-01T00:00:00Z", t + 5 * 60 * 1000))
        assertEquals("2h ago", ago("2026-01-01T00:00:00Z", t + 2 * 3600 * 1000L))
        assertEquals("3d ago", ago("2026-01-01T00:00:00Z", t + 3 * 86400 * 1000L))
        assertEquals("", ago("not a date"))
    }

    @Test
    fun fmtDurAndSize() {
        assertEquals("45s", fmtDur(45))
        assertEquals("1m 05s", fmtDur(65))
        assertEquals("1h 01m", fmtDur(3660))
        assertEquals("512 B", fmtSize(512))
        assertEquals("2 KB", fmtSize(2048))
        assertEquals("1.5 MB", fmtSize(1572864))
    }

    @Test
    fun firstLineAndBranch() {
        assertEquals("Fix bug", firstLine("Fix bug\n\nlong body"))
        val repo = tmp.newFolder("r6")
        assertEquals("main", branchOf(repo))
        File(repo, ".gab").writeText("me/app\ndevelop")
        assertEquals("develop", branchOf(repo))
    }
}
