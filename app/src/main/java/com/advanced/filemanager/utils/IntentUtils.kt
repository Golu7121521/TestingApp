package com.advanced.filemanager.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.advanced.filemanager.data.model.fileExtension
import java.io.File

fun mimeTypeOf(name: String): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileExtension(name)) ?: "application/octet-stream"

fun uriFor(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

/** Opens a file with another app. Returns an error message or null on success. */
fun openExternally(context: Context, file: File, chooser: Boolean): String? {
    return try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(context, file), mimeTypeOf(file.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val launch = if (chooser) Intent.createChooser(intent, "Open with") else intent
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        null
    } catch (e: ActivityNotFoundException) {
        "No installed app can open this file type."
    } catch (e: Exception) {
        "Cannot open file: ${e.message}"
    }
}

/** Shares files. Returns an error message or null on success. */
fun shareFiles(context: Context, files: List<File>): String? {
    val onlyFiles = files.filter { it.isFile }
    if (onlyFiles.isEmpty()) return "Folders cannot be shared directly. Compress them first."
    return try {
        val intent = if (onlyFiles.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeTypeOf(onlyFiles[0].name)
                putExtra(Intent.EXTRA_STREAM, uriFor(context, onlyFiles[0]))
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(onlyFiles.map { uriFor(context, it) }))
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(intent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        null
    } catch (e: Exception) {
        "Cannot share: ${e.message}"
    }
}
