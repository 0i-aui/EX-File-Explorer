package com.ahmed.exfileexplorer.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Commit
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.RootEntryType
import com.ahmed.exfileexplorer.data.model.SourceType
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.LocalVisualDensity
import com.ahmed.exfileexplorer.ui.theme.TintApk
import com.ahmed.exfileexplorer.ui.theme.TintArchive
import com.ahmed.exfileexplorer.ui.theme.TintAudio
import com.ahmed.exfileexplorer.ui.theme.TintCode
import com.ahmed.exfileexplorer.ui.theme.TintDanger
import com.ahmed.exfileexplorer.ui.theme.TintDb
import com.ahmed.exfileexplorer.ui.theme.TintDoc
import com.ahmed.exfileexplorer.ui.theme.TintFolder
import com.ahmed.exfileexplorer.ui.theme.TintImage
import com.ahmed.exfileexplorer.ui.theme.TintPdf
import com.ahmed.exfileexplorer.ui.theme.TintSuccess
import com.ahmed.exfileexplorer.ui.theme.TintVideo
import com.ahmed.exfileexplorer.ui.theme.TintWarning
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRowItem(
    item: FileItem,
    index: Int,
    isActivePane: Boolean,
    isSelectedRow: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTwinTreeColors.current
    val density = LocalVisualDensity.current
    val isRoot = item.sourceType == SourceType.ROOT_LIST
    val rowBg = when {
        item.isChecked -> colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
        isSelectedRow && isActivePane -> colors.selectedRowBg
        index % 2 == 1 -> if (isActivePane) colors.rowAltBg else colors.inactivePaneBg
        else -> Color.Transparent
    }
    val context = LocalContext.current
    val contentAlpha = when {
        !isActivePane -> 0.62f
        item.isHidden -> 0.62f
        else -> 1f
    }
    val primaryTextColor = if (contentAlpha < 1f) colors.textPrimary.copy(alpha = contentAlpha) else colors.textPrimary
    val secondaryTextColor = if (contentAlpha < 1f) colors.textSecondary.copy(alpha = contentAlpha) else colors.textSecondary

    val indentUnit = 15.dp
    val guideColor = colors.treeGuide
    val dividerColor = colors.border.copy(alpha = 0.6f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .drawBehind {
                // Classic hairline row separator (zero extra Compose layout nodes!)
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, size.height - 0.5.dp.toPx()),
                    end = Offset(size.width, size.height - 0.5.dp.toPx()),
                    strokeWidth = 0.5.dp.toPx()
                )
                // Draw subtle vertical tree indentation guides for nested expanded folders
                if (!isRoot && item.depth > 0) {
                    val stepPx = indentUnit.toPx()
                    val strokeW = 1.dp.toPx()
                    for (level in 0 until item.depth) {
                        val x = stepPx * level + (stepPx * 0.6f)
                        val drawFull = ((item.treeGuideMask shr level) and 1L) == 1L
                        if (drawFull || level == item.depth - 1) {
                            val endY = if (level == item.depth - 1 && item.isLastSibling) size.height * 0.5f else size.height
                            drawLine(
                                color = guideColor,
                                start = Offset(x, 0f),
                                end = Offset(x, endY),
                                strokeWidth = strokeW
                            )
                            if (level == item.depth - 1) {
                                drawLine(
                                    color = guideColor,
                                    start = Offset(x, size.height * 0.5f),
                                    end = Offset(x + stepPx * 0.5f, size.height * 0.5f),
                                    strokeWidth = strokeW
                                )
                            }
                        }
                    }
                }
            }
            .padding(
                start = if (isRoot) 8.dp else (2.dp + indentUnit * item.depth),
                end = 2.dp,
                top = density.rowVerticalPadding,
                bottom = density.rowVerticalPadding
            )
            .testTag("file_row_${item.id.hashCode()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Tree expand/collapse chevron for local directories
        if (!isRoot && item.isDirectory && item.sourceType == SourceType.LOCAL) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleExpand)
                    .testTag("expand_${item.name}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.isExpanded) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight,
                    contentDescription = if (item.isExpanded) "Collapse folder" else "Expand folder",
                    tint = if (item.isExpanded) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else if (!isRoot) {
            Spacer(modifier = Modifier.width(8.dp))
        }

        // File / folder icon or Coil thumbnail + optional "?" multi-handler badge
        Box(modifier = Modifier.size(density.iconSize + 4.dp), contentAlignment = Alignment.Center) {
            val (iconVec, tint) = iconAndTintFor(item)
            val showThumb = !isRoot && !item.isDirectory && item.sourceType == SourceType.LOCAL && (item.isImage || item.isVideo)
            if (showThumb) {
                val thumbRequest = remember(item.path, item.lastModified) {
                    ImageRequest.Builder(context)
                        .data(File(item.path))
                        .size(128, 128)
                        .crossfade(false)
                        .memoryCacheKey("${item.path}_${item.lastModified}")
                        .build()
                }
                AsyncImage(
                    model = thumbRequest,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(density.iconSize)
                        .clip(RoundedCornerShape(3.dp))
                        .border(0.5.dp, colors.border, RoundedCornerShape(3.dp))
                )
            } else {
                // Classic X-plore flat borderless icon directly on the row (no rounded pill box)
                val iconTint = if (contentAlpha < 1f) tint.copy(alpha = contentAlpha) else tint
                Icon(
                    imageVector = iconVec,
                    contentDescription = item.name,
                    tint = iconTint,
                    modifier = Modifier.size((density.iconSize.value * 0.88f).dp)
                )
            }

            if (item.hasMultipleHandlers && !item.isDirectory) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .border(1.dp, colors.activePaneBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "?",
                        color = Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 8.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Main name, metadata, and optional storage usage bar
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = primaryTextColor,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = (14f * density.fontScale).sp,
                    fontWeight = if (item.isDirectory || isRoot) FontWeight.SemiBold else FontWeight.Normal
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (isRoot) {
                item.extraSubtitle?.let { sub ->
                    Text(
                        text = sub,
                        color = secondaryTextColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = (10.5f * density.fontScale).sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.storageTotal > 0L) {
                    val used = (item.storageTotal - item.storageFree).coerceAtLeast(0L)
                    val fraction = (used.toFloat() / item.storageTotal.toFloat()).coerceIn(0f, 1f)
                    val storageLabel = remember(item.storageFree, item.storageTotal) {
                        "${FormatUtils.formatBytes(item.storageFree)} free / ${FormatUtils.formatBytes(item.storageTotal)}"
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(1.dp)),
                            color = if (fraction > 0.9f) TintDanger else colors.accent,
                            trackColor = colors.border
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = storageLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = (9.5f * density.fontScale).sp),
                            color = secondaryTextColor,
                            maxLines = 1
                        )
                    }
                }
            } else {
                val meta = remember(item.isDirectory, item.size, item.lastModified, item.childCount) {
                    if (item.isDirectory) {
                        val cnt = item.childCount?.let { "$it items" } ?: "Folder"
                        "$cnt  •  ${FormatUtils.formatDate(item.lastModified)}"
                    } else {
                        "${FormatUtils.formatBytes(item.size)}  •  ${FormatUtils.formatDate(item.lastModified)}"
                    }
                }
                Text(
                    text = meta,
                    color = secondaryTextColor,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = (10.5f * density.fontScale).sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Always-available edge multi-selection checkbox (never shifts layout!)
        if (!isRoot) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clickable(onClick = onToggleCheck)
                    .testTag("check_${item.name}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (item.isChecked) colors.accent else Color.Transparent)
                        .border(
                            width = if (item.isChecked) 0.dp else 1.5.dp,
                            color = if (item.isChecked) colors.accent else colors.textSecondary.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(3.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.isChecked) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Marked",
                            tint = if (colors.isDark) Color(0xFF141414) else Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun iconAndTintFor(item: FileItem): Pair<ImageVector, Color> {
    if (item.sourceType == SourceType.ROOT_LIST) {
        return when (item.rootEntryType) {
            RootEntryType.INTERNAL -> Icons.Outlined.PhoneAndroid to Color(0xFF3B82F6)
            RootEntryType.SDCARD -> Icons.Outlined.SdStorage to Color(0xFFF59E0B)
            RootEntryType.USB -> Icons.Outlined.Usb to Color(0xFF06B6D4)
            RootEntryType.ROOT -> Icons.Outlined.Security to Color(0xFFEF4444)
            RootEntryType.RECENT -> Icons.Outlined.History to Color(0xFF8B5CF6)
            RootEntryType.PHOTOS -> Icons.Outlined.PhotoLibrary to TintImage
            RootEntryType.VIDEOS -> Icons.Outlined.Movie to TintVideo
            RootEntryType.MUSIC -> Icons.Outlined.MusicNote to TintAudio
            RootEntryType.DOCUMENTS -> Icons.Outlined.Description to TintDoc
            RootEntryType.DOWNLOADS -> Icons.Outlined.Download to Color(0xFF0EA5E9)
            RootEntryType.LAN -> Icons.Outlined.Lan to Color(0xFF14B8A6)
            RootEntryType.FTP -> Icons.Outlined.Storage to Color(0xFFF97316)
            RootEntryType.CLOUD -> Icons.Outlined.Cloud to Color(0xFF60A5FA)
            RootEntryType.APPS -> Icons.Outlined.Apps to TintSuccess
            RootEntryType.SFTP -> Icons.Outlined.Terminal to Color(0xFFA78BFA)
            RootEntryType.WIFI -> Icons.Outlined.Wifi to Color(0xFF22D3EE)
            RootEntryType.DLNA -> Icons.Outlined.CastConnected to Color(0xFFFB7185)
            RootEntryType.VAULT -> Icons.Outlined.EnhancedEncryption to Color(0xFFFBBF24)
            RootEntryType.SYNC -> Icons.Outlined.Sync to Color(0xFF34D399)
            RootEntryType.GIT -> Icons.Outlined.Commit to Color(0xFFF97316)
            RootEntryType.TRASH -> Icons.Outlined.DeleteSweep to Color(0xFF94A3B8)
            null -> Icons.Outlined.Star to Color(0xFFEAB308)
        }
    }
    if (item.isDirectory) {
        return Icons.Rounded.Folder to TintFolder
    }
    return when {
        item.isImage -> Icons.Outlined.Image to TintImage
        item.isVideo -> Icons.Outlined.VideoFile to TintVideo
        item.isAudio -> Icons.Outlined.AudioFile to TintAudio
        item.isPdf -> Icons.Outlined.PictureAsPdf to TintPdf
        item.isZip || item.isOtherArchive -> Icons.Outlined.FolderZip to TintArchive
        item.isApk -> Icons.Outlined.Android to TintApk
        item.isSqlite -> Icons.Outlined.Storage to TintDb
        item.isText || item.isHtml -> Icons.Outlined.Code to TintCode
        else -> Icons.Outlined.InsertDriveFile to Color(0xFF94A3B8)
    }
}
