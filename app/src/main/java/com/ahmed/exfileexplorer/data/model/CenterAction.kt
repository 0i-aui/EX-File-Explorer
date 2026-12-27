package com.ahmed.exfileexplorer.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DonutSmall
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.ui.graphics.vector.ImageVector

enum class CenterAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val altDescription: String,
    val altActionId: String? = null
) {
    INFO("info", "Info", Icons.Outlined.Info, "Long-press: Calculate folder size", "calc_size"),
    RENAME("rename", "Rename", Icons.Outlined.DriveFileRenameOutline, "Long-press: Batch rename", "batch_rename"),
    COPY("copy", "Copy", Icons.Outlined.ContentCopy, "Long-press: Move to other pane", "move"),
    MOVE("move", "Move", Icons.AutoMirrored.Outlined.DriveFileMove, "Long-press: Copy to clipboard", "clip_copy"),
    DELETE("delete", "Delete", Icons.Outlined.DeleteOutline, "Long-press: Permanent delete", "delete_permanent"),
    ZIP("zip", "Zip", Icons.Outlined.FolderZip, "Long-press: Extract archive", "extract"),
    SHARE("share", "Share", Icons.Outlined.Share, "Long-press: Open with…", "open_with"),
    MORE("more", "More", Icons.Outlined.MoreHoriz, "Long-press: Quick settings", "quick_settings"),

    NEW_FOLDER("new_folder", "Folder+", Icons.Outlined.CreateNewFolder, "Long-press: New file", "new_file"),
    NEW_FILE("new_file", "File+", Icons.Outlined.NoteAdd, "Long-press: New folder", "new_folder"),
    SWITCH_PANE("switch", "Switch", Icons.Outlined.SwapHoriz, "Long-press: Same folder", "same_folder"),
    SAME_FOLDER("same_folder", "Same", Icons.Outlined.SyncAlt, "Long-press: Switch pane", "switch"),
    SELECT_ALL("select_all", "Mark", Icons.Outlined.CheckBox, "Long-press: Invert selection", "invert"),
    INVERT("invert", "Invert", Icons.Outlined.Flip, "Long-press: Unmark all", "unmark_all"),
    SEARCH("search", "Search", Icons.Outlined.Search, "Long-press: Refresh", "refresh"),
    FAVORITES("favorites", "Favs", Icons.Outlined.StarOutline, "Long-press: Add current folder", "add_fav"),
    DISK_MAP("disk_map", "Map", Icons.Outlined.DonutSmall, "Long-press: Gallery view", "gallery"),
    REFRESH("refresh", "Refresh", Icons.Outlined.Refresh, "Long-press: Go to root", "go_root"),
    EXTRACT("extract", "Extract", Icons.Outlined.Unarchive, "Long-press: Compress to ZIP", "zip"),
    DUPLICATE("duplicate", "Dup", Icons.Outlined.FileCopy, "Long-press: Copy to other pane", "copy"),
    BATCH_RENAME("batch_rename", "Batch", Icons.Outlined.Tune, "Long-press: Rename single", "rename"),
    GALLERY("gallery", "Gallery", Icons.Outlined.PhotoLibrary, "Long-press: Disk map", "disk_map"),
    CLIP_CUT("clip_cut", "Cut", Icons.Outlined.ContentCut, "Long-press: Copy to clipboard", "clip_copy"),
    CLIP_PASTE("clip_paste", "Paste", Icons.Outlined.ContentPaste, "Long-press: Clear clipboard", "clip_clear"),
    SETTINGS("settings", "Settings", Icons.Outlined.Settings, "Long-press: Configure bar", "configure_bar"),
    OPEN_OTHER("open_with", "Open…", Icons.AutoMirrored.Outlined.OpenInNew, "Long-press: Share", "share");

    companion object {
        val defaultBar: List<CenterAction> = listOf(
            INFO, RENAME, COPY, MOVE, DELETE, ZIP, SHARE, MORE
        )

        fun fromId(id: String): CenterAction? = entries.find { it.id == id }
    }
}
