package com.ahmed.exfileexplorer.data.model

import androidx.compose.runtime.Immutable

enum class NodeKind {
    ROOT_ENTRY,
    FOLDER,
    FILE,
    ARCHIVE_ZIP,
    ARCHIVE_ENTRY,
    APP_ENTRY,
    COLLECTION,
    TRASH_ITEM,
    SERVER_ENTRY,
    FAVORITE_ENTRY
}

enum class RootEntryType(val id: String, val label: String, val section: String) {
    INTERNAL("internal", "Internal storage", "storage"),
    SDCARD("sdcard", "Memory card", "storage"),
    USB("usb", "USB storage", "storage"),
    ROOT("root", "Root", "storage"),
    RECENT("recent", "Recent files", "collections"),
    PHOTOS("photos", "Photos", "collections"),
    VIDEOS("videos", "Videos", "collections"),
    MUSIC("music", "Music", "collections"),
    DOCUMENTS("documents", "Documents", "collections"),
    DOWNLOADS("downloads", "Downloads", "collections"),
    LAN("lan", "LAN (SMB)", "network"),
    FTP("ftp", "FTP / FTPS", "network"),
    CLOUD("cloud", "Web storage", "network"),
    APPS("apps", "App manager", "tools"),
    SFTP("sftp", "SSH File Transfer", "network"),
    WIFI("wifi", "WiFi file sharing", "network"),
    DLNA("dlna", "DLNA / UPnP", "network"),
    VAULT("vault", "Vault", "tools"),
    SYNC("sync", "File sync", "tools"),
    GIT("git", "Git", "tools"),
    TRASH("trash", "Recycle bin", "tools")
}

enum class SourceType {
    ROOT_LIST,
    LOCAL,
    ZIP,
    MEDIA_COLLECTION,
    FTP,
    SFTP,
    SMB,
    WEBDAV,
    CLOUD,
    TRASH
}

@Immutable
data class FileItem(
    val id: String,
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long = 0L,
    val lastModified: Long = 0L,
    val permissions: String = "",
    val mimeType: String = "*/*",
    val childCount: Int? = null,
    val depth: Int = 0,
    val isExpanded: Boolean = false,
    val isChecked: Boolean = false,
    val isHidden: Boolean = false,
    val hasMultipleHandlers: Boolean = false,
    val isArchive: Boolean = false,
    val isSystemApp: Boolean = false,
    val appPackage: String? = null,
    val rootEntryType: RootEntryType? = null,
    val storageTotal: Long = 0L,
    val storageFree: Long = 0L,
    val uriString: String? = null,
    val sourceType: SourceType = SourceType.LOCAL,
    val extraSubtitle: String? = null,
    val archiveContainerPath: String? = null,
    val archiveEntryPath: String? = null,
    val treeGuideMask: Long = 0L,
    val isLastSibling: Boolean = false
) {
    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()

    val isImage: Boolean
        get() = extension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "svg", "dng", "raw")

    val isVideo: Boolean
        get() = extension in setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v")

    val isAudio: Boolean
        get() = extension in setOf("mp3", "m4a", "aac", "ogg", "flac", "wav", "opus")

    val isPdf: Boolean
        get() = extension == "pdf"

    val isHtml: Boolean
        get() = extension in setOf("html", "htm", "xhtml")

    val isText: Boolean
        get() = extension in setOf(
            "txt", "md", "log", "json", "xml", "yaml", "yml", "ini", "cfg", "conf",
            "kt", "java", "py", "js", "ts", "css", "sql", "sh", "gradle", "kts",
            "c", "cpp", "h", "csv", "tsv", "properties", "toml", "srt", "vtt", "env"
        )

    val isZip: Boolean
        get() = extension in setOf("zip", "jar", "apk", "aab", "epub", "docx", "xlsx", "pptx")

    val isOtherArchive: Boolean
        get() = extension in setOf("rar", "7z", "tar", "gz", "bz2", "xz")

    val isSqlite: Boolean
        get() = extension in setOf("db", "sqlite", "sqlite3")

    val isApk: Boolean
        get() = extension == "apk"
}

enum class SortField(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    DATE("Date"),
    TYPE("Type")
}

@Immutable
data class SortConfig(
    val field: SortField = SortField.NAME,
    val ascending: Boolean = true,
    val foldersFirst: Boolean = true
)
