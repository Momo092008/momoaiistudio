package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ExportOutcome(
    val success: Boolean,
    val displayLocation: String,
    val message: String,
)

/**
 * Real MP4 download & share helper using scoped MediaStore (zero broad storage permissions)
 * and FileProvider.
 */
object VideoExporter {

    fun sanitizeFileName(rawTitle: String): String {
        val cleaned = rawTitle
            .trim()
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .take(40)
        return if (cleaned.isEmpty()) "Momo_Cartoon_Story" else cleaned
    }

    suspend fun saveToGallery(
        context: Context,
        sourceFile: File,
        storyTitle: String,
    ): ExportOutcome = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext ExportOutcome(
                success = false,
                displayLocation = "",
                message = "No rendered MP4 file found yet. Please render the video first.",
            )
        }

        val fileName = "${sanitizeFileName(storyTitle)}_${System.currentTimeMillis() % 10000}.mp4"

        return@withContext try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MomoAIStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext ExportOutcome(
                        success = false,
                        displayLocation = "",
                        message = "Could not create MediaStore entry for download.",
                    )

                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: error("Output stream was null")

                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)

                ExportOutcome(
                    success = true,
                    displayLocation = "Movies/MomoAIStudio/$fileName",
                    message = "Saved MP4 to Movies/MomoAIStudio/$fileName",
                )
            } else {
                val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?.let { File(it, "MomoAIStudio") }
                    ?.apply { mkdirs() }
                    ?: File(context.filesDir, "exports").apply { mkdirs() }
                val dest = File(targetDir, fileName)
                sourceFile.copyTo(dest, overwrite = true)
                ExportOutcome(
                    success = true,
                    displayLocation = dest.absolutePath,
                    message = "Saved MP4 to ${dest.name}",
                )
            }
        } catch (e: Exception) {
            ExportOutcome(
                success = false,
                displayLocation = "",
                message = "Download failed: ${e.localizedMessage ?: "Storage error"}",
            )
        }
    }

    fun buildShareIntent(context: Context, videoFile: File, storyTitle: String): Intent? {
        if (!videoFile.exists() || videoFile.length() == 0L) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            videoFile,
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, storyTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
