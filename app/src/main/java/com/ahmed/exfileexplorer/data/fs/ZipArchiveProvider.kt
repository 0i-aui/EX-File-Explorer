package com.ahmed.exfileexplorer.data.fs

import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.SortConfig
import com.ahmed.exfileexplorer.data.model.SourceType
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object ZipArchiveProvider {

    /**
     * Lists entries inside a ZIP archive at a virtual folder prefix [innerPrefix] as a normal folder tree.
     */
    fun listZipEntries(
        archivePath: String,
        innerPrefix: String,
        sortConfig: SortConfig,
        checkedPaths: Set<String>
    ): List<FileItem> {
        val file = File(archivePath)
        if (!file.exists() || !file.canRead()) return emptyList()
        val normalizedPrefix = innerPrefix.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val dirsSeen = mutableMapOf<String, Long>()
        val directFiles = mutableListOf<FileItem>()

        runCatching {
            ZipFile(file).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val name = entry.name.replace('\\', '/')
                    if (!name.startsWith(normalizedPrefix)) continue
                    val rest = name.removePrefix(normalizedPrefix)
                    if (rest.isEmpty()) continue
                    val slashIdx = rest.indexOf('/')
                    if (slashIdx >= 0) {
                        val dirName = rest.substring(0, slashIdx)
                        if (dirName.isNotEmpty() && dirName !in dirsSeen) {
                            dirsSeen[dirName] = entry.time
                        }
                    } else if (!entry.isDirectory) {
                        val fullVirtual = "$archivePath::$normalizedPrefix$rest"
                        directFiles.add(
                            FileItem(
                                id = fullVirtual,
                                name = rest,
                                path = fullVirtual,
                                isDirectory = false,
                                size = entry.size.coerceAtLeast(0L),
                                lastModified = entry.time.coerceAtLeast(0L),
                                mimeType = FormatUtils.guessMimeType(rest),
                                isChecked = fullVirtual in checkedPaths,
                                sourceType = SourceType.ZIP,
                                archiveContainerPath = archivePath,
                                archiveEntryPath = "$normalizedPrefix$rest"
                            )
                        )
                    }
                }
            }
        }

        val dirItems = dirsSeen.map { (dirName, time) ->
            val fullVirtual = "$archivePath::$normalizedPrefix$dirName/"
            FileItem(
                id = fullVirtual,
                name = dirName,
                path = fullVirtual,
                isDirectory = true,
                lastModified = time.coerceAtLeast(0L),
                isChecked = fullVirtual in checkedPaths,
                sourceType = SourceType.ZIP,
                archiveContainerPath = archivePath,
                archiveEntryPath = "$normalizedPrefix$dirName/"
            )
        }

        return FormatUtils.sortItems(dirItems + directFiles, sortConfig)
    }

    fun compressToZip(
        sources: List<File>,
        outputZip: File,
        onProgress: ((String) -> Unit)? = null
    ): Boolean {
        return runCatching {
            outputZip.parentFile?.mkdirs()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZip))).use { zos ->
                fun addFile(file: File, basePath: String) {
                    val entryName = if (basePath.isEmpty()) file.name else "$basePath/${file.name}"
                    if (file.isDirectory) {
                        val children = file.listFiles() ?: emptyArray()
                        if (children.isEmpty()) {
                            zos.putNextEntry(ZipEntry("$entryName/"))
                            zos.closeEntry()
                        } else {
                            children.forEach { addFile(it, entryName) }
                        }
                    } else {
                        onProgress?.invoke(file.name)
                        zos.putNextEntry(ZipEntry(entryName))
                        BufferedInputStream(FileInputStream(file)).use { bis ->
                            bis.copyTo(zos, bufferSize = 16 * 1024)
                        }
                        zos.closeEntry()
                    }
                }
                sources.forEach { addFile(it, "") }
            }
            true
        }.getOrDefault(false)
    }

    fun extractAll(
        archiveFile: File,
        destDir: File,
        selectedEntryPaths: Set<String>? = null,
        onProgress: ((String) -> Unit)? = null
    ): Boolean {
        return runCatching {
            destDir.mkdirs()
            val canonicalDest = destDir.canonicalPath
            ZipFile(archiveFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    val entryName = entry.name.replace('\\', '/')
                    if (selectedEntryPaths != null &&
                        selectedEntryPaths.none { sel ->
                            entryName == sel || (sel.endsWith("/") && entryName.startsWith(sel))
                        }
                    ) continue
                    val outFile = File(destDir, entryName)
                    // Zip Slip protection!
                    if (!outFile.canonicalPath.startsWith(canonicalDest + File.separator) &&
                        outFile.canonicalPath != canonicalDest
                    ) continue
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        onProgress?.invoke(outFile.name)
                        zip.getInputStream(entry).use { input ->
                            BufferedOutputStream(FileOutputStream(outFile)).use { output ->
                                input.copyTo(output, bufferSize = 16 * 1024)
                            }
                        }
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    fun extractSingleToTemp(archivePath: String, entryPath: String, tempDir: File): File? {
        return runCatching {
            tempDir.mkdirs()
            val outFile = File(tempDir, entryPath.substringAfterLast('/'))
            ZipFile(File(archivePath)).use { zip ->
                val entry = zip.getEntry(entryPath) ?: return null
                zip.getInputStream(entry).use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
            }
            outFile
        }.getOrNull()
    }

    fun deleteEntryAndRecompress(archivePath: String, targetEntry: String): Boolean {
        val original = File(archivePath)
        val tmp = File(original.parentFile, ".tmp_${System.currentTimeMillis()}.zip")
        return runCatching {
            ZipFile(original).use { src ->
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { dst ->
                    val entries = src.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.name == targetEntry || entry.name.startsWith(targetEntry.trimEnd('/') + "/")) {
                            continue
                        }
                        dst.putNextEntry(ZipEntry(entry.name))
                        if (!entry.isDirectory) {
                            src.getInputStream(entry).use { it.copyTo(dst) }
                        }
                        dst.closeEntry()
                    }
                }
            }
            original.delete() && tmp.renameTo(original)
        }.onFailure { tmp.delete() }.getOrDefault(false)
    }

    fun renameEntryAndRecompress(archivePath: String, oldEntry: String, newName: String): Boolean {
        val original = File(archivePath)
        val tmp = File(original.parentFile, ".tmp_${System.currentTimeMillis()}.zip")
        val parent = oldEntry.trimEnd('/').substringBeforeLast('/', "")
        val newEntry = if (parent.isEmpty()) newName else "$parent/$newName"
        return runCatching {
            ZipFile(original).use { src ->
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { dst ->
                    val entries = src.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        val outName = when {
                            entry.name == oldEntry -> if (oldEntry.endsWith("/")) "$newEntry/" else newEntry
                            oldEntry.endsWith("/") && entry.name.startsWith(oldEntry) ->
                                "$newEntry/${entry.name.removePrefix(oldEntry)}"
                            else -> entry.name
                        }
                        dst.putNextEntry(ZipEntry(outName))
                        if (!entry.isDirectory) {
                            src.getInputStream(entry).use { it.copyTo(dst) }
                        }
                        dst.closeEntry()
                    }
                }
            }
            original.delete() && tmp.renameTo(original)
        }.onFailure { tmp.delete() }.getOrDefault(false)
    }
}
