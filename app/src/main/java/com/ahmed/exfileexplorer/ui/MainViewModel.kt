package com.ahmed.exfileexplorer.ui

import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ahmed.exfileexplorer.MainActivity
import com.ahmed.exfileexplorer.TwinTreeApp
import com.ahmed.exfileexplorer.data.db.FavoriteEntity
import com.ahmed.exfileexplorer.data.db.KeystoreCrypto
import com.ahmed.exfileexplorer.data.db.ServerEntity
import com.ahmed.exfileexplorer.data.db.SyncProfileEntity
import com.ahmed.exfileexplorer.data.db.TrashEntity
import com.ahmed.exfileexplorer.data.fs.Archive7zRarProvider
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.fs.FtpClientEngine
import com.ahmed.exfileexplorer.data.fs.LocalFileProvider
import com.ahmed.exfileexplorer.data.fs.MediaStoreProvider
import com.ahmed.exfileexplorer.data.fs.SftpClient
import com.ahmed.exfileexplorer.data.fs.SmbClientEngine
import com.ahmed.exfileexplorer.data.fs.ZipArchiveProvider
import com.ahmed.exfileexplorer.data.model.ActiveOverlay
import com.ahmed.exfileexplorer.data.model.AppSettings
import com.ahmed.exfileexplorer.data.model.CenterAction
import com.ahmed.exfileexplorer.data.model.ClipboardMode
import com.ahmed.exfileexplorer.data.model.ClipboardState
import com.ahmed.exfileexplorer.data.model.ConflictPolicy
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.FilePropertiesState
import com.ahmed.exfileexplorer.data.model.FolderSizeState
import com.ahmed.exfileexplorer.data.model.PaneHistoryEntry
import com.ahmed.exfileexplorer.data.model.PaneId
import com.ahmed.exfileexplorer.data.model.PaneState
import com.ahmed.exfileexplorer.data.model.PendingTransferConfirm
import com.ahmed.exfileexplorer.data.model.RootEntryType
import com.ahmed.exfileexplorer.data.model.SortConfig
import com.ahmed.exfileexplorer.data.model.SortField
import com.ahmed.exfileexplorer.data.model.SourceType
import com.ahmed.exfileexplorer.data.model.TransferProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TwinTreeApp
    private val dao = app.database.dao()
    val prefs = app.prefs

    val settings: StateFlow<AppSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val favorites: StateFlow<List<FavoriteEntity>> = dao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val servers: StateFlow<List<ServerEntity>> = dao.observeServers()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trashItems: StateFlow<List<TrashEntity>> = dao.observeTrash()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val syncProfiles: StateFlow<List<SyncProfileEntity>> = dao.observeSyncProfiles()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val vaultVerifier: StateFlow<String?> = prefs.vaultVerifierFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val appLockPin: StateFlow<String?> = prefs.appLockPinFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _leftPane = MutableStateFlow(PaneState(id = PaneId.LEFT))
    val leftPane: StateFlow<PaneState> = _leftPane.asStateFlow()

    private val _rightPane = MutableStateFlow(PaneState(id = PaneId.RIGHT))
    val rightPane: StateFlow<PaneState> = _rightPane.asStateFlow()

    private val _activePaneId = MutableStateFlow(PaneId.LEFT)
    val activePaneId: StateFlow<PaneId> = _activePaneId.asStateFlow()

    private val _clipboard = MutableStateFlow(ClipboardState())
    val clipboard: StateFlow<ClipboardState> = _clipboard.asStateFlow()

    private val _transferProgress = MutableStateFlow(TransferProgress())
    val transferProgress: StateFlow<TransferProgress> = _transferProgress.asStateFlow()

    private val _pendingConfirm = MutableStateFlow<PendingTransferConfirm?>(null)
    val pendingConfirm: StateFlow<PendingTransferConfirm?> = _pendingConfirm.asStateFlow()

    private val _folderSizeState = MutableStateFlow<FolderSizeState?>(null)
    val folderSizeState: StateFlow<FolderSizeState?> = _folderSizeState.asStateFlow()

    private val _propertiesState = MutableStateFlow<FilePropertiesState?>(null)
    val propertiesState: StateFlow<FilePropertiesState?> = _propertiesState.asStateFlow()

    private val _overlayStack = MutableStateFlow<List<ActiveOverlay>>(emptyList())
    val overlayStack: StateFlow<List<ActiveOverlay>> = _overlayStack.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _safPermissionHint = MutableStateFlow<String?>(null)
    val safPermissionHint: StateFlow<String?> = _safPermissionHint.asStateFlow()

    private var activeTransferJob: Job? = null
    private var folderSizeJob: Job? = null
    private var leftLoadJob: Job? = null
    private var rightLoadJob: Job? = null
    private var lastSavedLeft: String? = null
    private var lastSavedRight: String? = null

    private fun launchPaneJob(id: PaneId, block: suspend () -> Unit) {
        if (id == PaneId.LEFT) {
            leftLoadJob?.cancel()
            leftLoadJob = viewModelScope.launch { block() }
        } else {
            rightLoadJob?.cancel()
            rightLoadJob = viewModelScope.launch { block() }
        }
    }

    init {
        viewModelScope.launch {
            // Check app lock state on launch
            val s = prefs.settingsFlow.first()
            val pin = prefs.appLockPinFlow.first()
            if (s.appLockEnabled && !pin.isNullOrEmpty()) {
                _isAppLocked.value = true
            }
            val savedLeft = prefs.leftPathFlow.first()
            val savedRight = prefs.rightPathFlow.first()
            lastSavedLeft = savedLeft
            lastSavedRight = savedRight

            val defaultDir = LocalFileProvider.getPrimaryStorageDir(app).absolutePath
            if (!savedLeft.isNullOrBlank() && savedLeft != PaneState.ROOT_LIST_PATH && File(savedLeft).exists()) {
                navigatePane(PaneId.LEFT, savedLeft, SourceType.LOCAL, pushHistory = false)
            } else {
                loadRootList(PaneId.LEFT)
            }
            if (!savedRight.isNullOrBlank() && savedRight != PaneState.ROOT_LIST_PATH && File(savedRight).exists()) {
                navigatePane(PaneId.RIGHT, savedRight, SourceType.LOCAL, pushHistory = false)
            } else {
                navigatePane(PaneId.RIGHT, defaultDir, SourceType.LOCAL, pushHistory = false)
            }
        }
        // Keep root list reactive ONLY when visible root inputs actually change
        viewModelScope.launch {
            favorites.dropFirstSafe().collect { refreshIfRoot(PaneId.LEFT); refreshIfRoot(PaneId.RIGHT) }
        }
        viewModelScope.launch {
            trashItems.dropFirstSafe().collect { refreshIfRoot(PaneId.LEFT); refreshIfRoot(PaneId.RIGHT) }
        }
        viewModelScope.launch {
            settings.map { it.hiddenRootIds }.distinctUntilChanged().dropFirstSafe().collect {
                refreshIfRoot(PaneId.LEFT)
                refreshIfRoot(PaneId.RIGHT)
            }
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.dropFirstSafe(): kotlinx.coroutines.flow.Flow<T> {
        var skipped = false
        return kotlinx.coroutines.flow.flow {
            collect { value ->
                if (!skipped) {
                    skipped = true
                } else {
                    emit(value)
                }
            }
        }
    }

    fun consumeToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }
    fun dismissSafHint() { _safPermissionHint.value = null }

    fun unlockApp(pin: String): Boolean {
        val stored = appLockPin.value ?: return true
        val ok = KeystoreCrypto.verifyPassword(pin, stored)
        if (ok) _isAppLocked.value = false
        return ok
    }

    fun paneFlow(id: PaneId): StateFlow<PaneState> = if (id == PaneId.LEFT) _leftPane else _rightPane
    fun activePane(): PaneState = if (_activePaneId.value == PaneId.LEFT) _leftPane.value else _rightPane.value
    fun inactivePane(): PaneState = if (_activePaneId.value == PaneId.LEFT) _rightPane.value else _leftPane.value
    fun inactivePaneId(): PaneId = if (_activePaneId.value == PaneId.LEFT) PaneId.RIGHT else PaneId.LEFT

    private fun updatePane(id: PaneId, transform: (PaneState) -> PaneState) {
        if (id == PaneId.LEFT) _leftPane.update(transform) else _rightPane.update(transform)
    }

    private fun refreshIfRoot(id: PaneId) {
        val p = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        if (p.sourceType == SourceType.ROOT_LIST) {
            loadRootList(id)
        }
    }

    fun setActivePane(id: PaneId) {
        _activePaneId.value = id
    }

    fun switchPane() {
        _activePaneId.value = if (_activePaneId.value == PaneId.LEFT) PaneId.RIGHT else PaneId.LEFT
    }

    fun mirrorSameFolder() {
        val src = activePane()
        val dstId = inactivePaneId()
        if (src.sourceType == SourceType.LOCAL) {
            navigatePane(dstId, src.currentPath, SourceType.LOCAL)
            showToast("Target pane set to ${src.currentTitle}")
        } else if (src.sourceType == SourceType.ROOT_LIST) {
            loadRootList(dstId)
        } else if (src.sourceType == SourceType.ZIP && src.archiveContainerPath != null) {
            openZipInPane(dstId, src.archiveContainerPath, src.currentPath.substringAfter("::", ""))
        }
    }

    fun loadRootList(id: PaneId) {
        launchPaneJob(id) {
            val s = settings.value
            val favs = favorites.value
            val trashCnt = trashItems.value.size
            val srvCnt = servers.value.size
            val items = withContext(Dispatchers.IO) {
                LocalFileProvider.buildRootList(
                    context = app,
                    hiddenRootIds = s.hiddenRootIds,
                    favorites = favs,
                    trashCount = trashCnt,
                    serverCount = srvCnt
                )
            }
            updatePane(id) {
                it.copy(
                    currentPath = PaneState.ROOT_LIST_PATH,
                    currentTitle = "Locations",
                    sourceType = SourceType.ROOT_LIST,
                    archiveContainerPath = null,
                    items = items,
                    checkedPaths = emptySet(),
                    expandedPaths = emptySet(),
                    isLoading = false,
                    errorMessage = null
                )
            }
            persistPanePaths()
        }
    }

    fun navigatePane(
        id: PaneId,
        path: String,
        sourceType: SourceType = SourceType.LOCAL,
        pushHistory: Boolean = true,
        customTitle: String? = null
    ) {
        val current = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        val newHistory = if (pushHistory && current.currentPath != path) {
            (current.backStack + PaneHistoryEntry(
                path = current.currentPath,
                sourceType = current.sourceType,
                title = current.currentTitle,
                archiveContainerPath = current.archiveContainerPath
            )).takeLast(30)
        } else current.backStack

        if (sourceType == SourceType.ROOT_LIST || path == PaneState.ROOT_LIST_PATH) {
            loadRootList(id)
            if (pushHistory) updatePane(id) { it.copy(backStack = newHistory, forwardStack = emptyList()) }
            return
        }

        if (sourceType == SourceType.MEDIA_COLLECTION) {
            viewModelScope.launch {
                updatePane(id) { it.copy(isLoading = true, backStack = newHistory, forwardStack = emptyList()) }
                val items = withContext(Dispatchers.IO) {
                    MediaStoreProvider.queryCollection(app, path, emptySet())
                }
                val title = customTitle ?: when (path) {
                    "__COLLECTION_PHOTOS__" -> "Photos"
                    "__COLLECTION_VIDEOS__" -> "Videos"
                    "__COLLECTION_MUSIC__" -> "Music"
                    "__COLLECTION_DOCUMENTS__" -> "Documents"
                    "__COLLECTION_DOWNLOADS__" -> "Downloads"
                    else -> "Recent files"
                }
                updatePane(id) {
                    it.copy(
                        currentPath = path,
                        currentTitle = title,
                        sourceType = SourceType.MEDIA_COLLECTION,
                        archiveContainerPath = null,
                        items = items,
                        checkedPaths = emptySet(),
                        isLoading = false,
                        errorMessage = null
                    )
                }
            }
            return
        }

        if (LocalFileProvider.isAndroidRestrictedDir(path) && !File(path).canRead()) {
            _safPermissionHint.value = path
        }

        launchPaneJob(id) {
            val dir = File(path)
            val s = settings.value
            val (items, canRead) = withContext(Dispatchers.IO) {
                val list = LocalFileProvider.loadTree(
                    context = app,
                    rootPath = path,
                    expandedPaths = emptySet(),
                    sortConfig = current.sortConfig,
                    showHidden = s.showHiddenFiles,
                    filter = current.searchFilter,
                    checkedPaths = emptySet(),
                    clearedDefaults = s.defaultAppsCleared
                )
                list to (dir.exists() && dir.canRead())
            }
            val title = customTitle ?: dir.name.ifBlank { "/" }
            updatePane(id) {
                it.copy(
                    currentPath = path,
                    currentTitle = title,
                    sourceType = SourceType.LOCAL,
                    archiveContainerPath = null,
                    items = items,
                    expandedPaths = emptySet(),
                    checkedPaths = emptySet(),
                    selectedRowPath = items.firstOrNull()?.path,
                    isLoading = false,
                    errorMessage = if (!canRead) "Cannot read this folder. Grant storage access or select it via SAF." else null,
                    backStack = newHistory,
                    forwardStack = if (pushHistory) emptyList() else it.forwardStack
                )
            }
            persistPanePaths()
        }
    }

    private val remoteSessionPasswords = mutableMapOf<Long, String>()
    private val pendingRemoteEdits = mutableMapOf<String, Triple<ServerEntity, String, SourceType>>()

    fun openServerInPane(id: PaneId, server: ServerEntity, passwordOverride: String? = null, remotePath: String? = null) {
        if (passwordOverride != null) remoteSessionPasswords[server.id] = passwordOverride
        val srcType = when (server.protocol) {
            "SFTP" -> SourceType.SFTP
            "FTP", "FTPS" -> SourceType.FTP
            "SMB" -> SourceType.SMB
            else -> return showToast("Configure OAuth keys in Cloud Settings first.")
        }
        val targetPath = remotePath ?: server.startDirectory.ifBlank { if (srcType == SourceType.SMB) "Public" else "/" }
        val current = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        val newHistory = (current.backStack + PaneHistoryEntry(current.currentPath, current.sourceType, current.currentTitle, current.archiveContainerPath)).takeLast(30)
        viewModelScope.launch {
            updatePane(id) { it.copy(isLoading = true, errorMessage = null, activeServerId = server.id, sourceType = srcType) }
            val pw = remoteSessionPasswords[server.id]
            val result = when (srcType) {
                SourceType.SFTP -> SftpClient.listDirectory(server, targetPath, current.sortConfig, emptySet(), pw)
                SourceType.FTP -> FtpClientEngine.listDirectory(server, targetPath, current.sortConfig, emptySet(), pw)
                SourceType.SMB -> SmbClientEngine.listDirectory(server, targetPath, current.sortConfig, emptySet(), pw)
                else -> Result.success(emptyList())
            }
            result.onSuccess { items ->
                updatePane(id) {
                    it.copy(
                        currentPath = targetPath,
                        currentTitle = "${server.name}: ${targetPath.substringAfterLast('/').ifBlank { "/" }}",
                        sourceType = srcType,
                        activeServerId = server.id,
                        items = items,
                        checkedPaths = emptySet(),
                        isLoading = false,
                        errorMessage = null,
                        backStack = newHistory,
                        forwardStack = emptyList()
                    )
                }
            }.onFailure { err ->
                updatePane(id) {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Connection failed")
                }
                showToast("Connect failed: ${err.message}")
            }
        }
    }

    fun openZipInPane(id: PaneId, archivePath: String, innerPrefix: String = "") {
        val current = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        val newHistory = current.backStack + PaneHistoryEntry(
            path = current.currentPath,
            sourceType = current.sourceType,
            title = current.currentTitle,
            archiveContainerPath = current.archiveContainerPath
        )
        viewModelScope.launch {
            updatePane(id) { it.copy(isLoading = true) }
            val ext = File(archivePath).extension.lowercase()
            val entriesResult = withContext(Dispatchers.IO) {
                when (ext) {
                    "7z" -> Archive7zRarProvider.list7zEntries(archivePath, innerPrefix, current.sortConfig, emptySet())
                    "rar" -> Archive7zRarProvider.listRarEntries(archivePath, innerPrefix, current.sortConfig, emptySet())
                    else -> Result.success(ZipArchiveProvider.listZipEntries(archivePath, innerPrefix, current.sortConfig, emptySet()))
                }
            }
            entriesResult.onSuccess { entries ->
                val displayTitle = File(archivePath).name + if (innerPrefix.isNotBlank()) " / ${innerPrefix.trimEnd('/')}" else ""
                updatePane(id) {
                    it.copy(
                        currentPath = "$archivePath::$innerPrefix",
                        currentTitle = displayTitle,
                        sourceType = SourceType.ZIP,
                        archiveContainerPath = archivePath,
                        items = entries,
                        checkedPaths = emptySet(),
                        isLoading = false,
                        errorMessage = null,
                        backStack = newHistory.takeLast(30),
                        forwardStack = emptyList()
                    )
                }
            }.onFailure { err ->
                updatePane(id) { it.copy(isLoading = false) }
                showToast("Archive error: ${err.message}")
            }
        }
    }

    fun refreshPane(id: PaneId) {
        val p = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        when (p.sourceType) {
            SourceType.ROOT_LIST -> loadRootList(id)
            SourceType.SFTP, SourceType.FTP, SourceType.SMB -> {
                val srv = servers.value.find { it.id == p.activeServerId } ?: return loadRootList(id)
                openServerInPane(id, srv, remotePath = p.currentPath)
            }
            SourceType.ZIP -> {
                val archive = p.archiveContainerPath ?: return loadRootList(id)
                val prefix = p.currentPath.substringAfter("::", "")
                viewModelScope.launch {
                    val entries = withContext(Dispatchers.IO) {
                        ZipArchiveProvider.listZipEntries(archive, prefix, p.sortConfig, p.checkedPaths)
                    }
                    updatePane(id) { it.copy(items = entries, isLoading = false) }
                }
            }
            SourceType.MEDIA_COLLECTION -> {
                viewModelScope.launch {
                    val items = withContext(Dispatchers.IO) {
                        MediaStoreProvider.queryCollection(app, p.currentPath, p.checkedPaths)
                    }
                    updatePane(id) { it.copy(items = items, isLoading = false) }
                }
            }
            else -> {
                launchPaneJob(id) {
                    val s = settings.value
                    val items = withContext(Dispatchers.IO) {
                        LocalFileProvider.loadTree(
                            context = app,
                            rootPath = p.currentPath,
                            expandedPaths = p.expandedPaths,
                            sortConfig = p.sortConfig,
                            showHidden = s.showHiddenFiles,
                            filter = p.searchFilter,
                            checkedPaths = p.checkedPaths,
                            clearedDefaults = s.defaultAppsCleared
                        )
                    }
                    updatePane(id) { it.copy(items = items, isLoading = false) }
                }
            }
        }
    }

    fun refreshBothPanes() {
        refreshPane(PaneId.LEFT)
        refreshPane(PaneId.RIGHT)
    }

    fun navigateUp(id: PaneId): Boolean {
        val p = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        when (p.sourceType) {
            SourceType.ROOT_LIST -> return false
            SourceType.SFTP, SourceType.FTP, SourceType.SMB -> {
                val srv = servers.value.find { it.id == p.activeServerId } ?: run { loadRootList(id); return true }
                val clean = p.currentPath.trimEnd('/')
                if (clean.isEmpty() || clean == "/" || (p.sourceType == SourceType.SMB && !clean.contains('/'))) {
                    loadRootList(id)
                } else {
                    val parent = clean.substringBeforeLast('/', if (p.sourceType == SourceType.SMB) "" else "/")
                        .ifBlank { if (p.sourceType == SourceType.SMB) srv.startDirectory else "/" }
                    openServerInPane(id, srv, remotePath = parent)
                }
                return true
            }
            SourceType.MEDIA_COLLECTION -> {
                loadRootList(id)
                return true
            }
            SourceType.ZIP -> {
                val archive = p.archiveContainerPath ?: return false
                val prefix = p.currentPath.substringAfter("::", "").trimEnd('/')
                if (prefix.isEmpty()) {
                    val parentDir = File(archive).parent ?: PaneState.ROOT_LIST_PATH
                    navigatePane(id, parentDir, SourceType.LOCAL)
                } else {
                    val parentPrefix = prefix.substringBeforeLast('/', "")
                    openZipInPane(id, archive, parentPrefix)
                }
                return true
            }
            else -> {
                val dir = File(p.currentPath)
                val parent = dir.parentFile
                val primaryRoot = LocalFileProvider.getPrimaryStorageDir(app)
                if (parent == null || (p.currentPath == primaryRoot.absolutePath && !LocalFileProvider.hasAllFilesAccess())) {
                    loadRootList(id)
                } else if (p.currentPath == "/") {
                    loadRootList(id)
                } else {
                    navigatePane(id, parent.absolutePath, SourceType.LOCAL)
                }
                return true
            }
        }
    }

    fun navigateBack(id: PaneId): Boolean {
        val p = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        val prev = p.backStack.lastOrNull() ?: return navigateUp(id)
        val newBack = p.backStack.dropLast(1)
        val newFwd = (p.forwardStack + PaneHistoryEntry(p.currentPath, p.sourceType, p.currentTitle, p.archiveContainerPath)).takeLast(30)
        updatePane(id) { it.copy(backStack = newBack, forwardStack = newFwd) }
        if (prev.sourceType == SourceType.ZIP && prev.archiveContainerPath != null) {
            openZipInPane(id, prev.archiveContainerPath, prev.path.substringAfter("::", ""))
        } else {
            navigatePane(id, prev.path, prev.sourceType, pushHistory = false, customTitle = prev.title)
        }
        return true
    }

    fun navigateForward(id: PaneId) {
        val p = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        val next = p.forwardStack.lastOrNull() ?: return
        val newFwd = p.forwardStack.dropLast(1)
        updatePane(id) { it.copy(forwardStack = newFwd) }
        if (next.sourceType == SourceType.ZIP && next.archiveContainerPath != null) {
            openZipInPane(id, next.archiveContainerPath, next.path.substringAfter("::", ""))
        } else {
            navigatePane(id, next.path, next.sourceType, pushHistory = true, customTitle = next.title)
        }
    }

    /**
     * Core tree interaction: expand/collapse a folder in place without leaving the current pane!
     */
    fun toggleFolderExpanded(id: PaneId, item: FileItem) {
        if (!item.isDirectory || item.sourceType != SourceType.LOCAL) return
        val p = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        val nextExpanded = if (item.path in p.expandedPaths) {
            p.expandedPaths - item.path
        } else {
            p.expandedPaths + item.path
        }
        updatePane(id) { it.copy(expandedPaths = nextExpanded, selectedRowPath = item.path) }
        refreshPane(id)
    }

    /**
     * Core selection model: edge checkboxes always active; checking a parent folder marks/unmarks its visible children.
     */
    fun toggleItemChecked(id: PaneId, item: FileItem) {
        val p = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
        val nextChecked = p.checkedPaths.toMutableSet()
        val adding = item.path !in nextChecked
        if (adding) nextChecked.add(item.path) else nextChecked.remove(item.path)

        // Cascade to visible children inside the expanded tree
        if (item.isDirectory && item.sourceType == SourceType.LOCAL) {
            val prefix = item.path.trimEnd('/') + "/"
            p.items.filter { it.path.startsWith(prefix) }.forEach { child ->
                if (adding) nextChecked.add(child.path) else nextChecked.remove(child.path)
            }
        }
        updatePane(id) { state ->
            state.copy(
                checkedPaths = nextChecked,
                selectedRowPath = item.path,
                items = state.items.map { it.copy(isChecked = it.path in nextChecked) }
            )
        }
    }

    fun selectAll(id: PaneId) {
        updatePane(id) { state ->
            val paths = state.items.filter { it.sourceType != SourceType.ROOT_LIST }.map { it.path }.toSet()
            state.copy(checkedPaths = paths, items = state.items.map { it.copy(isChecked = it.path in paths) })
        }
    }

    fun unmarkAll(id: PaneId) {
        updatePane(id) { state ->
            state.copy(checkedPaths = emptySet(), items = state.items.map { it.copy(isChecked = false) })
        }
    }

    fun invertSelection(id: PaneId) {
        updatePane(id) { state ->
            val eligible = state.items.filter { it.sourceType != SourceType.ROOT_LIST }.map { it.path }.toSet()
            val inverted = eligible - state.checkedPaths
            state.copy(checkedPaths = inverted, items = state.items.map { it.copy(isChecked = it.path in inverted) })
        }
    }

    fun markByPattern(id: PaneId, pattern: String) {
        updatePane(id) { state ->
            val matched = state.items.filter {
                it.sourceType != SourceType.ROOT_LIST && FormatUtils.matchesWildcard(it.name, pattern)
            }.map { it.path }.toSet()
            state.copy(checkedPaths = matched, items = state.items.map { it.copy(isChecked = it.path in matched) })
        }
        showToast("Marked matching '$pattern'")
    }

    fun markNewerThan(id: PaneId, hoursAgo: Int) {
        val threshold = System.currentTimeMillis() - (hoursAgo * 3600_000L)
        updatePane(id) { state ->
            val matched = state.items.filter {
                it.sourceType != SourceType.ROOT_LIST && it.lastModified >= threshold
            }.map { it.path }.toSet()
            state.copy(checkedPaths = matched, items = state.items.map { it.copy(isChecked = it.path in matched) })
        }
    }

    fun markLargerThan(id: PaneId, minBytes: Long) {
        updatePane(id) { state ->
            val matched = state.items.filter {
                it.sourceType != SourceType.ROOT_LIST && !it.isDirectory && it.size >= minBytes
            }.map { it.path }.toSet()
            state.copy(checkedPaths = matched, items = state.items.map { it.copy(isChecked = it.path in matched) })
        }
    }

    fun updateSort(id: PaneId, field: SortField? = null, toggleAsc: Boolean = false, toggleFoldersFirst: Boolean = false) {
        updatePane(id) { p ->
            val cur = p.sortConfig
            val next = SortConfig(
                field = field ?: cur.field,
                ascending = if (toggleAsc) !cur.ascending else if (field != null && field == cur.field) !cur.ascending else cur.ascending,
                foldersFirst = if (toggleFoldersFirst) !cur.foldersFirst else cur.foldersFirst
            )
            p.copy(sortConfig = next)
        }
        refreshPane(id)
    }

    fun setFilter(id: PaneId, query: String) {
        updatePane(id) { it.copy(searchFilter = query) }
        refreshPane(id)
    }

    fun onItemTap(id: PaneId, item: FileItem) {
        setActivePane(id)
        updatePane(id) { it.copy(selectedRowPath = item.path) }

        if (item.sourceType == SourceType.ROOT_LIST) {
            when (item.rootEntryType) {
                RootEntryType.INTERNAL -> navigatePane(id, item.path, SourceType.LOCAL)
                RootEntryType.SDCARD -> {
                    if (item.path == "__SAF_SD__") pushOverlay(ActiveOverlay.StoragePermissions)
                    else navigatePane(id, item.path, SourceType.LOCAL)
                }
                RootEntryType.USB -> {
                    if (item.path == "__SAF_USB__") pushOverlay(ActiveOverlay.StoragePermissions)
                    else navigatePane(id, item.path, SourceType.LOCAL)
                }
                RootEntryType.ROOT -> navigatePane(id, "/", SourceType.LOCAL, customTitle = "Root /")
                RootEntryType.RECENT -> navigatePane(id, "__COLLECTION_RECENT__", SourceType.MEDIA_COLLECTION, customTitle = "Recent files")
                RootEntryType.PHOTOS -> {
                    viewModelScope.launch {
                        val photos = withContext(Dispatchers.IO) {
                            MediaStoreProvider.queryCollection(app, "__COLLECTION_PHOTOS__", emptySet())
                        }
                        pushOverlay(ActiveOverlay.GalleryGrid("Photos", photos))
                    }
                }
                RootEntryType.VIDEOS -> navigatePane(id, "__COLLECTION_VIDEOS__", SourceType.MEDIA_COLLECTION, customTitle = "Videos")
                RootEntryType.MUSIC -> navigatePane(id, "__COLLECTION_MUSIC__", SourceType.MEDIA_COLLECTION, customTitle = "Music")
                RootEntryType.DOCUMENTS -> navigatePane(id, "__COLLECTION_DOCUMENTS__", SourceType.MEDIA_COLLECTION, customTitle = "Documents")
                RootEntryType.DOWNLOADS -> navigatePane(id, "__COLLECTION_DOWNLOADS__", SourceType.MEDIA_COLLECTION, customTitle = "Downloads")
                RootEntryType.LAN -> pushOverlay(ActiveOverlay.ServerManager("lan"))
                RootEntryType.FTP -> pushOverlay(ActiveOverlay.ServerManager("ftp"))
                RootEntryType.CLOUD -> pushOverlay(ActiveOverlay.ServerManager("cloud"))
                RootEntryType.SFTP -> pushOverlay(ActiveOverlay.ServerManager("sftp"))
                RootEntryType.DLNA -> pushOverlay(ActiveOverlay.ServerManager("dlna"))
                RootEntryType.APPS -> pushOverlay(ActiveOverlay.AppManager)
                RootEntryType.WIFI -> {
                    val dir = inactivePane().takeIf { it.sourceType == SourceType.LOCAL }?.currentPath
                        ?: LocalFileProvider.getPrimaryStorageDir(app).absolutePath
                    pushOverlay(ActiveOverlay.WifiShare(dir))
                }
                RootEntryType.VAULT -> {
                    val exportDir = activePane().takeIf { it.sourceType == SourceType.LOCAL }?.currentPath
                        ?: LocalFileProvider.getPrimaryStorageDir(app).absolutePath
                    pushOverlay(ActiveOverlay.VaultScreen(exportDir))
                }
                RootEntryType.SYNC -> pushOverlay(ActiveOverlay.SyncManager)
                RootEntryType.GIT -> {
                    val sampleRepo = File(LocalFileProvider.getPrimaryStorageDir(app), "Projects/twintree-notes")
                    val startRepo = if (sampleRepo.exists()) sampleRepo.absolutePath else LocalFileProvider.getPrimaryStorageDir(app).absolutePath
                    pushOverlay(ActiveOverlay.GitScreen(startRepo))
                }
                RootEntryType.TRASH -> pushOverlay(ActiveOverlay.RecycleBin)
                null -> {
                    // Favorite folder
                    if (File(item.path).exists()) {
                        navigatePane(id, item.path, SourceType.LOCAL, customTitle = item.name)
                    } else {
                        showToast("Folder not found: ${item.path}")
                    }
                }
            }
            return
        }

        if (item.sourceType == SourceType.ZIP) {
            val archive = item.archiveContainerPath ?: return
            if (item.isDirectory) {
                openZipInPane(id, archive, item.archiveEntryPath.orEmpty())
            } else {
                viewModelScope.launch {
                    val extracted = withContext(Dispatchers.IO) {
                        ZipArchiveProvider.extractSingleToTemp(archive, item.archiveEntryPath.orEmpty(), File(app.cacheDir, "zip_preview"))
                    }
                    if (extracted != null) {
                        openFileInBuiltInViewer(
                            FileItem(
                                id = extracted.absolutePath,
                                name = extracted.name,
                                path = extracted.absolutePath,
                                isDirectory = false,
                                size = extracted.length(),
                                lastModified = extracted.lastModified(),
                                mimeType = FormatUtils.guessMimeType(extracted.name)
                            )
                        )
                    }
                }
            }
            return
        }

        if (item.sourceType == SourceType.SFTP || item.sourceType == SourceType.FTP || item.sourceType == SourceType.SMB) {
            val pane = if (id == PaneId.LEFT) _leftPane.value else _rightPane.value
            val srv = servers.value.find { it.id == pane.activeServerId } ?: return
            if (item.isDirectory) {
                openServerInPane(id, srv, remotePath = item.path)
            } else {
                // Download remote file to temp cache to preview/edit, and upload back on save for SFTP!
                viewModelScope.launch {
                    val tmp = File(app.cacheDir, "remote_preview/${item.name}")
                    val res = when (item.sourceType) {
                        SourceType.SFTP -> SftpClient.downloadFile(srv, item.path, tmp, resume = false)
                        SourceType.FTP -> FtpClientEngine.downloadFile(srv, item.path, tmp, resume = false)
                        SourceType.SMB -> SmbClientEngine.downloadFile(srv, item.path, tmp)
                        else -> Result.failure(IllegalStateException())
                    }
                    res.onSuccess {
                        if (item.isText && item.sourceType == SourceType.SFTP) {
                            pendingRemoteEdits[tmp.absolutePath] = Triple(srv, item.path, item.sourceType)
                        }
                        openFileInBuiltInViewer(
                            item.copy(path = tmp.absolutePath, id = tmp.absolutePath, sourceType = SourceType.LOCAL)
                        )
                    }.onFailure { showToast("Download failed: ${it.message}") }
                }
            }
            return
        }

        if (item.isDirectory) {
            navigatePane(id, item.path, SourceType.LOCAL)
            return
        }

        if (item.isZip || item.extension in setOf("7z", "rar")) {
            openZipInPane(id, item.path, "")
            return
        }

        openFileInBuiltInViewer(item)
    }

    fun handleSavedLocalOrRemoteFile(file: File) {
        val remote = pendingRemoteEdits[file.absolutePath] ?: return
        val (srv, remotePath, srcType) = remote
        viewModelScope.launch {
            val res = when (srcType) {
                SourceType.SFTP -> SftpClient.uploadFile(srv, file, remotePath, resume = false)
                else -> Result.success(Unit)
            }
            res.onSuccess { showToast("Uploaded changes to ${srv.name}") }
                .onFailure { showToast("Upload failed: ${it.message}") }
        }
    }

    fun openFileInBuiltInViewer(item: FileItem) {
        val paneItems = activePane().items
        when {
            item.isImage -> {
                val images = paneItems.filter { it.isImage }.ifEmpty { listOf(item) }
                val idx = images.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                pushOverlay(ActiveOverlay.ImageViewer(images, idx))
            }
            item.isVideo -> pushOverlay(ActiveOverlay.VideoPlayer(item))
            item.isAudio -> {
                val tracks = paneItems.filter { it.isAudio }.ifEmpty { listOf(item) }
                val idx = tracks.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                pushOverlay(ActiveOverlay.AudioPlayer(tracks, idx))
            }
            item.isPdf -> pushOverlay(ActiveOverlay.PdfViewer(item))
            item.isHtml -> pushOverlay(ActiveOverlay.HtmlViewer(item))
            item.isSqlite -> pushOverlay(ActiveOverlay.SqliteViewer(item))
            item.isApk -> pushOverlay(ActiveOverlay.ApkViewer(item))
            item.isText -> pushOverlay(ActiveOverlay.TextEditor(item))
            else -> pushOverlay(ActiveOverlay.HexViewer(item))
        }
    }

    fun openWithSystemChooser(item: FileItem) {
        runCatching {
            val uri = if (item.uriString != null) Uri.parse(item.uriString) else FormatUtils.getFileProviderUri(app, File(item.path))
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(Intent.createChooser(intent, "Open ${item.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            showToast("No external app found for ${item.name}")
        }
    }

    fun shareItems(items: List<FileItem>) {
        if (items.isEmpty()) return
        runCatching {
            val uris = ArrayList<Uri>()
            items.filter { !it.isDirectory }.forEach { item ->
                val uri = if (item.uriString != null) Uri.parse(item.uriString) else FormatUtils.getFileProviderUri(app, File(item.path))
                uris.add(uri)
            }
            if (uris.isEmpty()) {
                showToast("Select one or more files to share")
                return
            }
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = items.first().mimeType.ifBlank { "*/*" }
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                }
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            app.startActivity(Intent.createChooser(intent, "Share ${uris.size} item(s)").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            showToast("Share failed: ${it.message}")
        }
    }

    // Overlays
    fun pushOverlay(overlay: ActiveOverlay) {
        _overlayStack.update { it + overlay }
    }

    fun popOverlay(): Boolean {
        val current = _overlayStack.value
        if (current.isEmpty()) return false
        _overlayStack.value = current.dropLast(1)
        return true
    }

    // Clipboard mode
    fun copyToClipboard(items: List<FileItem>) {
        if (items.isEmpty()) return
        _clipboard.value = ClipboardState(ClipboardMode.COPY, items)
        showToast("${items.size} item(s) copied to clipboard")
    }

    fun cutToClipboard(items: List<FileItem>) {
        if (items.isEmpty()) return
        _clipboard.value = ClipboardState(ClipboardMode.CUT, items)
        showToast("${items.size} item(s) ready to move")
    }

    fun clearClipboard() {
        _clipboard.value = ClipboardState()
    }

    fun pasteClipboardHere() {
        val clip = _clipboard.value
        if (!clip.isActive) return
        val destPane = activePane()
        if (destPane.sourceType != SourceType.LOCAL) {
            showToast("Open a local folder to paste files")
            return
        }
        _pendingConfirm.value = PendingTransferConfirm(
            items = clip.items,
            destinationPath = destPane.currentPath,
            destinationLabel = destPane.currentTitle,
            isMove = clip.mode == ClipboardMode.CUT,
            isFromClipboard = true
        )
    }

    // Pane-to-pane transfer confirmation & execution (Local, SFTP, FTP/FTPS, SMB2/3)
    fun requestTransfer(items: List<FileItem>, isMove: Boolean) {
        if (items.isEmpty()) {
            showToast("Mark files first")
            return
        }
        val dest = inactivePane()
        if (dest.sourceType !in setOf(SourceType.LOCAL, SourceType.SFTP, SourceType.FTP, SourceType.SMB)) {
            showToast("Select a local, SFTP, FTP, or SMB folder in the other pane first")
            return
        }
        _pendingConfirm.value = PendingTransferConfirm(
            items = items,
            destinationPath = dest.currentPath,
            destinationLabel = dest.currentTitle,
            isMove = isMove
        )
    }

    fun updatePendingConfirm(transform: (PendingTransferConfirm) -> PendingTransferConfirm) {
        _pendingConfirm.update { it?.let(transform) }
    }

    fun dismissPendingConfirm() { _pendingConfirm.value = null }

    fun executeConfirmedTransfer() {
        val req = _pendingConfirm.value ?: return
        _pendingConfirm.value = null
        val srcPane = activePane()
        val dstPane = if (req.isFromClipboard) activePane() else inactivePane()
        val isAnyRemote = req.items.any { it.sourceType in setOf(SourceType.SFTP, SourceType.FTP, SourceType.SMB) } ||
            dstPane.sourceType in setOf(SourceType.SFTP, SourceType.FTP, SourceType.SMB)

        if (isAnyRemote) {
            activeTransferJob?.cancel()
            activeTransferJob = viewModelScope.launch {
                val srcServer = servers.value.find { it.id == srcPane.activeServerId }
                val dstServer = servers.value.find { it.id == dstPane.activeServerId }
                val label = if (req.isMove) "Moving" else "Copying"
                _transferProgress.value = TransferProgress(isActive = true, operationLabel = label, totalFiles = req.items.size, totalBytes = req.items.sumOf { it.size }.coerceAtLeast(1L))
                var okCount = 0
                req.items.forEachIndexed { idx, item ->
                    if (_transferProgress.value.isCancelled) return@forEachIndexed
                    _transferProgress.update { it.copy(currentFile = item.name, processedFiles = idx + 1) }
                    val remoteDstPath = if (req.destinationPath.endsWith("/")) "${req.destinationPath}${item.name}" else "${req.destinationPath}/${item.name}"
                    val res: Result<Unit> = when {
                        // Local -> Remote
                        item.sourceType == SourceType.LOCAL && dstPane.sourceType == SourceType.SFTP && dstServer != null -> {
                            SftpClient.uploadFile(dstServer, File(item.path), remoteDstPath, resume = true, isCancelled = { _transferProgress.value.isCancelled }) { done, tot ->
                                _transferProgress.update { it.copy(processedBytes = done, totalBytes = tot) }
                            }
                        }
                        item.sourceType == SourceType.LOCAL && dstPane.sourceType == SourceType.FTP && dstServer != null -> {
                            FtpClientEngine.uploadFile(dstServer, File(item.path), remoteDstPath, resume = true) { done, tot ->
                                _transferProgress.update { it.copy(processedBytes = done, totalBytes = tot) }
                            }
                        }
                        item.sourceType == SourceType.LOCAL && dstPane.sourceType == SourceType.SMB && dstServer != null -> {
                            SmbClientEngine.uploadFile(dstServer, File(item.path), remoteDstPath)
                        }
                        // Remote -> Local
                        item.sourceType == SourceType.SFTP && dstPane.sourceType == SourceType.LOCAL && srcServer != null -> {
                            SftpClient.downloadFile(srcServer, item.path, File(req.destinationPath, item.name), resume = true, isCancelled = { _transferProgress.value.isCancelled }) { done, tot ->
                                _transferProgress.update { it.copy(processedBytes = done, totalBytes = tot) }
                            }
                        }
                        item.sourceType == SourceType.FTP && dstPane.sourceType == SourceType.LOCAL && srcServer != null -> {
                            FtpClientEngine.downloadFile(srcServer, item.path, File(req.destinationPath, item.name), resume = true) { done, tot ->
                                _transferProgress.update { it.copy(processedBytes = done, totalBytes = tot) }
                            }
                        }
                        item.sourceType == SourceType.SMB && dstPane.sourceType == SourceType.LOCAL && srcServer != null -> {
                            SmbClientEngine.downloadFile(srcServer, item.path, File(req.destinationPath, item.name))
                        }
                        // Remote SFTP -> Remote SFTP (via app cache relay)
                        item.sourceType == SourceType.SFTP && dstPane.sourceType == SourceType.SFTP && srcServer != null && dstServer != null -> {
                            val relay = File(app.cacheDir, "relay_${item.name}")
                            val dl = SftpClient.downloadFile(srcServer, item.path, relay, resume = true, isCancelled = { _transferProgress.value.isCancelled })
                            if (dl.isSuccess) {
                                val ul = SftpClient.uploadFile(dstServer, relay, remoteDstPath, resume = true, isCancelled = { _transferProgress.value.isCancelled })
                                relay.delete()
                                ul
                            } else dl
                        }
                        else -> Result.failure(IllegalStateException("Unsupported remote pair"))
                    }
                    if (res.isSuccess) {
                        okCount++
                        if (req.isMove) {
                            when (item.sourceType) {
                                SourceType.LOCAL -> File(item.path).delete()
                                SourceType.SFTP -> srcServer?.let { SftpClient.delete(it, item.path, item.isDirectory) }
                                SourceType.FTP -> srcServer?.let { FtpClientEngine.delete(it, item.path, item.isDirectory) }
                                SourceType.SMB -> srcServer?.let { SmbClientEngine.delete(it, item.path, item.isDirectory) }
                                else -> {}
                            }
                        }
                    } else {
                        showToast("Failed ${item.name}: ${res.exceptionOrNull()?.message}")
                    }
                }
                _transferProgress.value = TransferProgress()
                unmarkAll(srcPane.id)
                refreshBothPanes()
                showToast("$label complete: $okCount/${req.items.size}")
            }
            return
        }

        activeTransferJob?.cancel()
        activeTransferJob = viewModelScope.launch {
            val destDir = File(req.destinationPath)
            val allFiles = withContext(Dispatchers.IO) {
                val list = mutableListOf<Pair<File, File>>()
                req.items.forEach { item ->
                    val src = File(item.path)
                    if (!src.exists()) return@forEach
                    if (src.isDirectory) {
                        val targetRoot = resolveConflict(File(destDir, src.name), req.conflictPolicy)
                        src.walkTopDown().forEach { child ->
                            if (child.isFile) {
                                val rel = child.relativeTo(src).path
                                list.add(child to File(targetRoot, rel))
                            }
                        }
                    } else {
                        val target = resolveConflict(File(destDir, src.name), req.conflictPolicy)
                        if (target != null) list.add(src to target)
                    }
                }
                list
            }

            val totalBytes = allFiles.sumOf { it.first.length() }.coerceAtLeast(1L)
            var processedBytes = 0L
            val startTime = System.currentTimeMillis()
            val label = if (req.isMove) "Moving" else "Copying"
            _transferProgress.value = TransferProgress(
                isActive = true,
                operationLabel = label,
                totalFiles = allFiles.size,
                totalBytes = totalBytes
            )

            withContext(Dispatchers.IO) {
                val buf = ByteArray(32 * 1024)
                allFiles.forEachIndexed { idx, (src, dst) ->
                    if (_transferProgress.value.isCancelled) return@withContext
                    if (req.conflictPolicy == ConflictPolicy.SKIP && dst.exists()) {
                        processedBytes += src.length()
                        return@forEachIndexed
                    }
                    dst.parentFile?.mkdirs()
                    runCatching {
                        FileInputStream(src).use { input ->
                            FileOutputStream(dst).use { output ->
                                while (true) {
                                    if (_transferProgress.value.isCancelled) break
                                    val r = input.read(buf)
                                    if (r <= 0) break
                                    output.write(buf, 0, r)
                                    processedBytes += r
                                    val elapsedSec = ((System.currentTimeMillis() - startTime) / 1000.0).coerceAtLeast(0.1)
                                    val speed = (processedBytes / elapsedSec).toLong()
                                    val eta = if (speed > 0) ((totalBytes - processedBytes) / speed).coerceAtLeast(0L) else 0L
                                    _transferProgress.update {
                                        it.copy(
                                            currentFile = src.name,
                                            processedFiles = idx + 1,
                                            processedBytes = processedBytes,
                                            bytesPerSecond = speed,
                                            etaSeconds = eta
                                        )
                                    }
                                    if (_transferProgress.value.isMinimized) {
                                        postTransferNotification(label, src.name, (processedBytes * 100 / totalBytes).toInt())
                                    }
                                }
                            }
                        }
                        if (req.isMove && !_transferProgress.value.isCancelled) {
                            src.delete()
                        }
                    }
                }
                if (req.isMove && !_transferProgress.value.isCancelled) {
                    req.items.filter { it.isDirectory }.forEach {
                        runCatching { File(it.path).deleteRecursively() }
                    }
                }
            }
            cancelTransferNotification()
            val wasCancelled = _transferProgress.value.isCancelled
            _transferProgress.value = TransferProgress()
            if (req.isFromClipboard && req.isMove && !wasCancelled) clearClipboard()
            unmarkAll(activePane().id)
            refreshBothPanes()
            showToast(if (wasCancelled) "$label cancelled" else "$label complete (${allFiles.size} file(s))")
        }
    }

    private fun resolveConflict(target: File, policy: ConflictPolicy): File {
        if (!target.exists()) return target
        return when (policy) {
            ConflictPolicy.OVERWRITE -> target
            ConflictPolicy.SKIP -> target
            ConflictPolicy.RENAME, ConflictPolicy.ASK -> FormatUtils.uniqueChildFile(target.parentFile ?: target, target.name)
        }
    }

    fun cancelTransfer() {
        _transferProgress.update { it.copy(isCancelled = true) }
        activeTransferJob?.cancel()
        cancelTransferNotification()
    }

    fun minimizeTransfer() {
        _transferProgress.update { it.copy(isMinimized = true) }
        val p = _transferProgress.value
        postTransferNotification(p.operationLabel, p.currentFile, (p.fraction * 100).toInt())
        showToast("Transfer running in background")
    }

    fun restoreTransferDialog() {
        _transferProgress.update { it.copy(isMinimized = false) }
    }

    private fun postTransferNotification(label: String, file: String, pct: Int) {
        val intent = Intent(app, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(app, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notif = NotificationCompat.Builder(app, TwinTreeApp.TRANSFER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("$label files ($pct%)")
            .setContentText(file)
            .setProgress(100, pct, false)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
        runCatching {
            app.getSystemService(NotificationManager::class.java)?.notify(TwinTreeApp.TRANSFER_NOTIFICATION_ID, notif)
        }
    }

    private fun cancelTransferNotification() {
        runCatching {
            app.getSystemService(NotificationManager::class.java)?.cancel(TwinTreeApp.TRANSFER_NOTIFICATION_ID)
        }
    }

    // Standard file actions
    fun createFolder(paneId: PaneId, name: String) {
        val pane = if (paneId == PaneId.LEFT) _leftPane.value else _rightPane.value
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        if (pane.sourceType in setOf(SourceType.SFTP, SourceType.FTP, SourceType.SMB)) {
            val srv = servers.value.find { it.id == pane.activeServerId } ?: return
            val full = if (pane.currentPath.endsWith("/")) "${pane.currentPath}$trimmed" else "${pane.currentPath}/$trimmed"
            viewModelScope.launch {
                val res = when (pane.sourceType) {
                    SourceType.SFTP -> SftpClient.mkdir(srv, full)
                    SourceType.FTP -> FtpClientEngine.mkdir(srv, full)
                    SourceType.SMB -> SmbClientEngine.mkdir(srv, full)
                    else -> Result.failure(IllegalStateException())
                }
                refreshPane(paneId)
                showToast(if (res.isSuccess) "Created $trimmed" else "mkdir failed: ${res.exceptionOrNull()?.message}")
            }
            return
        }
        if (pane.sourceType != SourceType.LOCAL) return
        val dir = File(pane.currentPath, trimmed)
        if (dir.mkdirs()) {
            refreshPane(paneId)
            showToast("Created folder $trimmed")
        } else showToast("Could not create folder")
    }

    fun createFile(paneId: PaneId, name: String) {
        val pane = if (paneId == PaneId.LEFT) _leftPane.value else _rightPane.value
        if (pane.sourceType != SourceType.LOCAL) return
        val file = File(pane.currentPath, name.trim())
        runCatching {
            file.parentFile?.mkdirs()
            file.createNewFile()
            refreshPane(paneId)
            showToast("Created $name")
        }.onFailure { showToast("Could not create file") }
    }

    fun renameItem(item: FileItem, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val pane = activePane()
            val srv = servers.value.find { it.id == pane.activeServerId }
            val ok = withContext(Dispatchers.IO) {
                when {
                    item.sourceType == SourceType.SFTP && srv != null -> {
                        val parent = item.path.substringBeforeLast('/', "")
                        val target = if (parent.isEmpty()) "/$trimmed" else "$parent/$trimmed"
                        SftpClient.rename(srv, item.path, target).isSuccess
                    }
                    item.sourceType == SourceType.FTP && srv != null -> {
                        val parent = item.path.substringBeforeLast('/', "")
                        val target = if (parent.isEmpty()) "/$trimmed" else "$parent/$trimmed"
                        FtpClientEngine.rename(srv, item.path, target).isSuccess
                    }
                    item.sourceType == SourceType.SMB && srv != null -> {
                        val parent = item.path.substringBeforeLast('/', "")
                        val target = if (parent.isEmpty()) trimmed else "$parent/$trimmed"
                        SmbClientEngine.rename(srv, item.path, target).isSuccess
                    }
                    item.sourceType == SourceType.ZIP && item.archiveContainerPath != null -> {
                        ZipArchiveProvider.renameEntryAndRecompress(
                            item.archiveContainerPath,
                            item.archiveEntryPath.orEmpty(),
                            trimmed
                        )
                    }
                    else -> {
                        val src = File(item.path)
                        src.renameTo(File(src.parentFile, trimmed))
                    }
                }
            }
            refreshBothPanes()
            showToast(if (ok) "Renamed to $trimmed" else "Rename failed")
        }
    }

    fun batchRename(items: List<FileItem>, prefix: String, suffix: String, startNum: Int, padDigits: Int) {
        viewModelScope.launch {
            var renamed = 0
            withContext(Dispatchers.IO) {
                items.forEachIndexed { idx, item ->
                    val f = File(item.path)
                    if (!f.exists()) return@forEachIndexed
                    val ext = if (!f.isDirectory && f.extension.isNotEmpty()) ".${f.extension}" else ""
                    val num = (startNum + idx).toString().padStart(padDigits.coerceIn(1, 5), '0')
                    val base = if (prefix.isBlank() && suffix.isBlank()) {
                        "${f.nameWithoutExtension}_$num"
                    } else "$prefix$num$suffix"
                    val target = File(f.parentFile, "$base$ext")
                    if (!target.exists() && f.renameTo(target)) renamed++
                }
            }
            unmarkAll(activePane().id)
            refreshBothPanes()
            showToast("Renamed $renamed item(s)")
        }
    }

    fun duplicateItems(items: List<FileItem>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                items.forEach { item ->
                    val src = File(item.path)
                    if (!src.exists()) return@forEach
                    val dst = FormatUtils.uniqueChildFile(src.parentFile ?: return@forEach, src.name)
                    runCatching {
                        if (src.isDirectory) src.copyRecursively(dst, overwrite = false)
                        else src.copyTo(dst, overwrite = false)
                    }
                }
            }
            refreshBothPanes()
            showToast("Duplicated ${items.size} item(s)")
        }
    }

    fun deleteItems(items: List<FileItem>, permanent: Boolean) {
        viewModelScope.launch {
            val trashDir = File(app.filesDir, "recycle_bin").apply { mkdirs() }
            var count = 0
            withContext(Dispatchers.IO) {
                val activeSrv = servers.value.find { it.id == activePane().activeServerId }
                items.forEach { item ->
                    if (item.sourceType == SourceType.SFTP && activeSrv != null) {
                        if (SftpClient.delete(activeSrv, item.path, item.isDirectory).isSuccess) count++
                        return@forEach
                    }
                    if (item.sourceType == SourceType.FTP && activeSrv != null) {
                        if (FtpClientEngine.delete(activeSrv, item.path, item.isDirectory).isSuccess) count++
                        return@forEach
                    }
                    if (item.sourceType == SourceType.SMB && activeSrv != null) {
                        if (SmbClientEngine.delete(activeSrv, item.path, item.isDirectory).isSuccess) count++
                        return@forEach
                    }
                    if (item.sourceType == SourceType.ZIP && item.archiveContainerPath != null) {
                        if (ZipArchiveProvider.deleteEntryAndRecompress(item.archiveContainerPath, item.archiveEntryPath.orEmpty())) {
                            count++
                        }
                        return@forEach
                    }
                    val src = File(item.path)
                    if (!src.exists()) return@forEach
                    if (permanent) {
                        if (if (src.isDirectory) src.deleteRecursively() else src.delete()) count++
                    } else {
                        val trashFile = File(trashDir, "${UUID.randomUUID()}_${src.name}")
                        val moved = runCatching {
                            if (src.renameTo(trashFile)) true
                            else {
                                if (src.isDirectory) src.copyRecursively(trashFile, true) && src.deleteRecursively()
                                else src.copyTo(trashFile, true).let { src.delete() }
                            }
                        }.getOrDefault(false)
                        if (moved) {
                            dao.insertTrash(
                                TrashEntity(
                                    name = src.name,
                                    originalPath = src.absolutePath,
                                    trashFilePath = trashFile.absolutePath,
                                    size = if (trashFile.isDirectory) trashFile.walkTopDown().filter { it.isFile }.sumOf { it.length() } else trashFile.length(),
                                    isDirectory = trashFile.isDirectory
                                )
                            )
                            count++
                        }
                    }
                }
            }
            unmarkAll(activePane().id)
            refreshBothPanes()
            showToast(if (permanent) "Deleted $count item(s) permanently" else "Moved $count item(s) to Recycle Bin")
        }
    }

    fun restoreTrashItem(entry: TrashEntity) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val src = File(entry.trashFilePath)
                if (!src.exists()) return@withContext false
                val orig = File(entry.originalPath)
                orig.parentFile?.mkdirs()
                val target = if (orig.exists()) FormatUtils.uniqueChildFile(orig.parentFile ?: return@withContext false, orig.name) else orig
                val moved = src.renameTo(target) || run {
                    if (src.isDirectory) src.copyRecursively(target, true) && src.deleteRecursively()
                    else src.copyTo(target, true).let { src.delete() }
                }
                if (moved) dao.deleteTrash(entry.id)
                moved
            }
            refreshBothPanes()
            showToast(if (ok) "Restored ${entry.name}" else "Restore failed")
        }
    }

    fun deleteTrashPermanently(entry: TrashEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            File(entry.trashFilePath).deleteRecursively()
            dao.deleteTrash(entry.id)
        }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch(Dispatchers.IO) {
            trashItems.value.forEach { File(it.trashFilePath).deleteRecursively() }
            dao.clearTrash()
        }
        showToast("Recycle bin emptied")
    }

    fun compressItemsToZip(items: List<FileItem>, zipName: String) {
        if (items.isEmpty()) return
        val pane = activePane()
        val destDir = if (pane.sourceType == SourceType.LOCAL) File(pane.currentPath) else File(items.first().path).parentFile ?: return
        val finalName = if (zipName.endsWith(".zip", true)) zipName else "$zipName.zip"
        val outZip = FormatUtils.uniqueChildFile(destDir, finalName)
        viewModelScope.launch {
            _transferProgress.value = TransferProgress(isActive = true, operationLabel = "Compressing", totalFiles = items.size)
            val ok = withContext(Dispatchers.IO) {
                ZipArchiveProvider.compressToZip(items.map { File(it.path) }, outZip) { file ->
                    _transferProgress.update { it.copy(currentFile = file) }
                }
            }
            _transferProgress.value = TransferProgress()
            refreshBothPanes()
            showToast(if (ok) "Created ${outZip.name}" else "Compression failed")
        }
    }

    fun extractArchive(item: FileItem, toOtherPane: Boolean) {
        val archive = File(item.path)
        val destDir = if (toOtherPane && inactivePane().sourceType == SourceType.LOCAL) {
            File(inactivePane().currentPath)
        } else {
            File(archive.parentFile, archive.nameWithoutExtension)
        }
        viewModelScope.launch {
            _transferProgress.value = TransferProgress(isActive = true, operationLabel = "Extracting", totalFiles = 1)
            val ext = archive.extension.lowercase()
            val ok = withContext(Dispatchers.IO) {
                when (ext) {
                    "7z" -> Archive7zRarProvider.extract7z(archive, destDir) { f ->
                        _transferProgress.update { it.copy(currentFile = f) }
                    }.isSuccess
                    "rar" -> Archive7zRarProvider.extractRar(archive, destDir) { f ->
                        _transferProgress.update { it.copy(currentFile = f) }
                    }.isSuccess
                    else -> ZipArchiveProvider.extractAll(archive, destDir) { f ->
                        _transferProgress.update { it.copy(currentFile = f) }
                    }
                }
            }
            _transferProgress.value = TransferProgress()
            refreshBothPanes()
            showToast(if (ok) "Extracted to ${destDir.name}" else "Extraction failed")
        }
    }

    // Properties & folder size calculation ("Collecting files...")
    fun showProperties(item: FileItem) {
        _propertiesState.value = FilePropertiesState(item = item, isComputing = true)
        viewModelScope.launch {
            val file = File(item.path)
            if (file.exists() && file.isFile && item.sourceType == SourceType.LOCAL) {
                val (md5, sha256) = withContext(Dispatchers.IO) {
                    FormatUtils.computeChecksum(file, "MD5") to FormatUtils.computeChecksum(file, "SHA-256")
                }
                _propertiesState.update { it?.copy(md5 = md5, sha256 = sha256, isComputing = false) }
            } else if (file.exists() && file.isDirectory) {
                val size = withContext(Dispatchers.IO) {
                    file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                }
                _propertiesState.update { it?.copy(computedFolderBytes = size, isComputing = false) }
            } else {
                _propertiesState.update { it?.copy(isComputing = false) }
            }
        }
    }

    fun dismissProperties() { _propertiesState.value = null }

    fun calculateFolderSize(item: FileItem) {
        folderSizeJob?.cancel()
        _folderSizeState.value = FolderSizeState(isRunning = true, path = item.path, folderName = item.name)
        folderSizeJob = viewModelScope.launch(Dispatchers.IO) {
            var files = 0
            var folders = 0
            var bytes = 0L
            File(item.path).walkTopDown().forEach { f ->
                if (_folderSizeState.value == null) return@launch
                if (f.isDirectory) folders++ else {
                    files++
                    bytes += f.length()
                }
                if ((files + folders) % 25 == 0) {
                    _folderSizeState.update {
                        it?.copy(fileCount = files, folderCount = folders, totalBytes = bytes)
                    }
                }
            }
            _folderSizeState.update {
                it?.copy(isRunning = false, fileCount = files, folderCount = folders, totalBytes = bytes)
            }
        }
    }

    fun dismissFolderSize() {
        folderSizeJob?.cancel()
        _folderSizeState.value = null
    }

    // Favorites
    fun addFavorite(title: String, path: String) {
        viewModelScope.launch {
            dao.insertFavorite(FavoriteEntity(title = title.ifBlank { File(path).name.ifBlank { path } }, path = path))
            showToast("Added to Favorites")
        }
    }

    fun renameFavorite(id: Long, title: String) {
        viewModelScope.launch { dao.renameFavorite(id, title) }
    }

    fun deleteFavorite(id: Long) {
        viewModelScope.launch { dao.deleteFavorite(id) }
    }

    // Servers (encrypted via Android Keystore)
    fun saveServer(
        id: Long = 0,
        name: String,
        protocol: String,
        host: String,
        port: Int,
        username: String,
        plainPassword: String,
        startDir: String,
        authMethod: String,
        plainPrivateKey: String = "",
        plainPassphrase: String = ""
    ) {
        viewModelScope.launch {
            val existing = if (id > 0L) dao.getServerById(id) else null
            val encPw = if (plainPassword.isBlank() && existing != null) existing.encryptedPassword else KeystoreCrypto.encryptString(plainPassword)
            val encKey = if (plainPrivateKey.isBlank() && existing != null) existing.encryptedPrivateKeyPem else KeystoreCrypto.encryptString(plainPrivateKey)
            val encPp = if (plainPassphrase.isBlank() && existing != null) existing.encryptedPassphrase else KeystoreCrypto.encryptString(plainPassphrase)
            dao.upsertServer(
                ServerEntity(
                    id = id,
                    name = name.ifBlank { host },
                    protocol = protocol,
                    host = host.trim(),
                    port = port,
                    username = username.trim(),
                    encryptedPassword = encPw,
                    startDirectory = startDir.ifBlank { "/" },
                    authMethod = authMethod,
                    encryptedPrivateKeyPem = encKey,
                    encryptedPassphrase = encPp,
                    knownHostFingerprint = existing?.knownHostFingerprint.orEmpty()
                )
            )
            showToast("Server saved (encrypted in Keystore)")
        }
    }

    fun deleteServer(id: Long) {
        viewModelScope.launch { dao.deleteServer(id) }
    }

    fun updateServerFingerprint(id: Long, fingerprint: String) {
        viewModelScope.launch { dao.updateHostFingerprint(id, fingerprint) }
    }

    // Sync Profiles
    fun saveSyncProfile(profile: SyncProfileEntity) {
        viewModelScope.launch {
            dao.upsertSyncProfile(profile)
            showToast("Sync profile saved")
        }
    }

    fun deleteSyncProfile(id: Long) {
        viewModelScope.launch { dao.deleteSyncProfile(id) }
    }

    fun runSyncProfile(profile: SyncProfileEntity) {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                val srcDir = File(profile.sourcePath)
                val dstDir = File(profile.targetPath)
                if (!srcDir.exists() || !dstDir.exists()) return@withContext "Source or target missing"
                var copied = 0
                var skipped = 0
                fun syncOneWay(from: File, to: File) {
                    from.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(from).path
                        val target = File(to, rel)
                        val shouldCopy = when (profile.conflictRule) {
                            "overwrite" -> true
                            "skip" -> !target.exists()
                            else -> !target.exists() || f.lastModified() > target.lastModified() + 2000L
                        }
                        if (shouldCopy) {
                            target.parentFile?.mkdirs()
                            runCatching { f.copyTo(target, overwrite = true); copied++ }
                        } else skipped++
                    }
                }
                syncOneWay(srcDir, dstDir)
                if (profile.mode == "two_way") syncOneWay(dstDir, srcDir)
                "$copied copied, $skipped up-to-date"
            }
            dao.updateSyncResult(profile.id, System.currentTimeMillis(), summary)
            refreshBothPanes()
            showToast("Sync done: $summary")
        }
    }

    // Center bar configuration
    fun saveCenterBarIds(ids: List<String>) {
        viewModelScope.launch {
            prefs.updateCenterBar(ids.ifEmpty { CenterAction.defaultBar.map { it.id } })
        }
    }

    fun clearDefaultAppFor(ext: String) {
        if (ext.isBlank()) return
        viewModelScope.launch {
            prefs.addClearedDefault(ext)
            refreshBothPanes()
            showToast("Cleared default handler badge for .$ext")
        }
    }

    private fun persistPanePaths() {
        val l = _leftPane.value.currentPath
        val r = _rightPane.value.currentPath
        if (l == lastSavedLeft && r == lastSavedRight) return
        lastSavedLeft = l
        lastSavedRight = r
        viewModelScope.launch {
            prefs.savePanePaths(l, r)
        }
    }

    fun handleHardwareKeyScroll(isVolumeUp: Boolean) {
        if (!settings.value.volumeKeyScroll) return
        val p = activePane()
        if (p.items.isEmpty()) return
        val curIdx = p.items.indexOfFirst { it.path == p.selectedRowPath }.coerceAtLeast(0)
        val nextIdx = (if (isVolumeUp) curIdx - 1 else curIdx + 1).coerceIn(0, p.items.lastIndex)
        updatePane(p.id) { it.copy(selectedRowPath = p.items[nextIdx].path) }
    }
}
