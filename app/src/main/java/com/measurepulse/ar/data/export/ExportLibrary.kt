package com.measurepulse.ar.data.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Exported files live in files/exports (not cache) so the Projects gallery can list and re-share them. */
object ExportLibrary {
    private val mimeTypes = mapOf("pdf" to "application/pdf", "csv" to "text/csv", "dxf" to "application/dxf", "jpg" to "image/jpeg")

    fun dir(context: Context): File = File(context.filesDir, "exports").apply { mkdirs() }

    fun list(context: Context): List<File> =
        dir(context).listFiles { f -> f.extension.lowercase() in mimeTypes }?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun safeName(title: String): String =
        title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(40).ifEmpty { "Room" }

    fun mimeType(file: File): String = mimeTypes[file.extension.lowercase()] ?: "application/octet-stream"

    fun shareIntent(context: Context, file: File, title: String = "Share ${file.extension.uppercase()}"): Intent =
        share(context, file, file.nameWithoutExtension.replace('_', ' '), null, title)

    /** Shares a measurement as text, with its photo when there is one. */
    fun shareReading(context: Context, text: String, photo: File?): Intent =
        if (photo != null && photo.exists()) share(context, photo, text, text, "Share measurement")
        else Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share measurement")

    private fun share(context: Context, file: File, subject: String, text: String?, title: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType(file)
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            text?.let { putExtra(Intent.EXTRA_TEXT, it) }
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun openIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeType(file)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
