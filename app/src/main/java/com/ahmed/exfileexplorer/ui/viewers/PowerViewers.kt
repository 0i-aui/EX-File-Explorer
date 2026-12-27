package com.ahmed.exfileexplorer.ui.viewers

import android.content.Intent
import android.database.sqlite.SQLiteDatabase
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.ahmed.exfileexplorer.data.fs.AppManagerProvider
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.ui.theme.JetBrainsMono
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import java.io.File

@Composable
fun HexViewerScreen(item: FileItem, onClose: () -> Unit) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    val hexRows = remember(item.path) {
        runCatching {
            val f = File(item.path)
            val bytes = f.inputStream().use { inp ->
                val max = 64 * 1024
                val buf = ByteArray(minOf(max, f.length().toInt().coerceAtLeast(1)))
                val read = inp.read(buf)
                if (read > 0) buf.copyOf(read) else ByteArray(0)
            }
            bytes.toList().chunked(8).mapIndexed { rowIdx, chunk ->
                val offset = "%08X".format(rowIdx * 8)
                val hex = chunk.joinToString(" ") { "%02X".format(it) }.padEnd(23, ' ')
                val ascii = chunk.joinToString("") { b ->
                    val c = b.toInt() and 0xFF
                    if (c in 32..126) c.toChar().toString() else "."
                }
                "$offset  $hex  |$ascii|"
            }
        }.getOrElse { listOf("Error reading bytes: ${it.message}") }
    }

    Surface(color = colors.activePaneBg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hex: ${item.name}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${FormatUtils.formatBytes(item.size)} (first 64 KB)", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp)) {
                itemsIndexed(hexRows) { _, line ->
                    Text(
                        text = line,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun SqliteViewerScreen(item: FileItem, onClose: () -> Unit) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var expandedTable by remember { mutableStateOf<String?>(null) }

    val tableMap = remember(item.path) {
        val result = linkedMapOf<String, List<String>>()
        runCatching {
            val db = SQLiteDatabase.openDatabase(item.path, null, SQLiteDatabase.OPEN_READONLY)
            db.use {
                val tables = mutableListOf<String>()
                it.rawQuery("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name", null).use { c ->
                    while (c.moveToNext()) tables.add(c.getString(0))
                }
                tables.forEach { tbl ->
                    val rows = mutableListOf<String>()
                    runCatching {
                        it.rawQuery("SELECT * FROM \"$tbl\" LIMIT 40", null).use { c ->
                            val cols = c.columnNames
                            rows.add(cols.joinToString(" | "))
                            while (c.moveToNext()) {
                                rows.add(cols.indices.joinToString(" | ") { idx -> c.getString(idx) ?: "NULL" })
                            }
                        }
                    }
                    result[tbl] = rows
                }
            }
        }
        result
    }

    Surface(color = colors.activePaneBg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("SQLite: ${item.name}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${tableMap.size} tables (read-only)", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(tableMap.keys.toList()) { tbl ->
                    val isExp = expandedTable == tbl
                    val rows = tableMap[tbl].orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedTable = if (isExp) null else tbl }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(tbl, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("${(rows.size - 1).coerceAtLeast(0)} rows", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Icon(if (isExp) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                    }
                    if (isExp) {
                        rows.forEachIndexed { idx, rowStr ->
                            Text(
                                text = rowStr,
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                                color = if (idx == 0) colors.accent else colors.textPrimary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (idx == 0) colors.selectedRowBg else colors.rowAltBg)
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
fun ApkViewerScreen(
    item: FileItem,
    onClose: () -> Unit,
    onOpenAsZip: (String) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val colors = LocalTwinTreeColors.current
    val info = remember(item.path) { AppManagerProvider.inspectApk(context, item.path) }

    Surface(color = colors.activePaneBg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("APK Inspector", style = MaterialTheme.typography.titleMedium)
            }
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (info == null) {
                    Text("Could not parse APK metadata.")
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val bmp = remember(info.icon) { info.icon?.toBitmap(96, 96)?.asImageBitmap() }
                        if (bmp != null) {
                            Image(bitmap = bmp, contentDescription = info.appName, modifier = Modifier.size(56.dp))
                        } else {
                            Icon(Icons.Outlined.Android, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.accent)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(info.appName, style = MaterialTheme.typography.titleLarge)
                            Text(info.packageName, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Text("v${info.versionName} (${info.versionCode}) • ${FormatUtils.formatBytes(info.fileSize)}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text("SDK: min ${info.minSdk} / target ${info.targetSdk}", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            runCatching {
                                val uri = FormatUtils.getFileProviderUri(context, File(item.path))
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/vnd.android.package-archive")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }.onFailure { onToast("Install blocked or not allowed") }
                        }) { Text("Install APK") }
                        OutlinedButton(onClick = { onClose(); onOpenAsZip(item.path) }) {
                            Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open as ZIP")
                        }
                    }
                    HorizontalDivider()
                    Text("Permissions (${info.permissions.size})", style = MaterialTheme.typography.titleSmall)
                    info.permissions.forEach { perm ->
                        Text(perm, fontFamily = JetBrainsMono, fontSize = 11.sp, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}
