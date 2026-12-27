package com.ahmed.exfileexplorer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.exfileexplorer.data.model.CenterAction
import com.ahmed.exfileexplorer.data.model.ClipboardMode
import com.ahmed.exfileexplorer.data.model.ClipboardState
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.PaneId
import com.ahmed.exfileexplorer.data.model.PaneState
import com.ahmed.exfileexplorer.data.model.SortField
import com.ahmed.exfileexplorer.data.model.SourceType
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors

@Composable
fun DualPaneWorkspace(
    leftPane: PaneState,
    rightPane: PaneState,
    activePaneId: PaneId,
    centerActions: List<CenterAction>,
    clipboard: ClipboardState,
    showClipboardBar: Boolean,
    isActionEnabled: (CenterAction) -> Boolean,
    onSelectPane: (PaneId) -> Unit,
    onSwitchPane: () -> Unit,
    onSameFolder: () -> Unit,
    onGoRoot: (PaneId) -> Unit,
    onGoBack: (PaneId) -> Unit,
    onGoForward: (PaneId) -> Unit,
    onRefresh: (PaneId) -> Unit,
    onSortChange: (PaneId, SortField?, Boolean, Boolean) -> Unit,
    onItemTap: (PaneId, FileItem) -> Unit,
    onItemLongPress: (PaneId, FileItem) -> Unit,
    onToggleExpand: (PaneId, FileItem) -> Unit,
    onToggleCheck: (PaneId, FileItem) -> Unit,
    onActionTap: (CenterAction) -> Unit,
    onActionLongPress: (CenterAction) -> Unit,
    onPasteClipboard: () -> Unit,
    onClearClipboard: () -> Unit,
    onOpenSearch: () -> Unit,
    onGrantStorage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTwinTreeColors.current
    val activePane = if (activePaneId == PaneId.LEFT) leftPane else rightPane
    val inactivePane = if (activePaneId == PaneId.LEFT) rightPane else leftPane
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(activePaneId) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum > 140f || dragAccum < -140f) {
                                onSwitchPane()
                            }
                            dragAccum = 0f
                        }
                    )
                }
        ) {
            val isDualVisible = maxWidth >= 600.dp
            if (isDualVisible) {
                // Landscape / Tablet: Left Pane | Center Action Ribbon | Right Pane
                Row(modifier = Modifier.fillMaxSize()) {
                    PaneView(
                        pane = leftPane,
                        isActive = activePaneId == PaneId.LEFT,
                        onFocus = { onSelectPane(PaneId.LEFT) },
                        onGoRoot = { onGoRoot(PaneId.LEFT) },
                        onGoBack = { onGoBack(PaneId.LEFT) },
                        onGoForward = { onGoForward(PaneId.LEFT) },
                        onRefresh = { onRefresh(PaneId.LEFT) },
                        onSortChange = { f, a, ff -> onSortChange(PaneId.LEFT, f, a, ff) },
                        onItemTap = { onItemTap(PaneId.LEFT, it) },
                        onItemLongPress = { onItemLongPress(PaneId.LEFT, it) },
                        onToggleExpand = { onToggleExpand(PaneId.LEFT, it) },
                        onToggleCheck = { onToggleCheck(PaneId.LEFT, it) },
                        onOpenSearch = onOpenSearch,
                        onGrantStorage = onGrantStorage,
                        modifier = Modifier.weight(1f)
                    )
                    CenterButtonBar(
                        actions = centerActions,
                        isActionEnabled = isActionEnabled,
                        onActionTap = onActionTap,
                        onActionLongPress = onActionLongPress
                    )
                    PaneView(
                        pane = rightPane,
                        isActive = activePaneId == PaneId.RIGHT,
                        onFocus = { onSelectPane(PaneId.RIGHT) },
                        onGoRoot = { onGoRoot(PaneId.RIGHT) },
                        onGoBack = { onGoBack(PaneId.RIGHT) },
                        onGoForward = { onGoForward(PaneId.RIGHT) },
                        onRefresh = { onRefresh(PaneId.RIGHT) },
                        onSortChange = { f, a, ff -> onSortChange(PaneId.RIGHT, f, a, ff) },
                        onItemTap = { onItemTap(PaneId.RIGHT, it) },
                        onItemLongPress = { onItemLongPress(PaneId.RIGHT, it) },
                        onToggleExpand = { onToggleExpand(PaneId.RIGHT, it) },
                        onToggleCheck = { onToggleCheck(PaneId.RIGHT, it) },
                        onOpenSearch = onOpenSearch,
                        onGrantStorage = onGrantStorage,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                // Portrait: Slim blue-arrow destination bar + Active pane + Outer-edge Center Button Bar
                Column(modifier = Modifier.fillMaxSize()) {
                    DestinationBar(
                        inactivePane = inactivePane,
                        activeLabel = if (activePaneId == PaneId.LEFT) "A" else "B",
                        targetLabel = if (activePaneId == PaneId.LEFT) "B" else "A",
                        onSwitchPane = onSwitchPane,
                        onSameFolder = onSameFolder
                    )
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        PaneView(
                            pane = activePane,
                            isActive = true,
                            onFocus = {},
                            onGoRoot = { onGoRoot(activePane.id) },
                            onGoBack = { onGoBack(activePane.id) },
                            onGoForward = { onGoForward(activePane.id) },
                            onRefresh = { onRefresh(activePane.id) },
                            onSortChange = { f, a, ff -> onSortChange(activePane.id, f, a, ff) },
                            onItemTap = { onItemTap(activePane.id, it) },
                            onItemLongPress = { onItemLongPress(activePane.id, it) },
                            onToggleExpand = { onToggleExpand(activePane.id, it) },
                            onToggleCheck = { onToggleCheck(activePane.id, it) },
                            onOpenSearch = onOpenSearch,
                            onGrantStorage = onGrantStorage,
                            modifier = Modifier.weight(1f)
                        )
                        CenterButtonBar(
                            actions = centerActions,
                            isActionEnabled = isActionEnabled,
                            onActionTap = onActionTap,
                            onActionLongPress = onActionLongPress
                        )
                    }
                }
            }
        }

        // Dismissible clipboard toolbar at bottom when items are copied/cut
        AnimatedVisibility(
            visible = showClipboardBar && clipboard.isActive,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            Surface(
                color = colors.destinationBarBg,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 0.5.dp, color = colors.accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${if (clipboard.mode == ClipboardMode.CUT) "Cut" else "Copied"}: ${clipboard.items.size} item(s)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Button(
                        onClick = onPasteClipboard,
                        modifier = Modifier.testTag("clipboard_paste_btn")
                    ) {
                        Text("Paste here")
                    }
                    IconButton(onClick = onClearClipboard, modifier = Modifier.testTag("clipboard_clear_btn")) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear clipboard", tint = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationBar(
    inactivePane: PaneState,
    activeLabel: String,
    targetLabel: String,
    onSwitchPane: () -> Unit,
    onSameFolder: () -> Unit
) {
    val colors = LocalTwinTreeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.destinationBarBg)
            .clickable(onClick = onSwitchPane)
            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
            .testTag("destination_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(colors.accent)
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = activeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
            contentDescription = "Destination pane arrow",
            tint = colors.accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$targetLabel: ${inactivePane.currentTitle}",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
            color = colors.destinationBarFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onSameFolder,
            modifier = Modifier.testTag("same_folder_btn")
        ) {
            Icon(
                imageVector = Icons.Outlined.SyncAlt,
                contentDescription = "Mirror same folder",
                tint = colors.destinationBarFg,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PaneView(
    pane: PaneState,
    isActive: Boolean,
    onFocus: () -> Unit,
    onGoRoot: () -> Unit,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onRefresh: () -> Unit,
    onSortChange: (SortField?, Boolean, Boolean) -> Unit,
    onItemTap: (FileItem) -> Unit,
    onItemLongPress: (FileItem) -> Unit,
    onToggleExpand: (FileItem) -> Unit,
    onToggleCheck: (FileItem) -> Unit,
    onOpenSearch: () -> Unit,
    onGrantStorage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTwinTreeColors.current
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(if (isActive) colors.activePaneBg else colors.inactivePaneBg)
            .border(
                width = if (isActive) 1.5.dp else 0.5.dp,
                color = if (isActive) colors.accent.copy(alpha = 0.55f) else colors.border
            )
            .clickable(enabled = !isActive, onClick = onFocus)
            .testTag("pane_${pane.id.name.lowercase()}")
    ) {
        // Compact Pane Header with path, history arrows, sort, search, refresh
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isActive) colors.ribbonBg.copy(alpha = 0.7f) else colors.inactivePaneBg)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onFocus(); onGoRoot() }) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = "Locations root",
                    tint = if (isActive) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onFocus)
            ) {
                Text(
                    text = pane.currentTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isActive) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    pane.selectedCount > 0 -> "${pane.selectedCount} selected"
                    pane.sourceType == SourceType.ROOT_LIST -> "${pane.items.size} locations"
                    pane.sourceType == SourceType.ZIP -> "ZIP archive"
                    else -> pane.currentPath
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    color = if (pane.selectedCount > 0) colors.accent else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (pane.backStack.isNotEmpty()) {
                IconButton(onClick = { onFocus(); onGoBack() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (pane.forwardStack.isNotEmpty()) {
                IconButton(onClick = { onFocus(); onGoForward() }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "Forward",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box {
                IconButton(onClick = { onFocus(); sortMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Sort,
                        contentDescription = "Sort options",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                    SortField.entries.forEach { field ->
                        val active = pane.sortConfig.field == field
                        val arrow = if (active) (if (pane.sortConfig.ascending) " ↑" else " ↓") else ""
                        DropdownMenuItem(
                            text = { Text("${field.label}$arrow") },
                            onClick = {
                                onSortChange(field, false, false)
                                sortMenuExpanded = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (pane.sortConfig.foldersFirst) "✓ Folders first" else "Folders first") },
                        onClick = {
                            onSortChange(null, false, true)
                            sortMenuExpanded = false
                        }
                    )
                }
            }
            IconButton(onClick = { onFocus(); onOpenSearch() }) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = { onFocus(); onRefresh() }) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        HorizontalDivider(color = colors.border, thickness = 0.5.dp)

        // Pane Body
        when {
            pane.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(28.dp))
                }
            }
            pane.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.FolderOff, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(pane.errorMessage, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onGrantStorage) { Text("Open Storage Permissions") }
                }
            }
            pane.items.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = colors.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Empty folder", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Use More → New Folder or copy files from the other pane.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(
                        items = pane.items,
                        key = { _, it -> "${pane.id.name}_${it.id}" }
                    ) { index, item ->
                        FileRowItem(
                            item = item,
                            index = index,
                            isActivePane = isActive,
                            isSelectedRow = pane.selectedRowPath == item.path,
                            onTap = { onItemTap(item) },
                            onLongPress = { onItemLongPress(item) },
                            onToggleExpand = { onToggleExpand(item) },
                            onToggleCheck = { onToggleCheck(item) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(48.dp)) }
                }
            }
        }
    }
}
