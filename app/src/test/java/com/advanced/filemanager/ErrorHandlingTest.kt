package com.advanced.filemanager

import com.advanced.filemanager.data.model.FolderPlacement
import com.advanced.filemanager.data.model.SortOrder
import com.advanced.filemanager.data.model.sortEntries
import com.advanced.filemanager.data.model.toEntry
import com.advanced.filemanager.data.repository.FileRepository
import com.advanced.filemanager.filesystem.FileOps
import com.advanced.filemanager.filesystem.FileOpsException
import com.advanced.filemanager.utils.formatSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ErrorHandlingTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun listingMissingFolderGivesUsefulError() {
        val r = FileRepository().list(File(tmp.root, "missing"), false, SortOrder.NAME_ASC, FolderPlacement.FIRST)
        assertTrue(r.isFailure)
        assertTrue(r.exceptionOrNull()!!.message!!.contains("no longer exists"))
    }

    @Test fun listingAFileGivesError() {
        val f = tmp.newFile("x.txt")
        assertTrue(FileRepository().list(f, false, SortOrder.NAME_ASC, FolderPlacement.FIRST).isFailure)
    }

    @Test fun unwritableFolderIsReportedNotCrashed() {
        val d = tmp.newFolder("ro")
        d.setWritable(false)
        assumeTrue(!d.canWrite())
        try {
            FileOps.createFile(d, "a.txt")
            assertTrue(false)
        } catch (e: FileOpsException) {
            assertTrue(e.message!!.isNotEmpty())
        } finally {
            d.setWritable(true)
        }
    }

    @Test fun hiddenFilesFilteredAndSorted() {
        File(tmp.root, ".h").writeText("1")
        File(tmp.root, "b.txt").writeText("22")
        File(tmp.root, "a").mkdirs()
        val repo = FileRepository()
        val shown = repo.list(tmp.root, false, SortOrder.NAME_ASC, FolderPlacement.FIRST).getOrThrow()
        assertEquals(listOf("a", "b.txt"), shown.map { it.name })
        val all = repo.list(tmp.root, true, SortOrder.SIZE_BIG, FolderPlacement.LAST).getOrThrow()
        assertEquals("a", all.last().name)
        assertFalse(all.isEmpty())
    }

    @Test fun sortFoldersFirstAndLast() {
        val e = listOf(File(tmp.newFolder("zdir")), tmp.newFile("a.txt")).map { it.toEntry() }
        assertEquals("zdir", sortEntries(e, SortOrder.NAME_ASC, FolderPlacement.FIRST).first().name)
        assertEquals("zdir", sortEntries(e, SortOrder.NAME_ASC, FolderPlacement.LAST).last().name)
    }

    @Test fun sizeFormatting() {
        assertEquals("512 B", formatSize(512))
        assertEquals("1.0 KB", formatSize(1024))
        assertEquals("1.5 MB", formatSize(1_572_864))
    }
}
