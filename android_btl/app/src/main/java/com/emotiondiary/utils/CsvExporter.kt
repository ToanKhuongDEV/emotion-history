package com.emotiondiary.utils

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.emotiondiary.data.entity.DiaryEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CsvExporter — exports diary entries to a CSV file in the Downloads folder.
 *
 * Strategy:
 *  - Android 10+ (API 29+): MediaStore.Downloads with IS_PENDING pattern (scoped storage)
 *    → No WRITE_EXTERNAL_STORAGE permission needed
 *  - Android 8-9 (API 26-28): Direct write to public Downloads directory
 *    → Requires WRITE_EXTERNAL_STORAGE declared with maxSdkVersion="28" in manifest
 *
 * Suspend function safe to call from viewModelScope.launch { }.
 */
object CsvExporter {

    /**
     * Export all diary entries to a timestamped CSV file in Downloads.
     * Returns Pair<success: Boolean, fileName: String>.
     */
    suspend fun export(context: Context, entries: List<DiaryEntry>): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            val filenameFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
            val fileName = "nhat_ky_cam_xuc_${filenameFmt.format(Date())}.csv"
            val csvContent = buildCsvContent(entries)

            val success = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                exportViaMediaStore(context, csvContent, fileName)
            } else {
                exportToDownloadsLegacy(csvContent, fileName)
            }

            Pair(success, fileName)
        }

    /**
     * Build CSV string with Vietnamese header row.
     * Text fields wrapped in double-quotes; internal quotes escaped by doubling ("").
     */
    private fun buildCsvContent(entries: List<DiaryEntry>): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val sb = StringBuilder()

        // Header row — Vietnamese column names
        sb.appendLine("Ngày,Nội dung,Mood,Điểm cảm xúc,Tóm tắt,Lời khuyên")

        for (entry in entries) {
            val date    = dateFmt.format(Date(entry.date))
            val content = "\"${entry.content.replace("\"", "\"\"")}\""
            val mood    = entry.mood ?: ""
            val score   = entry.sentimentScore?.toString() ?: ""
            val summary = "\"${(entry.summary ?: "").replace("\"", "\"\"")}\""
            val advice  = "\"${(entry.advice ?: "").replace("\"", "\"\"")}\""
            sb.appendLine("$date,$content,$mood,$score,$summary,$advice")
        }

        return sb.toString()
    }

    /**
     * Android 10+ (API 29+): write via MediaStore.Downloads (scoped storage).
     * Uses IS_PENDING pattern to atomically finalize the file.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun exportViaMediaStore(context: Context, csvContent: String, fileName: String): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: return false

        return try {
            resolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(csvContent.toByteArray(Charsets.UTF_8))
            }
            // Mark as ready — clears IS_PENDING so the file becomes visible
            val update = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, update, null, null)
            true
        } catch (e: Exception) {
            // Clean up failed/partial entry
            resolver.delete(uri, null, null)
            false
        }
    }

    /**
     * Android 9 and below (API 26-28): direct write to public Downloads directory.
     * WRITE_EXTERNAL_STORAGE permission with maxSdkVersion="28" declared in manifest.
     */
    private fun exportToDownloadsLegacy(csvContent: String, fileName: String): Boolean {
        return try {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val file = File(downloadsDir, fileName)
            FileOutputStream(file).use { fos ->
                fos.write(csvContent.toByteArray(Charsets.UTF_8))
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
