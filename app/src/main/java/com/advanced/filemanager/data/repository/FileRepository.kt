package com.advanced.filemanager.data.repository

import com.advanced.filemanager.data.model.FileEntry
import com.advanced.filemanager.data.model.FolderPlacement
import com.advanced.filemanager.data.model.SortOrder
import com.advanced.filemanager.data.model.sortEntries
import com.advanced.filemanager.data.model.toEntry
import com.advanced.filemanager.filesystem.FileOpsException
import java.io.File

class FileRepository {
    fun list(dir: File, showHidden: Boolean, order: SortOrder, placement: FolderPlacement): Result<List<FileEntry>> {
        if (!dir.exists()) return Result.failure(FileOpsException("This folder no longer exists."))
        if (!dir.isDirectory) return Result.failure(FileOpsException("This location is not a folder."))
        val children = try {
            dir.listFiles()
        } catch (e: SecurityException) {
            null
        }
        if (children == null) {
            return Result.failure(
                FileOpsException("Cannot read this folder. Android restricts access to some locations, or storage access has not been granted.")
            )
        }
        val entries = children.filter { showHidden || !it.name.startsWith(".") }.map { it.toEntry() }
        return Result.success(sortEntries(entries, order, placement))
    }
}
