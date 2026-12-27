package com.ahmed.exfileexplorer.data.fs

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.SortConfig
import com.ahmed.exfileexplorer.data.model.SortField
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {
    private val dateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    }
    private val dayFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    }
    private val multipleHandlersCache = ConcurrentHashMap<String, Boolean>()

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "—"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceAtMost(units.size)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return String.format(Locale.US, if (value >= 100) "%.0f %s" else "%.1f %s", value, units[digitGroups - 1])
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return dateFormat.get()?.format(Date(millis)) ?: "—"
    }

    fun formatDay(millis: Long): String {
        if (millis <= 0L) return "Unknown"
        return dayFormat.get()?.format(Date(millis)) ?: "Unknown"
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "0s"
        val m = seconds / 60
        val s = seconds % 60
        return if (m >= 60) "${m / 60}h ${m % 60}m" else if (m > 0) "${m}m ${s}s" else "${s}s"
    }

    fun formatMs(ms: Int): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val m = totalSec / 60
        val s = totalSec % 60
        return String.format(Locale.US, "%d:%02d", m, s)
    }

    fun filePermissions(file: File): String {
        val r = if (file.canRead()) 'r' else '-'
        val w = if (file.canWrite()) 'w' else '-'
        val x = if (file.canExecute()) 'x' else '-'
        val d = if (file.isDirectory) 'd' else '-'
        return "$d$r$w$x"
    }

    fun guessMimeType(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext.isEmpty()) return "*/*"
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "md", "log", "kt", "java", "py", "js", "ts", "sql", "sh", "toml", "yaml", "yml", "srt" -> "text/plain"
            "zip" -> "application/zip"
            "rar" -> "application/x-rar-compressed"
            "7z" -> "application/x-7z-compressed"
            "db", "sqlite", "sqlite3" -> "application/octet-stream"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        }
    }

    fun computeChecksum(file: File, algorithm: String): String {
        return runCatching {
            val digest = MessageDigest.getInstance(algorithm)
            FileInputStream(file).use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("Error")
    }

    fun matchesWildcard(name: String, pattern: String): Boolean {
        if (pattern.isBlank()) return true
        val regexStr = buildString {
            append("^")
            for (ch in pattern.trim()) {
                when (ch) {
                    '*' -> append(".*")
                    '?' -> append(".")
                    '.', '(', ')', '+', '|', '^', '$', '[', ']', '{', '}', '\\' -> append("\\").append(ch)
                    else -> append(ch)
                }
            }
            append("$")
        }
        return runCatching {
            Regex(regexStr, RegexOption.IGNORE_CASE).matches(name)
        }.getOrDefault(name.contains(pattern, ignoreCase = true))
    }

    fun sortItems(items: List<FileItem>, config: SortConfig): List<FileItem> {
        val comparator = Comparator<FileItem> { a, b ->
            if (config.foldersFirst && a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val cmp = when (config.field) {
                SortField.NAME -> a.name.compareTo(b.name, ignoreCase = true)
                SortField.SIZE -> a.size.compareTo(b.size)
                SortField.DATE -> a.lastModified.compareTo(b.lastModified)
                SortField.TYPE -> a.extension.compareTo(b.extension, ignoreCase = true)
                    .let { if (it == 0) a.name.compareTo(b.name, ignoreCase = true) else it }
            }
            if (config.ascending) cmp else -cmp
        }
        return items.sortedWith(comparator)
    }

    fun getFileProviderUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun getCachedMultipleHandlers(mimeType: String): Boolean =
        multipleHandlersCache[mimeType] ?: false

    fun hasMultipleHandlers(context: Context, mimeType: String): Boolean {
        if (mimeType == "*/*" || mimeType.isBlank()) return false
        return multipleHandlersCache.getOrPut(mimeType) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply { type = mimeType }
                val resolved = context.packageManager.queryIntentActivities(intent, 0)
                resolved.size > 1
            }.getOrDefault(false)
        }
    }

    fun uniqueChildFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val base = desiredName.substringBeforeLast('.', desiredName)
        val ext = if (desiredName.contains('.')) ".${desiredName.substringAfterLast('.')}" else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($counter)$ext")
            counter++
        }
        return candidate
    }
}
