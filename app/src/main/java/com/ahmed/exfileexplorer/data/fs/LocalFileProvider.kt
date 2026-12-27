package com.ahmed.exfileexplorer.data.fs

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.ahmed.exfileexplorer.data.db.FavoriteEntity
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.RootEntryType
import com.ahmed.exfileexplorer.data.model.SortConfig
import com.ahmed.exfileexplorer.data.model.SourceType
import java.io.File

object LocalFileProvider {

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun isDeviceRooted(): Boolean {
        val paths = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su"
        )
        return paths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }

    fun getPrimaryStorageDir(context: Context): File {
        val ext = Environment.getExternalStorageDirectory()
        return if (hasAllFilesAccess() && ext.canRead()) {
            ext
        } else {
            // App external files dir is always accessible without permission denial!
            context.getExternalFilesDir(null) ?: context.filesDir
        }
    }

    fun ensureStarterWorkspace(context: Context) {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val workspaceDirs = listOf("Documents", "Pictures", "Music", "Downloads", "Projects")
        workspaceDirs.forEach { File(base, it).mkdirs() }
        // Real starter readme so first-time users without MANAGE_EXTERNAL_STORAGE can immediately test tree expansion, editors, hex, zip, etc.
        val readme = File(base, "Documents/TwinTree_Guide.md")
        if (!readme.exists()) {
            runCatching {
                readme.writeText(
                    """
                    # Welcome to TwinTree
                    
                    Dual-pane tree file manager for Android power users.
                    
                    ## Core gestures
                    - Tap a folder chevron to **expand/collapse** it in place as a tree.
                    - Tap edge checkboxes to mark multiple files without leaving browse mode.
                    - Tap the center bar buttons to Copy, Move, Rename, Delete, Zip, Share, or inspect Info.
                    - Long-press any center bar button for its **alternate action** (e.g., long-press Copy = Move).
                    - Swipe horizontally between Pane A and Pane B.
                    - Grant **All files access** from Storage Permissions to browse `/storage/emulated/0`.
                    """.trimIndent()
                )
            }
        }
        val html = File(base, "Documents/preview.html")
        if (!html.exists()) {
            runCatching {
                html.writeText(
                    "<html><body style='font-family:sans-serif;padding:24px;background:#0f172a;color:#e2e8f0;'>" +
                        "<h2>TwinTree HTML Preview</h2><p>Local files open natively inside the built-in viewer.</p></body></html>"
                )
            }
        }
        val gitSample = File(base, "Projects/twintree-notes/.git")
        if (!gitSample.exists()) {
            runCatching {
                gitSample.mkdirs()
                File(gitSample, "HEAD").writeText("ref: refs/heads/main\n")
                File(gitSample, "config").writeText("[remote \"origin\"]\n\turl = https://github.com/example/twintree-notes.git\n")
                val logs = File(gitSample, "logs").apply { mkdirs() }
                File(logs, "HEAD").writeText(
                    "0000000 1a2b3c4 TwinTree <local@device> 1735300000 +0000\tcommit (initial): Initial notes repository\n" +
                        "1a2b3c4 5d6e7f8 TwinTree <local@device> 1735303600 +0000\tcommit: Add dual-pane shortcuts guide\n"
                )
                File(base, "Projects/twintree-notes/README.md").writeText("# twintree-notes\n\nOpen this folder in Git Inspector.\n")
            }
        }
    }

    fun getStorageStats(path: String): Pair<Long, Long> {
        return runCatching {
            val stat = StatFs(path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            total to free
        }.getOrDefault(0L to 0L)
    }

    fun buildRootList(
        context: Context,
        hiddenRootIds: Set<String>,
        favorites: List<FavoriteEntity>,
        trashCount: Int,
        serverCount: Int
    ): List<FileItem> {
        val internalDir = Environment.getExternalStorageDirectory()
        val (intTotal, intFree) = getStorageStats(internalDir.absolutePath)
        val hasFull = hasAllFilesAccess()

        val result = mutableListOf<FileItem>()
        fun addRoot(
            type: RootEntryType,
            path: String,
            subtitle: String? = null,
            total: Long = 0L,
            free: Long = 0L,
            isDir: Boolean = true
        ) {
            if (type.id in hiddenRootIds) return
            result.add(
                FileItem(
                    id = "root_${type.id}",
                    name = type.label,
                    path = path,
                    isDirectory = isDir,
                    rootEntryType = type,
                    sourceType = SourceType.ROOT_LIST,
                    storageTotal = total,
                    storageFree = free,
                    extraSubtitle = subtitle
                )
            )
        }

        // Exact requested root list order!
        addRoot(
            RootEntryType.INTERNAL,
            if (hasFull) internalDir.absolutePath else (context.getExternalFilesDir(null) ?: context.filesDir).absolutePath,
            subtitle = if (hasFull) "/storage/emulated/0" else "Workspace (Grant All Files for full SD)",
            total = intTotal,
            free = intFree
        )

        // Removable SD / USB via StorageManager
        val externalDirs = context.getExternalFilesDirs(null).filterNotNull()
        val removableSd = externalDirs.getOrNull(1)
        val (sdTotal, sdFree) = if (removableSd != null) getStorageStats(removableSd.absolutePath) else 0L to 0L
        addRoot(
            RootEntryType.SDCARD,
            removableSd?.absolutePath ?: "__SAF_SD__",
            subtitle = if (removableSd != null) removableSd.path else "Tap to mount via Storage Access Framework",
            total = sdTotal,
            free = sdFree
        )
        val usbDir = externalDirs.getOrNull(2)
        addRoot(
            RootEntryType.USB,
            usbDir?.absolutePath ?: "__SAF_USB__",
            subtitle = if (usbDir != null) usbDir.path else "USB OTG via SAF"
        )
        addRoot(
            RootEntryType.ROOT,
            "/",
            subtitle = if (isDeviceRooted()) "Root detected • Read/Write caution" else "System (read-only / limited)"
        )

        addRoot(RootEntryType.RECENT, "__COLLECTION_RECENT__", "Latest files across storage")
        addRoot(RootEntryType.LAN, "__TOOL_LAN__", "Scan local SMB shares")
        addRoot(RootEntryType.FTP, "__TOOL_FTP__", "FTP / FTPS servers")
        addRoot(RootEntryType.CLOUD, "__TOOL_CLOUD__", "Drive, Dropbox, OneDrive, WebDAV")
        addRoot(RootEntryType.APPS, "__TOOL_APPS__", "Installed apps & APK export")
        addRoot(RootEntryType.SFTP, "__TOOL_SFTP__", if (serverCount > 0) "$serverCount saved connections" else "SSH File Transfer & Terminal")
        addRoot(RootEntryType.WIFI, "__TOOL_WIFI__", "Local HTTP server + QR code")
        addRoot(RootEntryType.DLNA, "__TOOL_DLNA__", "Browse UPnP media servers")
        addRoot(RootEntryType.VAULT, "__TOOL_VAULT__", "AES-256 encrypted folder")
        addRoot(RootEntryType.SYNC, "__TOOL_SYNC__", "One/two-way folder sync")
        addRoot(RootEntryType.GIT, "__TOOL_GIT__", "Inspect local repositories")
        addRoot(
            RootEntryType.TRASH,
            "__TOOL_TRASH__",
            if (trashCount > 0) "$trashCount deleted items" else "Empty"
        )

        // Collections quick access
        addRoot(RootEntryType.PHOTOS, "__COLLECTION_PHOTOS__", "Images gallery")
        addRoot(RootEntryType.VIDEOS, "__COLLECTION_VIDEOS__", "Video clips")
        addRoot(RootEntryType.MUSIC, "__COLLECTION_MUSIC__", "Audio tracks")
        addRoot(RootEntryType.DOCUMENTS, "__COLLECTION_DOCUMENTS__", "PDFs & text docs")
        addRoot(RootEntryType.DOWNLOADS, "__COLLECTION_DOWNLOADS__", "Downloaded items")

        // Favorites at bottom as requested
        favorites.forEach { fav ->
            result.add(
                FileItem(
                    id = "fav_${fav.id}",
                    name = fav.title,
                    path = fav.path,
                    isDirectory = true,
                    sourceType = SourceType.ROOT_LIST,
                    extraSubtitle = fav.path
                )
            )
        }
        return result
    }

    /**
     * Loads a directory and recursively expands any folders in [expandedPaths] to produce
     * a flattened tree list with exact depth and indentation guide masks.
     */
    fun loadTree(
        context: Context,
        rootPath: String,
        expandedPaths: Set<String>,
        sortConfig: SortConfig,
        showHidden: Boolean,
        filter: String,
        checkedPaths: Set<String>,
        clearedDefaults: Set<String>
    ): List<FileItem> {
        val rootDir = File(rootPath)
        if (!rootDir.exists() || !rootDir.canRead()) {
            return emptyList()
        }
        val out = mutableListOf<FileItem>()
        val mimeCache = mutableMapOf<String, Boolean>()

        fun appendChildren(dir: File, depth: Int, guideMask: Long) {
            if (depth > 8) return // guard against symlink cycles
            val raw = runCatching { dir.listFiles()?.toList() ?: emptyList() }.getOrDefault(emptyList())
            val filtered = raw.filter { file ->
                (showHidden || !file.name.startsWith(".")) &&
                    (filter.isBlank() || file.name.contains(filter, ignoreCase = true) || file.isDirectory)
            }
            val mapped = filtered.map { file ->
                val mime = if (file.isDirectory) "inode/directory" else FormatUtils.guessMimeType(file.name)
                val ext = if (file.isDirectory) "" else file.name.substringAfterLast('.', "").lowercase()
                val multi = if (file.isDirectory || ext in clearedDefaults) false else {
                    mimeCache.getOrPut(mime) { FormatUtils.hasMultipleHandlers(context, mime) }
                }
                val isZip = !file.isDirectory && ext in setOf("zip", "jar", "apk", "aab", "epub", "docx", "xlsx")
                FileItem(
                    id = file.absolutePath,
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = file.isDirectory,
                    size = if (file.isDirectory) 0L else file.length(),
                    lastModified = file.lastModified(),
                    permissions = FormatUtils.filePermissions(file),
                    mimeType = mime,
                    childCount = if (file.isDirectory) runCatching { file.list()?.size }.getOrNull() else null,
                    depth = depth,
                    isExpanded = file.isDirectory && file.absolutePath in expandedPaths,
                    isChecked = file.absolutePath in checkedPaths,
                    isHidden = file.name.startsWith("."),
                    hasMultipleHandlers = multi,
                    isArchive = isZip || ext in setOf("rar", "7z", "tar", "gz"),
                    sourceType = SourceType.LOCAL
                )
            }
            val sorted = FormatUtils.sortItems(mapped, sortConfig)
            sorted.forEachIndexed { idx, item ->
                val isLast = idx == sorted.lastIndex
                val itemWithGuide = item.copy(treeGuideMask = guideMask, isLastSibling = isLast)
                out.add(itemWithGuide)
                if (item.isDirectory && item.isExpanded) {
                    val nextMask = if (isLast) guideMask else (guideMask or (1L shl depth))
                    appendChildren(File(item.path), depth + 1, nextMask)
                }
            }
        }

        appendChildren(rootDir, 0, 0L)
        return out
    }

    fun isAndroidRestrictedDir(path: String): Boolean {
        return path.contains("/Android/data") || path.contains("/Android/obb")
    }

    fun listStorageVolumeNames(context: Context): List<String> {
        return runCatching {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            sm.storageVolumes.mapNotNull { it.getDescription(context) }
        }.getOrDefault(emptyList())
    }
}
