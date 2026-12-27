package com.ahmed.exfileexplorer

import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahmed.exfileexplorer.data.db.KeystoreCrypto
import com.ahmed.exfileexplorer.data.fs.LocalFileProvider
import com.ahmed.exfileexplorer.data.model.ActiveOverlay
import com.ahmed.exfileexplorer.data.model.CenterAction
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.SourceType
import com.ahmed.exfileexplorer.ui.MainViewModel
import com.ahmed.exfileexplorer.ui.components.BatchRenameDialog
import com.ahmed.exfileexplorer.ui.components.ButtonBarConfigDialog
import com.ahmed.exfileexplorer.ui.components.DeleteConfirmDialog
import com.ahmed.exfileexplorer.ui.components.DualPaneWorkspace
import com.ahmed.exfileexplorer.ui.components.FolderSizeDialog
import com.ahmed.exfileexplorer.ui.components.ItemContextMenuDialog
import com.ahmed.exfileexplorer.ui.components.MoreMenuDialog
import com.ahmed.exfileexplorer.ui.components.PropertiesDialog
import com.ahmed.exfileexplorer.ui.components.QuickSettingsOverlay
import com.ahmed.exfileexplorer.ui.components.TextInputDialog
import com.ahmed.exfileexplorer.ui.components.TransferConfirmDialog
import com.ahmed.exfileexplorer.ui.components.TransferProgressDialog
import com.ahmed.exfileexplorer.ui.theme.AccentPreset
import com.ahmed.exfileexplorer.ui.theme.AppThemeMode
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.TwinTreeTheme
import com.ahmed.exfileexplorer.ui.tools.AppManagerScreen
import com.ahmed.exfileexplorer.ui.tools.CloudOAuthSettingsScreen
import com.ahmed.exfileexplorer.ui.tools.DiskMapScreen
import com.ahmed.exfileexplorer.ui.tools.FavoritesScreen
import com.ahmed.exfileexplorer.ui.tools.GitScreen
import com.ahmed.exfileexplorer.ui.tools.RecycleBinScreen
import com.ahmed.exfileexplorer.ui.tools.SearchSheetScreen
import com.ahmed.exfileexplorer.ui.tools.ServerManagerScreen
import com.ahmed.exfileexplorer.ui.tools.SettingsScreen
import com.ahmed.exfileexplorer.ui.tools.SshTerminalScreen
import com.ahmed.exfileexplorer.ui.tools.StoragePermissionsScreen
import com.ahmed.exfileexplorer.ui.tools.SyncManagerScreen
import com.ahmed.exfileexplorer.ui.tools.VaultScreen
import com.ahmed.exfileexplorer.ui.tools.WifiShareScreen
import com.ahmed.exfileexplorer.ui.viewers.ApkViewerScreen
import com.ahmed.exfileexplorer.ui.viewers.AudioPlayerScreen
import com.ahmed.exfileexplorer.ui.viewers.GalleryGridScreen
import com.ahmed.exfileexplorer.ui.viewers.HexViewerScreen
import com.ahmed.exfileexplorer.ui.viewers.HtmlViewerScreen
import com.ahmed.exfileexplorer.ui.viewers.ImageViewerScreen
import com.ahmed.exfileexplorer.ui.viewers.PdfViewerScreen
import com.ahmed.exfileexplorer.ui.viewers.SqliteViewerScreen
import com.ahmed.exfileexplorer.ui.viewers.TextEditorScreen
import com.ahmed.exfileexplorer.ui.viewers.VideoPlayerScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwinTreeRoot(viewModel)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (viewModel.settings.value.volumeKeyScroll && viewModel.overlayStack.value.isEmpty()) {
                        viewModel.handleHardwareKeyScroll(isVolumeUp = true)
                        return true
                    }
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (viewModel.settings.value.volumeKeyScroll && viewModel.overlayStack.value.isEmpty()) {
                        viewModel.handleHardwareKeyScroll(isVolumeUp = false)
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

@Composable
private fun TwinTreeRoot(vm: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by vm.settings.collectAsStateWithLifecycle()
    val leftPane by vm.leftPane.collectAsStateWithLifecycle()
    val rightPane by vm.rightPane.collectAsStateWithLifecycle()
    val activePaneId by vm.activePaneId.collectAsStateWithLifecycle()
    val clipboard by vm.clipboard.collectAsStateWithLifecycle()
    val transferProgress by vm.transferProgress.collectAsStateWithLifecycle()
    val pendingConfirm by vm.pendingConfirm.collectAsStateWithLifecycle()
    val folderSizeState by vm.folderSizeState.collectAsStateWithLifecycle()
    val propertiesState by vm.propertiesState.collectAsStateWithLifecycle()
    val overlayStack by vm.overlayStack.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val servers by vm.servers.collectAsStateWithLifecycle()
    val trashItems by vm.trashItems.collectAsStateWithLifecycle()
    val syncProfiles by vm.syncProfiles.collectAsStateWithLifecycle()
    val vaultVerifier by vm.vaultVerifier.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val isLocked by vm.isAppLocked.collectAsStateWithLifecycle()
    val safHint by vm.safPermissionHint.collectAsStateWithLifecycle()

    // Dialog states
    var contextTarget by remember { mutableStateOf<Pair<FileItem, List<FileItem>>?>(null) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<List<FileItem>?>(null) }
    var batchRenameTarget by remember { mutableStateOf<List<FileItem>?>(null) }
    var zipTarget by remember { mutableStateOf<List<FileItem>?>(null) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    var showPatternDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showBarConfig by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.consumeToast()
        }
    }

    val themeMode = remember(settings.themeMode) {
        AppThemeMode.entries.find { it.name == settings.themeMode } ?: AppThemeMode.DARK
    }
    val accentPreset = remember(settings.accentKey) {
        AccentPreset.entries.find { it.key == settings.accentKey } ?: AccentPreset.COBALT
    }
    val centerActions = remember(settings.centerBarIds) {
        settings.centerBarIds.mapNotNull { CenterAction.fromId(it) }.ifEmpty { CenterAction.defaultBar }
    }

    TwinTreeTheme(
        themeMode = themeMode,
        accentPreset = accentPreset,
        fontScale = settings.fontScale,
        iconSizeDp = settings.iconSizeDp,
        rowDensity = settings.rowDensity,
        isRtl = settings.languageCode == "ar"
    ) {
        val colors = LocalTwinTreeColors.current

        if (isLocked) {
            AppLockGate(onUnlock = { vm.unlockApp(it) })
            return@TwinTreeTheme
        }

        // Back button pops overlays first, then active pane history
        val currentActivePaneState = if (activePaneId == com.ahmed.exfileexplorer.data.model.PaneId.LEFT) leftPane else rightPane
        BackHandler(enabled = overlayStack.isNotEmpty() || currentActivePaneState.sourceType != SourceType.ROOT_LIST) {
            if (!vm.popOverlay()) {
                vm.navigateBack(activePaneId)
            }
        }

        fun activeTargetItems(): List<FileItem> {
            val pane = vm.activePane()
            return if (pane.checkedPaths.isNotEmpty()) pane.markedItems
            else pane.selectedRowPath?.let { path -> pane.items.filter { it.path == path && it.sourceType != SourceType.ROOT_LIST } } ?: emptyList()
        }

        fun runActionId(actionId: String) {
            val pane = vm.activePane()
            val targets = activeTargetItems()
            when (actionId) {
                "info" -> targets.firstOrNull()?.let { vm.showProperties(it) } ?: vm.showToast("Select an item first")
                "calc_size" -> targets.firstOrNull { it.isDirectory }?.let { vm.calculateFolderSize(it) }
                    ?: targets.firstOrNull()?.let { vm.showProperties(it) }
                "rename" -> targets.firstOrNull()?.let { renameTarget = it } ?: vm.showToast("Select an item to rename")
                "batch_rename" -> if (targets.isNotEmpty()) batchRenameTarget = targets
                "copy" -> vm.requestTransfer(targets, isMove = false)
                "move" -> vm.requestTransfer(targets, isMove = true)
                "clip_copy" -> vm.copyToClipboard(targets)
                "clip_cut" -> vm.cutToClipboard(targets)
                "clip_paste" -> vm.pasteClipboardHere()
                "clip_clear" -> vm.clearClipboard()
                "delete" -> if (targets.isNotEmpty()) deleteTarget = targets
                "delete_permanent" -> if (targets.isNotEmpty()) vm.deleteItems(targets, permanent = true)
                "zip" -> if (targets.isNotEmpty()) zipTarget = targets
                "extract" -> targets.firstOrNull { it.isZip }?.let { vm.extractArchive(it, toOtherPane = false) }
                    ?: vm.showToast("Select a ZIP archive to extract")
                "share" -> vm.shareItems(targets)
                "open_with" -> targets.firstOrNull()?.let { vm.openWithSystemChooser(it) }
                "more" -> showMoreMenu = true
                "quick_settings" -> showQuickSettings = true
                "new_folder" -> if (pane.sourceType == SourceType.LOCAL) showNewFolder = true else vm.showToast("Open a local folder first")
                "new_file" -> if (pane.sourceType == SourceType.LOCAL) showNewFile = true else vm.showToast("Open a local folder first")
                "switch" -> vm.switchPane()
                "same_folder" -> vm.mirrorSameFolder()
                "select_all", "mark_all" -> vm.selectAll(activePaneId)
                "unmark_all" -> vm.unmarkAll(activePaneId)
                "invert" -> vm.invertSelection(activePaneId)
                "mark_pattern" -> showPatternDialog = true
                "mark_newer" -> vm.markNewerThan(activePaneId, 24)
                "mark_larger" -> vm.markLargerThan(activePaneId, 1024L * 1024L)
                "search" -> {
                    val start = if (pane.sourceType == SourceType.LOCAL) pane.currentPath else LocalFileProvider.getPrimaryStorageDir(context).absolutePath
                    vm.pushOverlay(ActiveOverlay.SearchSheet(start))
                }
                "favorites" -> vm.pushOverlay(ActiveOverlay.FavoritesScreen)
                "add_fav" -> if (pane.sourceType == SourceType.LOCAL) vm.addFavorite(pane.currentTitle, pane.currentPath)
                "disk_map" -> {
                    val start = if (pane.sourceType == SourceType.LOCAL) pane.currentPath else LocalFileProvider.getPrimaryStorageDir(context).absolutePath
                    vm.pushOverlay(ActiveOverlay.DiskMap(start))
                }
                "gallery" -> {
                    val imgs = pane.items.filter { it.isImage }
                    vm.pushOverlay(ActiveOverlay.GalleryGrid(pane.currentTitle, imgs))
                }
                "refresh" -> vm.refreshPane(activePaneId)
                "go_root" -> vm.loadRootList(activePaneId)
                "duplicate" -> if (targets.isNotEmpty()) vm.duplicateItems(targets)
                "configure_bar" -> showBarConfig = true
                "settings" -> vm.pushOverlay(ActiveOverlay.SettingsScreen)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Minimized background transfer banner
                AnimatedVisibility(visible = transferProgress.isActive && transferProgress.isMinimized) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.destinationBarBg)
                            .clickable { vm.restoreTransferDialog() }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Sync, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${transferProgress.operationLabel}… ${(transferProgress.fraction * 100).toInt()}% (${transferProgress.currentFile})",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            LinearProgressIndicator(progress = { transferProgress.fraction }, modifier = Modifier.fillMaxWidth().height(3.dp))
                        }
                        Text("Open", color = colors.accent, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                }

                DualPaneWorkspace(
                    leftPane = leftPane,
                    rightPane = rightPane,
                    activePaneId = activePaneId,
                    centerActions = centerActions,
                    clipboard = clipboard,
                    showClipboardBar = settings.showClipboardBar,
                    isActionEnabled = { action ->
                        val pane = vm.activePane()
                        val hasSelection = pane.checkedPaths.isNotEmpty()
                        val hasFocused = pane.selectedRowPath != null && pane.sourceType != SourceType.ROOT_LIST
                        when (action) {
                            CenterAction.COPY, CenterAction.MOVE -> hasSelection
                            CenterAction.DELETE, CenterAction.ZIP, CenterAction.SHARE, CenterAction.DUPLICATE -> hasSelection || hasFocused
                            CenterAction.RENAME, CenterAction.INFO, CenterAction.OPEN_OTHER -> hasSelection || hasFocused
                            CenterAction.EXTRACT -> (hasSelection || hasFocused) && activeTargetItems().any { it.isZip }
                            CenterAction.CLIP_PASTE -> clipboard.isActive && pane.sourceType == SourceType.LOCAL
                            else -> true
                        }
                    },
                    onSelectPane = { vm.setActivePane(it) },
                    onSwitchPane = { vm.switchPane() },
                    onSameFolder = { vm.mirrorSameFolder() },
                    onGoRoot = { vm.loadRootList(it) },
                    onGoBack = { vm.navigateBack(it) },
                    onGoForward = { vm.navigateForward(it) },
                    onRefresh = { vm.refreshPane(it) },
                    onSortChange = { id, f, a, ff -> vm.updateSort(id, f, a, ff) },
                    onItemTap = { id, item -> vm.onItemTap(id, item) },
                    onItemLongPress = { id, item ->
                        vm.setActivePane(id)
                        if (item.sourceType == SourceType.ROOT_LIST) {
                            vm.onItemTap(id, item)
                        } else {
                            val pane = vm.activePane()
                            val list = if (item.path in pane.checkedPaths) pane.markedItems else listOf(item)
                            contextTarget = item to list
                        }
                    },
                    onToggleExpand = { id, item -> vm.toggleFolderExpanded(id, item) },
                    onToggleCheck = { id, item -> vm.toggleItemChecked(id, item) },
                    onActionTap = { runActionId(it.id) },
                    onActionLongPress = { action ->
                        action.altActionId?.let { runActionId(it) }
                    },
                    onPasteClipboard = { vm.pasteClipboardHere() },
                    onClearClipboard = { vm.clearClipboard() },
                    onOpenSearch = { runActionId("search") },
                    onGrantStorage = { vm.pushOverlay(ActiveOverlay.StoragePermissions) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Fullscreen Overlays (Viewers, Tools, Settings)
            overlayStack.lastOrNull()?.let { overlay ->
                when (overlay) {
                    is ActiveOverlay.ImageViewer -> ImageViewerScreen(
                        items = overlay.items,
                        initialIndex = overlay.initialIndex,
                        onClose = { vm.popOverlay() },
                        onShare = { vm.shareItems(listOf(it)) },
                        onDelete = { deleteTarget = listOf(it) },
                        onCopyOther = { vm.requestTransfer(listOf(it), isMove = false) },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.GalleryGrid -> GalleryGridScreen(
                        title = overlay.title,
                        items = overlay.items,
                        onClose = { vm.popOverlay() },
                        onOpenImage = { list, idx -> vm.pushOverlay(ActiveOverlay.ImageViewer(list, idx)) },
                        onShare = { vm.shareItems(it) },
                        onDelete = { deleteTarget = it },
                        onCopyOther = { vm.requestTransfer(it, isMove = false) }
                    )
                    is ActiveOverlay.TextEditor -> TextEditorScreen(
                        item = overlay.item,
                        onClose = { vm.popOverlay(); vm.refreshBothPanes() },
                        onToast = { vm.showToast(it) },
                        onSavedFile = { saved -> vm.handleSavedLocalOrRemoteFile(saved) }
                    )
                    is ActiveOverlay.HtmlViewer -> HtmlViewerScreen(item = overlay.item, onClose = { vm.popOverlay() })
                    is ActiveOverlay.PdfViewer -> PdfViewerScreen(item = overlay.item, onClose = { vm.popOverlay() })
                    is ActiveOverlay.AudioPlayer -> AudioPlayerScreen(tracks = overlay.tracks, initialIndex = overlay.initialIndex, onClose = { vm.popOverlay() })
                    is ActiveOverlay.VideoPlayer -> VideoPlayerScreen(item = overlay.item, onClose = { vm.popOverlay() })
                    is ActiveOverlay.HexViewer -> HexViewerScreen(item = overlay.item, onClose = { vm.popOverlay() })
                    is ActiveOverlay.SqliteViewer -> SqliteViewerScreen(item = overlay.item, onClose = { vm.popOverlay() })
                    is ActiveOverlay.ApkViewer -> ApkViewerScreen(
                        item = overlay.item,
                        onClose = { vm.popOverlay() },
                        onOpenAsZip = { vm.openZipInPane(activePaneId, it) },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.DiskMap -> DiskMapScreen(startPath = overlay.startPath, onClose = { vm.popOverlay() })
                    is ActiveOverlay.AppManager -> AppManagerScreen(
                        onClose = { vm.popOverlay() },
                        onOpenApkAsZip = { vm.openZipInPane(activePaneId, it) },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.WifiShare -> WifiShareScreen(
                        rootPath = overlay.rootPath,
                        onClose = { vm.popOverlay(); vm.refreshBothPanes() },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.ServerManager -> ServerManagerScreen(
                        servers = servers,
                        filterCategory = overlay.filterCategory,
                        onSaveServer = { id, n, p, h, port, u, pw, dir, auth, key, pp ->
                            vm.saveServer(id, n, p, h, port, u, pw, dir, auth, key, pp)
                        },
                        onDeleteServer = { vm.deleteServer(it) },
                        onUpdateFingerprint = { id, fp -> vm.updateServerFingerprint(id, fp) },
                        onBrowseServer = { srv, pw ->
                            vm.popOverlay()
                            vm.openServerInPane(activePaneId, srv, passwordOverride = pw)
                        },
                        onOpenTerminal = { vm.pushOverlay(ActiveOverlay.SshTerminal(it)) },
                        onOpenCloudOAuth = { vm.pushOverlay(ActiveOverlay.CloudOAuthSettings) },
                        onClose = { vm.popOverlay() },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.CloudOAuthSettings -> CloudOAuthSettingsScreen(
                        onClose = { vm.popOverlay() },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.SshTerminal -> {
                        val srv = servers.find { it.id == overlay.serverId }
                        SshTerminalScreen(server = srv, onClose = { vm.popOverlay() })
                    }
                    is ActiveOverlay.SyncManager -> {
                        val src = leftPane.takeIf { it.sourceType == SourceType.LOCAL }?.currentPath ?: LocalFileProvider.getPrimaryStorageDir(context).absolutePath
                        val dst = rightPane.takeIf { it.sourceType == SourceType.LOCAL }?.currentPath ?: src
                        SyncManagerScreen(
                            profiles = syncProfiles,
                            defaultSourcePath = src,
                            defaultTargetPath = dst,
                            onSave = { vm.saveSyncProfile(it) },
                            onRun = { vm.runSyncProfile(it) },
                            onDelete = { vm.deleteSyncProfile(it) },
                            onClose = { vm.popOverlay() }
                        )
                    }
                    is ActiveOverlay.VaultScreen -> VaultScreen(
                        storedVerifier = vaultVerifier,
                        exportDirPath = overlay.exportDirPath,
                        onSaveVerifier = { ver -> scope.launch { vm.prefs.saveVaultVerifier(ver) } },
                        onClose = { vm.popOverlay(); vm.refreshBothPanes() },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.GitScreen -> GitScreen(
                        repoPath = overlay.repoPath,
                        onOpenInPane = { vm.navigatePane(activePaneId, it, SourceType.LOCAL) },
                        onClose = { vm.popOverlay() }
                    )
                    is ActiveOverlay.RecycleBin -> RecycleBinScreen(
                        items = trashItems,
                        onRestore = { vm.restoreTrashItem(it) },
                        onDeleteForever = { vm.deleteTrashPermanently(it) },
                        onEmptyAll = { vm.emptyRecycleBin() },
                        onClose = { vm.popOverlay() }
                    )
                    is ActiveOverlay.FavoritesScreen -> FavoritesScreen(
                        favorites = favorites,
                        onOpenPath = { path, title -> vm.navigatePane(activePaneId, path, SourceType.LOCAL, customTitle = title) },
                        onDelete = { vm.deleteFavorite(it) },
                        onClose = { vm.popOverlay() }
                    )
                    is ActiveOverlay.SearchSheet -> SearchSheetScreen(
                        startPath = overlay.startPath,
                        onOpenResult = { vm.openFileInBuiltInViewer(it) },
                        onClose = { vm.popOverlay() }
                    )
                    is ActiveOverlay.StoragePermissions -> StoragePermissionsScreen(
                        onClose = { vm.popOverlay(); vm.refreshBothPanes() },
                        onToast = { vm.showToast(it) }
                    )
                    is ActiveOverlay.SettingsScreen -> SettingsScreen(
                        settings = settings,
                        onUpdateTheme = { m -> scope.launch { vm.prefs.updateTheme(m) } },
                        onUpdateAccent = { k -> scope.launch { vm.prefs.updateAccent(k) } },
                        onUpdateLanguage = { l -> scope.launch { vm.prefs.updateLanguage(l) } },
                        onUpdateFontScale = { f -> scope.launch { vm.prefs.updateFontScale(f) } },
                        onUpdateIconSize = { s -> scope.launch { vm.prefs.updateIconSize(s) } },
                        onUpdateRowDensity = { d -> scope.launch { vm.prefs.updateRowDensity(d) } },
                        onUpdateShowHidden = { h -> scope.launch { vm.prefs.updateShowHidden(h); vm.refreshBothPanes() } },
                        onUpdateShowClipboard = { c -> scope.launch { vm.prefs.updateShowClipboard(c) } },
                        onUpdateVolumeScroll = { v -> scope.launch { vm.prefs.updateVolumeScroll(v) } },
                        onUpdateHiddenRoots = { ids -> scope.launch { vm.prefs.updateHiddenRoots(ids) } },
                        onUpdateRootMode = { r -> scope.launch { vm.prefs.updateRootMode(r) } },
                        onSetAppLockPin = { pin ->
                            scope.launch {
                                if (pin == null) {
                                    vm.prefs.saveAppLockPin(null)
                                    vm.prefs.updateAppLock(false)
                                } else {
                                    vm.prefs.saveAppLockPin(KeystoreCrypto.hashPasswordVerifier(pin))
                                    vm.prefs.updateAppLock(true)
                                }
                            }
                        },
                        onOpenButtonBarConfig = { showBarConfig = true },
                        onOpenStoragePerms = { vm.pushOverlay(ActiveOverlay.StoragePermissions) },
                        onClose = { vm.popOverlay() }
                    )
                }
            }
        }

        // Modal Dialogs
        contextTarget?.let { (target, list) ->
            ItemContextMenuDialog(
                target = target,
                targetItems = list,
                onDismiss = { contextTarget = null },
                onAction = { act ->
                    contextTarget = null
                    when (act) {
                        "open" -> vm.onItemTap(activePaneId, target)
                        "open_with" -> vm.openWithSystemChooser(target)
                        "copy" -> vm.requestTransfer(list, isMove = false)
                        "move" -> vm.requestTransfer(list, isMove = true)
                        "clip_copy" -> vm.copyToClipboard(list)
                        "clip_cut" -> vm.cutToClipboard(list)
                        "rename" -> renameTarget = target
                        "batch_rename" -> batchRenameTarget = list
                        "duplicate" -> vm.duplicateItems(list)
                        "delete" -> deleteTarget = list
                        "share" -> vm.shareItems(list)
                        "zip" -> zipTarget = list
                        "open_as_zip" -> vm.openZipInPane(activePaneId, target.path)
                        "extract_here" -> vm.extractArchive(target, toOtherPane = false)
                        "extract_other" -> vm.extractArchive(target, toOtherPane = true)
                        "calc_size" -> vm.calculateFolderSize(target)
                        "disk_map" -> vm.pushOverlay(ActiveOverlay.DiskMap(target.path))
                        "add_fav" -> vm.addFavorite(target.name, target.path)
                        "open_text" -> vm.pushOverlay(ActiveOverlay.TextEditor(target))
                        "open_hex" -> vm.pushOverlay(ActiveOverlay.HexViewer(target))
                        "open_apk" -> vm.pushOverlay(ActiveOverlay.ApkViewer(target))
                        "open_sqlite" -> vm.pushOverlay(ActiveOverlay.SqliteViewer(target))
                        "clear_default" -> vm.clearDefaultAppFor(target.extension)
                        "properties" -> vm.showProperties(target)
                    }
                }
            )
        }

        pendingConfirm?.let { req ->
            TransferConfirmDialog(
                request = req,
                onUpdate = { vm.updatePendingConfirm(it) },
                onConfirm = { vm.executeConfirmedTransfer() },
                onDismiss = { vm.dismissPendingConfirm() }
            )
        }

        if (transferProgress.isActive && !transferProgress.isMinimized) {
            TransferProgressDialog(
                progress = transferProgress,
                onMinimize = { vm.minimizeTransfer() },
                onCancel = { vm.cancelTransfer() }
            )
        }

        folderSizeState?.let { st ->
            FolderSizeDialog(state = st, onDismiss = { vm.dismissFolderSize() })
        }

        propertiesState?.let { st ->
            PropertiesDialog(state = st, onDismiss = { vm.dismissProperties() })
        }

        renameTarget?.let { target ->
            TextInputDialog(
                title = "Rename",
                initialValue = target.name,
                confirmLabel = "Rename",
                onConfirm = { vm.renameItem(target, it); renameTarget = null },
                onDismiss = { renameTarget = null }
            )
        }

        deleteTarget?.let { items ->
            DeleteConfirmDialog(
                items = items,
                onConfirm = { perm -> vm.deleteItems(items, perm); deleteTarget = null },
                onDismiss = { deleteTarget = null }
            )
        }

        batchRenameTarget?.let { items ->
            BatchRenameDialog(
                items = items,
                onConfirm = { p, s, start, pad -> vm.batchRename(items, p, s, start, pad); batchRenameTarget = null },
                onDismiss = { batchRenameTarget = null }
            )
        }

        zipTarget?.let { items ->
            val defaultName = if (items.size == 1) "${items.first().name.substringBeforeLast('.')}.zip" else "archive.zip"
            TextInputDialog(
                title = "Compress to ZIP",
                initialValue = defaultName,
                confirmLabel = "Compress",
                onConfirm = { vm.compressItemsToZip(items, it); zipTarget = null },
                onDismiss = { zipTarget = null }
            )
        }

        if (showNewFolder) {
            TextInputDialog(
                title = "New Folder",
                hint = "Folder name",
                confirmLabel = "Create",
                onConfirm = { vm.createFolder(activePaneId, it); showNewFolder = false },
                onDismiss = { showNewFolder = false }
            )
        }

        if (showNewFile) {
            TextInputDialog(
                title = "New File",
                hint = "notes.txt",
                confirmLabel = "Create",
                onConfirm = { vm.createFile(activePaneId, it); showNewFile = false },
                onDismiss = { showNewFile = false }
            )
        }

        if (showPatternDialog) {
            TextInputDialog(
                title = "Mark by Pattern",
                initialValue = "*.jpg",
                hint = "*.jpg, *.pdf, report*",
                confirmLabel = "Mark",
                onConfirm = { vm.markByPattern(activePaneId, it); showPatternDialog = false },
                onDismiss = { showPatternDialog = false }
            )
        }

        if (showMoreMenu) {
            MoreMenuDialog(
                onAction = { showMoreMenu = false; runActionId(it) },
                onDismiss = { showMoreMenu = false }
            )
        }

        if (showBarConfig) {
            ButtonBarConfigDialog(
                currentIds = settings.centerBarIds,
                onSave = { vm.saveCenterBarIds(it); showBarConfig = false },
                onDismiss = { showBarConfig = false }
            )
        }

        if (showQuickSettings) {
            QuickSettingsOverlay(
                settings = settings,
                onToggleHidden = { h -> scope.launch { vm.prefs.updateShowHidden(h); vm.refreshBothPanes() } },
                onToggleClipboard = { c -> scope.launch { vm.prefs.updateShowClipboard(c) } },
                onCycleTheme = {
                    val modes = AppThemeMode.entries.map { it.name }
                    val next = modes[(modes.indexOf(settings.themeMode) + 1) % modes.size]
                    scope.launch { vm.prefs.updateTheme(next) }
                },
                onToggleLanguage = {
                    val next = if (settings.languageCode == "ar") "en" else "ar"
                    scope.launch { vm.prefs.updateLanguage(next) }
                },
                onOpenSettings = { vm.pushOverlay(ActiveOverlay.SettingsScreen) },
                onDismiss = { showQuickSettings = false }
            )
        }

        safHint?.let { path ->
            AlertDialog(
                onDismissRequest = { vm.dismissSafHint() },
                title = { Text("Restricted Android Folder") },
                text = { Text("Android restricts direct access to $path. Open Storage Permissions to grant access via SAF where supported by your OS version.") },
                confirmButton = {
                    Button(onClick = { vm.dismissSafHint(); vm.pushOverlay(ActiveOverlay.StoragePermissions) }) { Text("Open Guide") }
                },
                dismissButton = { TextButton(onClick = { vm.dismissSafHint() }) { Text("Close") } }
            )
        }
    }
}

@Composable
private fun AppLockGate(onUnlock: (String) -> Boolean) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(12.dp))
            Text("EX File Explorer Locked", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter(Char::isDigit).take(8); error = false },
                label = { Text("Enter PIN") },
                visualTransformation = PasswordVisualTransformation(),
                isError = error,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (error) Text("Incorrect PIN", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = { if (!onUnlock(pin)) error = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Unlock") }
        }
    }
}
