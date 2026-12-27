package com.ahmed.exfileexplorer.ui.tools

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Commit
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.exfileexplorer.data.db.FavoriteEntity
import com.ahmed.exfileexplorer.data.db.SyncProfileEntity
import com.ahmed.exfileexplorer.data.db.TrashEntity
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.fs.LocalFileProvider
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.ui.theme.JetBrainsMono
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.TintSuccess
import com.ahmed.exfileexplorer.ui.theme.TintWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SyncManagerScreen(
    profiles: List<SyncProfileEntity>,
    defaultSourcePath: String,
    defaultTargetPath: String,
    onSave: (SyncProfileEntity) -> Unit,
    onRun: (SyncProfileEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Outlined.Add, contentDescription = "Add sync profile") }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("File Sync Profiles", style = MaterialTheme.typography.titleMedium)
            }
            if (profiles.isEmpty()) {
                Column(modifier = Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.Sync, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No sync profiles yet", style = MaterialTheme.typography.titleMedium)
                    Text("Tap + to mirror or two-way sync folders between Pane A and Pane B.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(profiles, key = { it.id }) { p ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                Text("${p.mode.replace('_', '-')} • ${p.conflictRule}", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                                Text("${p.sourcePath} ↔ ${p.targetPath}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (p.lastSummary.isNotBlank()) {
                                    Text("Last: ${p.lastSummary} (${FormatUtils.formatDate(p.lastSyncAt)})", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                            }
                            IconButton(onClick = { onRun(p) }) { Icon(Icons.Outlined.PlayArrow, contentDescription = "Run sync", tint = TintSuccess) }
                            IconButton(onClick = { onDelete(p.id) }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
                        }
                        HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("Folder Mirror") }
        var src by remember { mutableStateOf(defaultSourcePath) }
        var dst by remember { mutableStateOf(defaultTargetPath) }
        var mode by remember { mutableStateOf("one_way") }
        var rule by remember { mutableStateOf("newer_wins") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Sync Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = src, onValueChange = { src = it }, label = { Text("Source path") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dst, onValueChange = { dst = it }, label = { Text("Target path") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = mode == "one_way", onClick = { mode = "one_way" }, label = { Text("One-way") })
                        FilterChip(selected = mode == "two_way", onClick = { mode = "two_way" }, label = { Text("Two-way") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("newer_wins" to "Newer", "overwrite" to "Overwrite", "skip" to "Skip").forEach { (k, l) ->
                            FilterChip(selected = rule == k, onClick = { rule = k }, label = { Text(l, fontSize = 11.sp) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSave(SyncProfileEntity(name = name, sourcePath = src, targetPath = dst, mode = mode, conflictRule = rule))
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun GitScreen(repoPath: String, onOpenInPane: (String) -> Unit, onClose: () -> Unit) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    val gitDir = remember(repoPath) { File(repoPath, ".git") }
    val branch = remember(repoPath) {
        runCatching { File(gitDir, "HEAD").readText().trim().removePrefix("ref: refs/heads/") }.getOrDefault("No repository found")
    }
    val remotes = remember(repoPath) {
        runCatching {
            File(gitDir, "config").readLines().filter { it.trim().startsWith("url =") }.map { it.substringAfter('=').trim() }
        }.getOrDefault(emptyList())
    }
    val commits = remember(repoPath) {
        runCatching {
            File(gitDir, "logs/HEAD").readLines().reversed().take(20)
        }.getOrDefault(emptyList())
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Git Repository Inspector", style = MaterialTheme.typography.titleMedium)
            }
            LazyColumn(modifier = Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = colors.activePaneBg), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Commit, contentDescription = null, tint = colors.accent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Branch: $branch", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(repoPath, fontFamily = JetBrainsMono, fontSize = 11.sp, color = colors.textSecondary)
                            remotes.forEach { Text("Remote: $it", style = MaterialTheme.typography.bodySmall, color = colors.accent) }
                            OutlinedButton(onClick = { onClose(); onOpenInPane(repoPath) }) { Text("Browse repository files") }
                        }
                    }
                }
                item { Text("Recent Commit Log (${commits.size})", style = MaterialTheme.typography.titleSmall) }
                if (commits.isEmpty()) {
                    item { Text("No .git/logs/HEAD entries found in this directory.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary) }
                } else {
                    items(commits) { line ->
                        Text(line, fontFamily = JetBrainsMono, fontSize = 11.sp, color = colors.textPrimary)
                        HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun RecycleBinScreen(
    items: List<TrashEntity>,
    onRestore: (TrashEntity) -> Unit,
    onDeleteForever: (TrashEntity) -> Unit,
    onEmptyAll: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var confirmEmpty by remember { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Recycle Bin (${items.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (items.isNotEmpty()) {
                    TextButton(onClick = { confirmEmpty = true }) { Text("Empty", color = MaterialTheme.colorScheme.error) }
                }
            }
            if (items.isEmpty()) {
                Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Recycle bin is empty", color = colors.textSecondary)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(items, key = { it.id }) { entry ->
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("From: ${entry.originalPath}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${FormatUtils.formatBytes(entry.size)} • ${FormatUtils.formatDate(entry.deletedAt)}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            IconButton(onClick = { onRestore(entry) }) { Icon(Icons.Outlined.RestoreFromTrash, contentDescription = "Restore", tint = TintSuccess) }
                            IconButton(onClick = { onDeleteForever(entry) }) { Icon(Icons.Outlined.DeleteForever, contentDescription = "Delete forever", tint = MaterialTheme.colorScheme.error) }
                        }
                        HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty Recycle Bin?") },
            text = { Text("All ${items.size} items will be permanently erased.") },
            confirmButton = { Button(onClick = { confirmEmpty = false; onEmptyAll() }) { Text("Empty All") } },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FavoritesScreen(
    favorites: List<FavoriteEntity>,
    onOpenPath: (String, String) -> Unit,
    onDelete: (Long) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Favorites", style = MaterialTheme.typography.titleMedium)
            }
            if (favorites.isEmpty()) {
                Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Outlined.Star, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(48.dp))
                    Text("No favorite folders saved", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(favorites, key = { it.id }) { fav ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onClose(); onOpenPath(fav.path, fav.title) }.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Star, contentDescription = null, tint = TintWarning)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fav.title, style = MaterialTheme.typography.titleSmall)
                                Text(fav.path, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDelete(fav.id) }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchSheetScreen(
    startPath: String,
    onOpenResult: (FileItem) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    val scope = rememberCoroutineScope()
    var pattern by remember { mutableStateOf("*") }
    var typeFilter by remember { mutableStateOf("all") }
    var minKbText by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<FileItem>>(emptyList()) }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Recursive Search", style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("In: $startPath", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = { Text("Pattern (e.g. *.jpg, report)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minKbText,
                        onValueChange = { minKbText = it.filter(Char::isDigit) },
                        label = { Text("Min KB") },
                        singleLine = true,
                        modifier = Modifier.width(86.dp)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("all" to "All", "dir" to "Folders", "img" to "Images", "vid" to "Video", "doc" to "Docs", "zip" to "Archives")) { (k, l) ->
                        FilterChip(selected = typeFilter == k, onClick = { typeFilter = k }, label = { Text(l) })
                    }
                }
                Button(
                    onClick = {
                        searching = true
                        val minBytes = (minKbText.toLongOrNull() ?: 0L) * 1024L
                        scope.launch {
                            results = withContext(Dispatchers.IO) {
                                val root = File(startPath)
                                val out = mutableListOf<FileItem>()
                                val q = pattern.trim().let { if (it.isEmpty()) "*" else if (!it.contains('*') && !it.contains('?')) "*$it*" else it }
                                root.walkTopDown().maxDepth(6).forEach { f ->
                                    if (out.size >= 200 || f == root) return@forEach
                                    if (!FormatUtils.matchesWildcard(f.name, q)) return@forEach
                                    if (f.isFile && f.length() < minBytes) return@forEach
                                    val ext = f.extension.lowercase()
                                    val typeOk = when (typeFilter) {
                                        "dir" -> f.isDirectory
                                        "img" -> f.isFile && ext in setOf("jpg", "jpeg", "png", "webp", "gif")
                                        "vid" -> f.isFile && ext in setOf("mp4", "mkv", "webm", "mov")
                                        "doc" -> f.isFile && ext in setOf("pdf", "txt", "md", "html", "json", "docx")
                                        "zip" -> f.isFile && ext in setOf("zip", "rar", "7z", "tar", "gz")
                                        else -> true
                                    }
                                    if (typeOk) {
                                        out.add(
                                            FileItem(
                                                id = f.absolutePath,
                                                name = f.name,
                                                path = f.absolutePath,
                                                isDirectory = f.isDirectory,
                                                size = if (f.isDirectory) 0L else f.length(),
                                                lastModified = f.lastModified(),
                                                mimeType = FormatUtils.guessMimeType(f.name)
                                            )
                                        )
                                    }
                                }
                                out
                            }
                            searching = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Search (${results.size})")
                }
            }
            if (searching) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(results, key = { it.path }) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onClose(); onOpenResult(item) }.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = colors.accent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${FormatUtils.formatBytes(item.size)} • ${item.path}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StoragePermissionsScreen(onClose: () -> Unit, onToast: (String) -> Unit) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val colors = LocalTwinTreeColors.current
    val hasAll = LocalFileProvider.hasAllFilesAccess()

    val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onToast("SAF folder permission granted!")
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Storage Permissions & SAF", style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(colors = CardDefaults.cardColors(containerColor = colors.activePaneBg), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = if (hasAll) TintSuccess else TintWarning)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (hasAll) "All Files Access Granted" else "All Files Access Recommended", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Android 11+ restricts direct browsing of /storage/emulated/0. Grant All Files Access for full dual-pane management.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasAll) {
                            Button(onClick = {
                                runCatching {
                                    val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    context.startActivity(i)
                                }.onFailure {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                }
                            }) { Text("Open All Files Setting") }
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = colors.activePaneBg), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("SD Card, USB OTG & Restricted Folders", fontWeight = FontWeight.Bold)
                        Text(
                            "Use the Android Storage Access Framework (SAF) to mount removable SD cards, USB drives, and where permitted by Android, Android/data or Android/obb folders. On Android 14+, the OS blocks granting root Android/data access without Shizuku or root.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                        OutlinedButton(onClick = { safLauncher.launch(null) }) { Text("Pick Folder via SAF") }
                    }
                }
            }
        }
    }
}
