package com.ahmed.exfileexplorer.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class MapEntry(val file: File, val bytes: Long, val isDir: Boolean, val color: Color)

@Composable
fun DiskMapScreen(startPath: String, onClose: () -> Unit) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var currentPath by remember { mutableStateOf(startPath) }
    var entries by remember { mutableStateOf<List<MapEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    val palette = listOf(
        Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF8B5CF6),
        Color(0xFFEC4899), Color(0xFF06B6D4), Color(0xFFEF4444), Color(0xFF6366F1)
    )

    LaunchedEffect(currentPath) {
        loading = true
        entries = withContext(Dispatchers.IO) {
            val dir = File(currentPath)
            val kids = dir.listFiles()?.toList() ?: emptyList()
            kids.mapIndexed { idx, f ->
                val sz = if (f.isDirectory) {
                    runCatching { f.walkTopDown().maxDepth(4).filter { it.isFile }.sumOf { it.length() } }.getOrDefault(0L)
                } else f.length()
                MapEntry(f, sz, f.isDirectory, palette[idx % palette.size])
            }.sortedByDescending { it.bytes }
        }
        loading = false
    }

    val total = entries.sumOf { it.bytes }.coerceAtLeast(1L)

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Disk Map", style = MaterialTheme.typography.titleMedium)
                    Text(currentPath, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = {
                    File(currentPath).parentFile?.takeIf { it.canRead() }?.let { currentPath = it.absolutePath }
                }) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Parent folder")
                }
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = colors.accent)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Scanning folder sizes…", color = colors.textSecondary)
                    }
                }
            } else {
                // Visual proportional treemap blocks
                val topBlocks = entries.take(6).filter { it.bytes > 0L }
                if (topBlocks.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Total: ${FormatUtils.formatBytes(entries.sumOf { it.bytes })}", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.fillMaxWidth().height(92.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            topBlocks.take(3).forEach { entry ->
                                val w = (entry.bytes.toFloat() / total.toFloat()).coerceAtLeast(0.14f)
                                Box(
                                    modifier = Modifier
                                        .weight(w)
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(entry.color.copy(alpha = 0.85f))
                                        .clickable(enabled = entry.isDir) { currentPath = entry.file.absolutePath }
                                        .padding(8.dp)
                                ) {
                                    Column {
                                        Text(entry.file.name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(modifier = Modifier.weight(1f))
                                        Text(FormatUtils.formatBytes(entry.bytes), color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        if (topBlocks.size > 3) {
                            Row(modifier = Modifier.fillMaxWidth().height(54.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                topBlocks.drop(3).forEach { entry ->
                                    val w = (entry.bytes.toFloat() / total.toFloat()).coerceAtLeast(0.16f)
                                    Box(
                                        modifier = Modifier
                                            .weight(w)
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(entry.color.copy(alpha = 0.72f))
                                            .clickable(enabled = entry.isDir) { currentPath = entry.file.absolutePath }
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            "${entry.file.name} (${FormatUtils.formatBytes(entry.bytes)})",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Detailed breakdown list
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(entries, key = { it.file.absolutePath }) { entry ->
                        val frac = (entry.bytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = entry.isDir) { currentPath = entry.file.absolutePath }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (entry.isDir) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
                                contentDescription = null,
                                tint = entry.color,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(entry.file.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(FormatUtils.formatBytes(entry.bytes), style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                    color = entry.color,
                                    trackColor = colors.border
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
