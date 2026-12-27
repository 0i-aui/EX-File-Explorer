package com.ahmed.exfileexplorer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DonutSmall
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.model.ConflictPolicy
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.FilePropertiesState
import com.ahmed.exfileexplorer.data.model.FolderSizeState
import com.ahmed.exfileexplorer.data.model.PendingTransferConfirm
import com.ahmed.exfileexplorer.data.model.TransferProgress
import com.ahmed.exfileexplorer.ui.theme.JetBrainsMono
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.TintDanger

@Composable
fun TransferConfirmDialog(
    request: PendingTransferConfirm,
    onUpdate: ((PendingTransferConfirm) -> PendingTransferConfirm) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val totalSize = remember(request.items) { request.items.filter { !it.isDirectory }.sumOf { it.size } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (request.isMove) "Move ${request.items.size} item(s)" else "Copy ${request.items.size} item(s)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Source: ${request.items.size} item(s) (${FormatUtils.formatBytes(totalSize)})",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Destination: ${request.destinationPath}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider()
                Text("If a file already exists:", style = MaterialTheme.typography.labelLarge)
                listOf(ConflictPolicy.RENAME, ConflictPolicy.OVERWRITE, ConflictPolicy.SKIP).forEach { policy ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdate { it.copy(conflictPolicy = policy) } }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = request.conflictPolicy == policy,
                            onClick = { onUpdate { it.copy(conflictPolicy = policy) } }
                        )
                        Text(policy.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdate { it.copy(applyToAll = !it.applyToAll) } },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = request.applyToAll,
                        onCheckedChange = { checked -> onUpdate { it.copy(applyToAll = checked) } }
                    )
                    Text("Apply to all conflicts", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, modifier = Modifier.testTag("confirm_transfer_btn")) {
                Text(if (request.isMove) "Move" else "Copy")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun TransferProgressDialog(
    progress: TransferProgress,
    onMinimize: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onMinimize,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "${progress.operationLabel}… ${(progress.fraction * 100).toInt()}%",
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMinimize, modifier = Modifier.testTag("minimize_transfer_btn")) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Run in background")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = progress.currentFile.ifBlank { "Preparing…" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Text(
                    text = "${FormatUtils.formatBytes(progress.processedBytes)} / ${FormatUtils.formatBytes(progress.totalBytes)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "File ${progress.processedFiles}/${progress.totalFiles}  •  ${FormatUtils.formatBytes(progress.bytesPerSecond)}/s  •  ETA ${FormatUtils.formatDuration(progress.etaSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onMinimize) { Text("Background") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel", color = TintDanger) }
        }
    )
}

@Composable
fun FolderSizeDialog(state: FolderSizeState, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.isRunning) "Collecting files…" else "Folder size") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.isRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(state.folderName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("Files: ${state.fileCount}", style = MaterialTheme.typography.bodyMedium)
                Text("Folders: ${state.folderCount}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Total size: ${FormatUtils.formatBytes(state.totalBytes)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (state.isRunning) "Stop" else "Close") }
        }
    )
}

@Composable
fun PropertiesDialog(
    state: FilePropertiesState,
    onDismiss: () -> Unit
) {
    val item = state.item
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PropLine("Path", item.path)
                PropLine("Type", if (item.isDirectory) "Folder" else item.mimeType)
                val sizeLabel = when {
                    item.isDirectory && state.computedFolderBytes != null -> FormatUtils.formatBytes(state.computedFolderBytes)
                    item.isDirectory -> "Calculating…"
                    else -> "${FormatUtils.formatBytes(item.size)} (${item.size} bytes)"
                }
                PropLine("Size", sizeLabel)
                PropLine("Modified", FormatUtils.formatDate(item.lastModified))
                if (item.permissions.isNotBlank()) PropLine("Permissions", item.permissions)
                if (state.isComputing) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Computing checksums…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                state.md5?.let { PropLine("MD5", it) }
                state.sha256?.let { PropLine("SHA-256", it) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PropLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono))
    }
}

@Composable
fun DeleteConfirmDialog(
    items: List<FileItem>,
    onConfirm: (permanent: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var permanent by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete ${items.size} item(s)?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (items.size == 1) items.first().name else "${items.size} selected items",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { permanent = !permanent },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = permanent, onCheckedChange = { permanent = it })
                    Text("Delete permanently (skip Recycle Bin)", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(permanent) },
                colors = ButtonDefaults.buttonColors(containerColor = TintDanger),
                modifier = Modifier.testTag("confirm_delete_btn")
            ) {
                Text(if (permanent) "Delete Forever" else "Move to Bin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ItemContextMenuDialog(
    target: FileItem,
    targetItems: List<FileItem>,
    onDismiss: () -> Unit,
    onAction: (String) -> Unit
) {
    val label = if (targetItems.size > 1) "${targetItems.size} selected items" else target.name
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (targetItems.size == 1) {
                    CtxRow(Icons.Outlined.Info, "Open") { onAction("open") }
                    if (!target.isDirectory) CtxRow(Icons.Outlined.Info, "Open with…") { onAction("open_with") }
                }
                CtxRow(Icons.Outlined.ContentCopy, "Copy to other pane") { onAction("copy") }
                CtxRow(Icons.AutoMirrored.Outlined.DriveFileMove, "Move to other pane") { onAction("move") }
                CtxRow(Icons.Outlined.ContentCopy, "Copy to clipboard") { onAction("clip_copy") }
                CtxRow(Icons.Outlined.ContentCut, "Cut to clipboard") { onAction("clip_cut") }
                if (targetItems.size == 1) {
                    CtxRow(Icons.Outlined.DriveFileRenameOutline, "Rename") { onAction("rename") }
                } else {
                    CtxRow(Icons.Outlined.DriveFileRenameOutline, "Batch rename…") { onAction("batch_rename") }
                }
                CtxRow(Icons.Outlined.FileCopy, "Duplicate") { onAction("duplicate") }
                CtxRow(Icons.Outlined.DeleteOutline, "Delete") { onAction("delete") }
                CtxRow(Icons.Outlined.Share, "Share / Send") { onAction("share") }
                CtxRow(Icons.Outlined.FolderZip, "Compress to ZIP") { onAction("zip") }
                if (targetItems.size == 1 && target.isZip) {
                    CtxRow(Icons.Outlined.FolderZip, "Open as ZIP") { onAction("open_as_zip") }
                    CtxRow(Icons.Outlined.Unarchive, "Extract here") { onAction("extract_here") }
                    CtxRow(Icons.Outlined.Unarchive, "Extract to other pane") { onAction("extract_other") }
                }
                if (targetItems.size == 1) {
                    if (target.isDirectory) {
                        CtxRow(Icons.Outlined.CheckBox, "Calculate folder size") { onAction("calc_size") }
                        CtxRow(Icons.Outlined.DonutSmall, "Analyze in Disk Map") { onAction("disk_map") }
                        CtxRow(Icons.Outlined.StarOutline, "Add to favorites") { onAction("add_fav") }
                    } else {
                        CtxRow(Icons.Outlined.Info, "Open in Text editor") { onAction("open_text") }
                        CtxRow(Icons.Outlined.Info, "Open in Hex viewer") { onAction("open_hex") }
                        if (target.isApk) CtxRow(Icons.Outlined.Info, "Inspect APK") { onAction("open_apk") }
                        if (target.isSqlite) CtxRow(Icons.Outlined.Info, "Open as SQLite DB") { onAction("open_sqlite") }
                        if (target.hasMultipleHandlers) {
                            CtxRow(Icons.Outlined.Close, "Clear default app badge") { onAction("clear_default") }
                        }
                    }
                    CtxRow(Icons.Outlined.Info, "Properties & checksums") { onAction("properties") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun CtxRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = LocalTwinTreeColors.current.accent)
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
