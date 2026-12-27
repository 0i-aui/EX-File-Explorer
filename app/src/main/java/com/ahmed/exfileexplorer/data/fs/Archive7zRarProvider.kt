package com.ahmed.exfileexplorer.data.fs

import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.SortConfig
import com.ahmed.exfileexplorer.data.model.SourceType
import com.github.junrar.Archive
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileOutputStream

/**
 * Real read-only 7z (Commons Compress + XZ) and RAR (Junrar) archive browsing and extraction.
 */
object Archive7zRarProvider {

    fun list7zEntries(archivePath: String, innerPrefix: String, sortConfig: SortConfig, checkedPaths: Set<String>): Result<List<FileItem>> {
        return runCatching {
            val normalized = innerPrefix.trim('/').let { if (it.isEmpty()) "" else "$it/" }
            val dirs = linkedMapOf<String, Long>()
            val files = mutableListOf<FileItem>()

            SevenZFile.Builder().setFile(File(archivePath)).get().use { sz ->
                var entry = sz.nextEntry
                while (entry != null) {
                    val name = entry.name.replace('\\', '/')
                    if (name.startsWith(normalized)) {
                        val rest = name.removePrefix(normalized)
                        if (rest.isNotEmpty()) {
                            val slash = rest.indexOf('/')
                            if (slash >= 0) {
                                val d = rest.substring(0, slash)
                                if (d.isNotEmpty() && d !in dirs) dirs[d] = entry.lastModifiedDate?.time ?: 0L
                            } else if (!entry.isDirectory) {
                                val vp = "$archivePath::$normalized$rest"
                                files.add(
                                    FileItem(
                                        id = vp, name = rest, path = vp, isDirectory = false,
                                        size = entry.size.coerceAtLeast(0L),
                                        lastModified = entry.lastModifiedDate?.time ?: 0L,
                                        mimeType = FormatUtils.guessMimeType(rest),
                                        isChecked = vp in checkedPaths,
                                        sourceType = SourceType.ZIP,
                                        archiveContainerPath = archivePath,
                                        archiveEntryPath = "$normalized$rest",
                                        extraSubtitle = "7z (read-only)"
                                    )
                                )
                            }
                        }
                    }
                    entry = sz.nextEntry
                }
            }
            val dirItems = dirs.map { (d, ts) ->
                val vp = "$archivePath::$normalized$d/"
                FileItem(
                    id = vp, name = d, path = vp, isDirectory = true, lastModified = ts,
                    isChecked = vp in checkedPaths, sourceType = SourceType.ZIP,
                    archiveContainerPath = archivePath, archiveEntryPath = "$normalized$d/",
                    extraSubtitle = "7z folder"
                )
            }
            FormatUtils.sortItems(dirItems + files, sortConfig)
        }
    }

    fun extract7z(archiveFile: File, destDir: File, onProgress: ((String) -> Unit)? = null): Result<Unit> {
        return runCatching {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath
            SevenZFile.Builder().setFile(archiveFile).get().use { sz ->
                val buf = ByteArray(16 * 1024)
                var entry = sz.nextEntry
                while (entry != null) {
                    val out = File(destDir, entry.name.replace('\\', '/'))
                    if (!out.canonicalPath.startsWith(canonicalDest + File.separator) && out.canonicalPath != canonicalDest) {
                        entry = sz.nextEntry
                        continue
                    }
                    if (entry.isDirectory) out.mkdirs()
                    else {
                        out.parentFile?.mkdirs()
                        onProgress?.invoke(out.name)
                        FileOutputStream(out).use { fos ->
                            while (true) {
                                val r = sz.read(buf)
                                if (r <= 0) break
                                fos.write(buf, 0, r)
                            }
                        }
                    }
                    entry = sz.nextEntry
                }
            }
        }
    }

    fun listRarEntries(archivePath: String, innerPrefix: String, sortConfig: SortConfig, checkedPaths: Set<String>): Result<List<FileItem>> {
        return runCatching {
            val normalized = innerPrefix.trim('/').let { if (it.isEmpty()) "" else "$it/" }
            val dirs = linkedMapOf<String, Long>()
            val files = mutableListOf<FileItem>()

            Archive(File(archivePath)).use { rar ->
                for (hdr in rar.fileHeaders) {
                    val name = hdr.fileName.replace('\\', '/')
                    if (!name.startsWith(normalized)) continue
                    val rest = name.removePrefix(normalized)
                    if (rest.isEmpty()) continue
                    val slash = rest.indexOf('/')
                    if (slash >= 0) {
                        val d = rest.substring(0, slash)
                        if (d.isNotEmpty() && d !in dirs) dirs[d] = hdr.mTime?.time ?: 0L
                    } else if (!hdr.isDirectory) {
                        val vp = "$archivePath::$normalized$rest"
                        files.add(
                            FileItem(
                                id = vp, name = rest, path = vp, isDirectory = false,
                                size = hdr.fullUnpackSize.coerceAtLeast(0L),
                                lastModified = hdr.mTime?.time ?: 0L,
                                mimeType = FormatUtils.guessMimeType(rest),
                                isChecked = vp in checkedPaths,
                                sourceType = SourceType.ZIP,
                                archiveContainerPath = archivePath,
                                archiveEntryPath = "$normalized$rest",
                                extraSubtitle = "RAR (read-only)"
                            )
                        )
                    }
                }
            }
            val dirItems = dirs.map { (d, ts) ->
                val vp = "$archivePath::$normalized$d/"
                FileItem(
                    id = vp, name = d, path = vp, isDirectory = true, lastModified = ts,
                    isChecked = vp in checkedPaths, sourceType = SourceType.ZIP,
                    archiveContainerPath = archivePath, archiveEntryPath = "$normalized$d/",
                    extraSubtitle = "RAR folder"
                )
            }
            FormatUtils.sortItems(dirItems + files, sortConfig)
        }
    }

    fun extractRar(archiveFile: File, destDir: File, onProgress: ((String) -> Unit)? = null): Result<Unit> {
        return runCatching {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath
            Archive(archiveFile).use { rar ->
                for (hdr in rar.fileHeaders) {
                    val out = File(destDir, hdr.fileName.replace('\\', '/'))
                    if (!out.canonicalPath.startsWith(canonicalDest + File.separator) && out.canonicalPath != canonicalDest) continue
                    if (hdr.isDirectory) out.mkdirs()
                    else {
                        out.parentFile?.mkdirs()
                        onProgress?.invoke(out.name)
                        FileOutputStream(out).use { fos -> rar.extractFile(hdr, fos) }
                    }
                }
            }
        }
    }
}
