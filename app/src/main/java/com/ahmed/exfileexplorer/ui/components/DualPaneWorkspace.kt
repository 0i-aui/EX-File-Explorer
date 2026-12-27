package com.ahmed.exfileexplorer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewCarousel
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()

    // Keep independent scroll state per pane across panel switches and layout toggles
    val leftListState = rememberLazyListState()
    val rightListState = rememberLazyListState()

    // In portrait phones, let the user toggle between Stacked Split (both panels visible) and Swipe Pager
    var portraitSplitMode by rememberSaveable { mutableStateOf(false) }

    val pagerState = rememberPagerState(
        initialPage = if (activePaneId == PaneId.LEFT) 0 else 1,
        pageCount = { 2 }
    )

    val currentActivePaneId by rememberUpdatedState(activePaneId)
    val isSplitState by rememberUpdatedState(portraitSplitMode)

    // Keep HorizontalPager synchronized when activePaneId changes via button/tab/action
    LaunchedEffect(activePaneId, portraitSplitMode) {
        if (!portraitSplitMode) {
            val target = if (activePaneId == PaneId.LEFT) 0 else 1
            if (pagerState.currentPage != target) {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    // Keep activePaneId synchronized when user swipes between Pane A and Pane B
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (!isSplitState) {
                    val targetId = if (page == 0) PaneId.LEFT else PaneId.RIGHT
                    if (targetId != currentActivePaneId) {
                        onSelectPane(targetId)
                    }
                }
            }
    }

    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                // Landscape / Tablet: Left Pane | Center Action Ribbon | Right Pane
                Row(modifier = Modifier.fillMaxSize()) {
                    PaneView(
                        pane = leftPane,
                        isActive = activePaneId == PaneId.LEFT,
                        listState = leftListState,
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
                        onActionLongPress = onActionLongPress,
                        horizontal = false
                    )
                    PaneView(
                        pane = rightPane,
                        isActive = activePaneId == PaneId.RIGHT,
                        listState = rightListState,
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
                Column(modifier = Modifier.fillMaxSize()) {
                    // Always-visible Panel A | Panel B tab switcher + Split View toggle + Mirror button
                    PortraitPaneSwitcherBar(
                        leftPane = leftPane,
                        rightPane = rightPane,
                        activePaneId = activePaneId,
                        isSplitMode = portraitSplitMode,
                        onSelectPane = { id ->
                            onSelectPane(id)
                            if (!portraitSplitMode) {
                                scope.launch {
                                    pagerState.animateScrollToPage(if (id == PaneId.LEFT) 0 else 1)
                                }
                            }
                        },
                        onToggleSplit = { portraitSplitMode = !portraitSplitMode },
                        onSameFolder = onSameFolder
                    )

                    if (portraitSplitMode) {
                        // Stacked Split Mode: Both panels visible at once with horizontal action bar in middle!
                        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            PaneView(
                                pane = leftPane,
                                isActive = activePaneId == PaneId.LEFT,
                                listState = leftListState,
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
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                            CenterButtonBar(
                                actions = centerActions,
                                isActionEnabled = isActionEnabled,
                                onActionTap = onActionTap,
                                onActionLongPress = onActionLongPress,
                                horizontal = true
                            )
                            PaneView(
                                pane = rightPane,
                                isActive = activePaneId == PaneId.RIGHT,
                                listState = rightListState,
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
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    } else {
                        // Single / Swipe Pager Mode: smooth native HorizontalPager keeping BOTH panes alive in memory
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) { page ->
                                val pane = if (page == 0) leftPane else rightPane
                                val id = if (page == 0) PaneId.LEFT else PaneId.RIGHT
                                val listState = if (page == 0) leftListState else rightListState
                                PaneView(
                                    pane = pane,
                                    isActive = activePaneId == id,
                                    listState = listState,
                                    onFocus = { onSelectPane(id) },
                                    onGoRoot = { onGoRoot(id) },
                                    onGoBack = { onGoBack(id) },
                                    onGoForward = { onGoForward(id) },
                                    onRefresh = { onRefresh(id) },
                                    onSortChange = { f, a, ff -> onSortChange(id, f, a, ff) },
                                    onItemTap = { onItemTap(id, it) },
                                    onItemLongPress = { onItemLongPress(id, it) },
                                    onToggleExpand = { onToggleExpand(id, it) },
                                    onToggleCheck = { onToggleCheck(id, it) },
                                    onOpenSearch = onOpenSearch,
                                    onGrantStorage = onGrantStorage,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            CenterButtonBar(
                                actions = centerActions,
                                isActionEnabled = isActionEnabled,
                                onActionTap = onActionTap,
                                onActionLongPress = onActionLongPress,
                                horizontal = false
                            )
                        }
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
private fun PortraitPaneSwitcherBar(
    leftPane: PaneState,
    rightPane: PaneState,
    activePaneId: PaneId,
    isSplitMode: Boolean,
    onSelectPane: (PaneId) -> Unit,
    onToggleSplit: () -> Unit,
    onSameFolder: () -> Unit
) {
    val colors = LocalTwinTreeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(colors.ribbonBg)
            .border(width = 0.5.dp, color = colors.border)
            .testTag("destination_bar"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PaneTabChip(
            label = "A",
            title = leftPane.currentTitle,
            selectedCount = leftPane.selectedCount,
            isActive = activePaneId == PaneId.LEFT,
            onClick = { onSelectPane(PaneId.LEFT) },
            modifier = Modifier.weight(1f).fillMaxHeight().testTag("tab_pane_left")
        )
        Icon(
            imageVector = if (activePaneId == PaneId.LEFT) Icons.AutoMirrored.Outlined.ArrowForward else Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Destination direction",
            tint = colors.destinationBarFg,
            modifier = Modifier.size(16.dp)
        )
        PaneTabChip(
            label = "B",
            title = rightPane.currentTitle,
            selectedCount = rightPane.selectedCount,
            isActive = activePaneId == PaneId.RIGHT,
            onClick = { onSelectPane(PaneId.RIGHT) },
            modifier = Modifier.weight(1f).fillMaxHeight().testTag("tab_pane_right")
        )
        IconButton(
            onClick = onToggleSplit,
            modifier = Modifier.testTag("toggle_split_view_btn")
        ) {
            Icon(
                imageVector = if (isSplitMode) Icons.Outlined.ViewCarousel else Icons.Outlined.ViewAgenda,
                contentDescription = if (isSplitMode) "Switch to swipe mode" else "Show both panes (Split view)",
                tint = if (isSplitMode) colors.destinationBarFg else colors.textPrimary,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(
            onClick = onSameFolder,
            modifier = Modifier.testTag("same_folder_btn")
        ) {
            Icon(
                imageVector = Icons.Outlined.SyncAlt,
                contentDescription = "Mirror same folder",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PaneTabChip(
    label: String,
    title: String,
    selectedCount: Int,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalTwinTreeColors.current
    val bg = if (isActive) colors.activePaneBg else Color.Transparent
    Box(
        modifier = modifier
            .background(bg)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isActive) colors.accent else colors.border),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) (if (colors.isDark) Color(0xFF141414) else Color.White) else colors.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (selectedCount > 0) "$title ($selectedCount)" else title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isActive) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(colors.destinationBarFg)
            )
        }
    }
}

@Composable
private fun PaneView(
    pane: PaneState,
    isActive: Boolean,
    listState: LazyListState,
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
                width = if (isActive) 1.dp else 0.5.dp,
                color = if (isActive) colors.accent.copy(alpha = 0.7f) else colors.border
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
                    pane.sourceType == SourceType.ZIP -> "Archive"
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
            pane.isLoading && pane.items.isEmpty() -> {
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
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = pane.items,
                        key = { _, it -> "${pane.id.name}_${it.id}" },
                        contentType = { _, it ->
                            when {
                                it.sourceType == SourceType.ROOT_LIST -> 0
                                it.isDirectory -> 1
                                else -> 2
                            }
                        }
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
                    item(key = "${pane.id.name}_bottom_spacer") {
                        Spacer(modifier = Modifier.height(48.dp))
                    }
                }
            }
        }
    }
}
