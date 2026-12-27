package com.ahmed.exfileexplorer.ui.tools

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.ahmed.exfileexplorer.data.fs.AppManagerProvider
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.fs.InstalledAppEntry
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AppManagerScreen(
    onClose: () -> Unit,
    onOpenApkAsZip: (String) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val colors = LocalTwinTreeColors.current
    var includeSystem by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<InstalledAppEntry?>(null) }

    LaunchedEffect(includeSystem) {
        loading = true
        apps = withContext(Dispatchers.IO) { AppManagerProvider.loadInstalledApps(context, includeSystem) }
        loading = false
    }

    val filtered = remember(apps, search) {
        if (search.isBlank()) apps else apps.filter {
            it.label.contains(search, true) || it.packageName.contains(search, true)
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("App Manager", style = MaterialTheme.typography.titleMedium)
                    Text("${filtered.size} apps", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
                FilterChip(
                    selected = includeSystem,
                    onClick = { includeSystem = !includeSystem },
                    label = { Text("System") },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter apps or package…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            )
            if (loading) {
                Row(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = colors.accent)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.packageName }) { app ->
                        val bmp = remember(app.packageName) { runCatching { app.icon?.toBitmap(64, 64)?.asImageBitmap() }.getOrNull() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (app.isSystemApp) 0.62f else 1f)
                                .clickable { selected = app }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (bmp != null) Image(bitmap = bmp, contentDescription = app.label, modifier = Modifier.size(36.dp))
                            else Icon(Icons.Outlined.Android, contentDescription = null, modifier = Modifier.size(36.dp), tint = colors.accent)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${app.packageName} • v${app.versionName} • ${FormatUtils.formatBytes(app.apkSize)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { app ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(app.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Text("Version ${app.versionName} (${app.versionCode}) • ${FormatUtils.formatBytes(app.apkSize)}", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.size(8.dp))
                    TextButton(onClick = {
                        selected = null
                        context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { context.startActivity(it) }
                            ?: onToast("Cannot launch this app")
                    }) { Text("Open app") }
                    TextButton(onClick = {
                        selected = null
                        runCatching {
                            val uri = FormatUtils.getFileProviderUri(context, File(app.apkPath))
                            val i = Intent(Intent.ACTION_SEND).apply {
                                type = "application/vnd.android.package-archive"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(i, "Share ${app.label} APK"))
                        }.onFailure { onToast("Could not share APK") }
                    }) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share APK")
                    }
                    TextButton(onClick = { selected = null; onClose(); onOpenApkAsZip(app.apkPath) }) {
                        Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open APK as ZIP")
                    }
                    TextButton(onClick = {
                        selected = null
                        runCatching {
                            val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                            context.startActivity(i)
                        }
                    }) {
                        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("System App Info")
                    }
                    TextButton(onClick = {
                        selected = null
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${app.packageName}")))
                        }.onFailure {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${app.packageName}")))
                        }
                    }) { Text("Open in Play Store") }
                    if (!app.isSystemApp) {
                        TextButton(onClick = {
                            selected = null
                            context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))
                        }) { Text("Uninstall", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } }
        )
    }
}
