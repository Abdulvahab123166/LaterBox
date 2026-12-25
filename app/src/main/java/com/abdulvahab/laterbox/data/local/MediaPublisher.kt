package com.abdulvahab.laterbox.data.local

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.abdulvahab.laterbox.data.model.sanitizeFileName
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Publishes completed downloads into public Downloads/LaterBox/ so files appear
 * immediately in the phone's Files / Gallery / Music apps and survive app updates.
 */
object MediaPublisher {
    private const val SUBFOLDER = "LaterBox"

    data class PublishedFile(
        val uriString: String,
        val displayPath: String,
        val sizeBytes: Long
    )

    fun publishToDownloads(
        context: Context,
        sourceFile: File,
        desiredTitle: String,
        ext: String,
        isAudioOnly: Boolean
    ): Result<PublishedFile> = runCatching {
        require(sourceFile.exists() && sourceFile.length() > 0L) {
            "Downloaded file is empty or missing"
        }

        val cleanExt = ext.lowercase().trimStart('.').ifBlank { if (isAudioOnly) "m4a" else "mp4" }
        val mimeType = when (cleanExt) {
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "opus" -> "audio/opus"
            "webm" -> if (isAudioOnly) "audio/webm" else "video/webm"
            "mkv" -> "video/x-matroska"
            else -> if (isAudioOnly) "audio/mp4" else "video/mp4"
        }
        val fileName = "${sanitizeFileName(desiredTitle)}.$cleanExt"
        val sizeBytes = sourceFile.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create destination entry in Downloads/$SUBFOLDER")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: error("Failed to open output stream for Downloads entry")

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }

            PublishedFile(
                uriString = uri.toString(),
                displayPath = "Downloads/$SUBFOLDER/$fileName",
                sizeBytes = sizeBytes
            )
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                SUBFOLDER
            ).apply { mkdirs() }

            var target = File(dir, fileName)
            var counter = 1
            while (target.exists()) {
                target = File(dir, "${sanitizeFileName(desiredTitle)} ($counter).$cleanExt")
                counter++
            }

            FileInputStream(sourceFile).use { input ->
                FileOutputStream(target).use { out ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(target.absolutePath),
                arrayOf(mimeType),
                null
            )

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                target
            )
            PublishedFile(
                uriString = uri.toString(),
                displayPath = target.absolutePath,
                sizeBytes = sizeBytes
            )
        }
    }

    fun deleteMedia(context: Context, uriString: String, savedPath: String) {
        if (uriString.startsWith("content://")) {
            runCatching {
                context.contentResolver.delete(Uri.parse(uriString), null, null)
            }
        }
        if (savedPath.startsWith("/")) {
            runCatching { File(savedPath).delete() }
        }
    }

    fun openExternal(context: Context, uriString: String, isAudioOnly: Boolean) {
        if (uriString.isBlank()) return
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, if (isAudioOnly) "audio/*" else "video/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Open with")) }
    }

    fun shareMedia(context: Context, uriString: String, title: String, isAudioOnly: Boolean) {
        if (uriString.isBlank()) return
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (isAudioOnly) "audio/*" else "video/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
