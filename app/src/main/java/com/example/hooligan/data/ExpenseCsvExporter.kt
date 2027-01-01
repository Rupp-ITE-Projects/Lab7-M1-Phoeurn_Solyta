package com.example.hooligan.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.example.hooligan.Expense
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ExportResult(
    val fileName: String,
    val downloadsLocation: String,
    val privateFilePath: String,
    val exportedCount: Int,
    val exportedAtMillis: Long
)

class ExpenseCsvExporter(private val context: Context) {

    companion object {
        const val EXPORT_FILE_NAME = "expenses-solyta.csv"

        fun buildCsv(expenses: List<Expense>): String {
            val builder = StringBuilder()
            builder.appendLine("date,category,amount,currency,remark")
            expenses.forEach { expense ->
                val dateStr = expense.date.format(DateTimeFormatter.ISO_LOCAL_DATE)
                val amountStr = if (expense.amount % 1.0 == 0.0) {
                    expense.amount.toLong().toString()
                } else {
                    String.format(Locale.US, "%.2f", expense.amount)
                }
                val row = listOf(
                    escapeCsv(dateStr),
                    escapeCsv(expense.category),
                    escapeCsv(amountStr),
                    escapeCsv(expense.currency),
                    escapeCsv(expense.remark.orEmpty())
                ).joinToString(",")
                builder.appendLine(row)
            }
            return builder.toString()
        }

        private fun escapeCsv(value: String): String {
            val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
            return if (needsQuotes) {
                "\"${value.replace("\"", "\"\"")}\""
            } else {
                value
            }
        }
    }

    suspend fun export(expenses: List<Expense>): ExportResult = withContext(Dispatchers.IO) {
        val csvContent = buildCsv(expenses)

        // 1. Write to the app's own private storage (filesDir)
        val privateFile = File(context.filesDir, EXPORT_FILE_NAME)
        privateFile.writeText(csvContent, Charsets.UTF_8)

        // 2. Save a copy in the phone's Downloads folder via MediaStore (no permissions required on API 30+)
        val savedDisplayName = copyToDownloads(privateFile)
        val nowMillis = System.currentTimeMillis()

        ExportResult(
            fileName = savedDisplayName,
            downloadsLocation = "Downloads/$savedDisplayName",
            privateFilePath = privateFile.absolutePath,
            exportedCount = expenses.size,
            exportedAtMillis = nowMillis
        )
    }

    private fun copyToDownloads(sourceFile: File): String {
        val resolver = context.contentResolver

        // Remove any prior copy owned by our app so Downloads stays clean
        runCatching {
            resolver.delete(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                "${MediaStore.Downloads.DISPLAY_NAME} = ?",
                arrayOf(EXPORT_FILE_NAME)
            )
        }

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, EXPORT_FILE_NAME)
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }

        val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Could not create file in Downloads")

        try {
            resolver.openOutputStream(uri)?.use { outputStream ->
                sourceFile.inputStream().use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            } ?: throw IOException("Could not open Downloads output stream")

            val completedValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, completedValues, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }

        return queryDisplayName(uri) ?: EXPORT_FILE_NAME
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.Downloads.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
