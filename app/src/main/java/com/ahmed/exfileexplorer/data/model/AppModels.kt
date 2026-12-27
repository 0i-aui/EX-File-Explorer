package com.ahmed.exfileexplorer.data.model

import androidx.compose.runtime.Immutable

enum class PaneId { LEFT, RIGHT }

enum class ConflictPolicy(val label: String) {
    ASK("Ask / Prompt"),
    OVERWRITE("Overwrite"),
    SKIP("Skip existing"),
    RENAME("Auto-rename")
}

enum class ClipboardMode { COPY, CUT }

@Immutable
data class ClipboardState(
    val mode: ClipboardMode = ClipboardMode.COPY,
    val items: List<FileItem> = emptyList()
) {
    val isActive: Boolean get() = items.isNotEmpty()
}

@Immutable
data class PaneHistoryEntry(
    val path: String,
    val sourceType: SourceType,
    val title: String,
    val archiveContainerPath: String? = null
)

@Immutable
data class PaneState(
    val id: PaneId,
    val currentPath: String = ROOT_LIST_PATH,
    val currentTitle: String = "Locations",
    val sourceType: SourceType = SourceType.ROOT_LIST,
    val archiveContainerPath: String? = null,
    val items: List<FileItem> = emptyList(),
    val expandedPaths: Set<String> = emptySet(),
    val checkedPaths: Set<String> = emptySet(),
    val selectedRowPath: String? = null,
    val sortConfig: SortConfig = SortConfig(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val backStack: List<PaneHistoryEntry> = emptyList(),
    val forwardStack: List<PaneHistoryEntry> = emptyList(),
    val searchFilter: String = "",
    val activeServerId: Long? = null
) {
    val markedItems: List<FileItem>
        get() = items.filter { it.path in checkedPaths }

    val selectedCount: Int get() = checkedPaths.size

    companion object {
        const val ROOT_LIST_PATH = "__ROOT_LIST__"
    }
}

@Immutable
data class TransferProgress(
    val isActive: Boolean = false,
    val isMinimized: Boolean = false,
    val operationLabel: String = "Copying",
    val currentFile: String = "",
    val processedFiles: Int = 0,
    val totalFiles: Int = 0,
    val processedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val bytesPerSecond: Long = 0L,
    val etaSeconds: Long = 0L,
    val isCancelled: Boolean = false
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (processedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        else if (totalFiles > 0) (processedFiles.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f)
        else 0f
}

@Immutable
data class PendingTransferConfirm(
    val items: List<FileItem>,
    val destinationPath: String,
    val destinationLabel: String,
    val isMove: Boolean,
    val isFromClipboard: Boolean = false,
    val conflictPolicy: ConflictPolicy = ConflictPolicy.RENAME,
    val applyToAll: Boolean = true
)

@Immutable
data class FolderSizeState(
    val isRunning: Boolean = false,
    val path: String = "",
    val folderName: String = "",
    val fileCount: Int = 0,
    val folderCount: Int = 0,
    val totalBytes: Long = 0L
)

@Immutable
data class FilePropertiesState(
    val item: FileItem,
    val md5: String? = null,
    val sha256: String? = null,
    val computedFolderBytes: Long? = null,
    val isComputing: Boolean = false
)

enum class ProtocolType(val label: String, val defaultPort: Int, val category: String) {
    SFTP("SFTP (SSH)", 22, "sftp"),
    FTP("FTP", 21, "ftp"),
    FTPS("FTPS (TLS)", 990, "ftp"),
    SMB("LAN / SMB", 445, "lan"),
    WEBDAV("WebDAV", 443, "cloud"),
    GDRIVE("Google Drive", 443, "cloud"),
    DROPBOX("Dropbox", 443, "cloud"),
    ONEDRIVE("OneDrive", 443, "cloud"),
    BOX("Box", 443, "cloud"),
    MEGA("MEGA", 443, "cloud"),
    DLNA("DLNA / UPnP", 1900, "dlna")
}

sealed interface ActiveOverlay {
    data class ImageViewer(val items: List<FileItem>, val initialIndex: Int) : ActiveOverlay
    data class GalleryGrid(val title: String, val items: List<FileItem>) : ActiveOverlay
    data class TextEditor(val item: FileItem) : ActiveOverlay
    data class HtmlViewer(val item: FileItem) : ActiveOverlay
    data class PdfViewer(val item: FileItem) : ActiveOverlay
    data class AudioPlayer(val tracks: List<FileItem>, val initialIndex: Int) : ActiveOverlay
    data class VideoPlayer(val item: FileItem) : ActiveOverlay
    data class HexViewer(val item: FileItem) : ActiveOverlay
    data class SqliteViewer(val item: FileItem) : ActiveOverlay
    data class ApkViewer(val item: FileItem) : ActiveOverlay
    data class DiskMap(val startPath: String) : ActiveOverlay
    data object AppManager : ActiveOverlay
    data class WifiShare(val rootPath: String) : ActiveOverlay
    data class ServerManager(val filterCategory: String? = null) : ActiveOverlay
    data object CloudOAuthSettings : ActiveOverlay
    data class SshTerminal(val serverId: Long) : ActiveOverlay
    data object SyncManager : ActiveOverlay
    data class VaultScreen(val exportDirPath: String) : ActiveOverlay
    data class GitScreen(val repoPath: String) : ActiveOverlay
    data object RecycleBin : ActiveOverlay
    data object FavoritesScreen : ActiveOverlay
    data class SearchSheet(val startPath: String) : ActiveOverlay
    data object SettingsScreen : ActiveOverlay
    data object StoragePermissions : ActiveOverlay
}

@Immutable
data class AppSettings(
    val themeMode: String = "DARK",
    val accentKey: String = "cobalt",
    val languageCode: String = "en",
    val fontScale: Float = 1.0f,
    val iconSizeDp: Int = 28,
    val rowDensity: Int = 1,
    val showHiddenFiles: Boolean = false,
    val showClipboardBar: Boolean = true,
    val rootModeEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val hiddenRootIds: Set<String> = emptySet(),
    val centerBarIds: List<String> = CenterAction.defaultBar.map { it.id },
    val volumeKeyScroll: Boolean = true,
    val defaultAppsCleared: Set<String> = emptySet()
)
