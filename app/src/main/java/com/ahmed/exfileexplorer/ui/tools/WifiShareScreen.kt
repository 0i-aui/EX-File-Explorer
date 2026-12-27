package com.ahmed.exfileexplorer.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ahmed.exfileexplorer.data.fs.WifiHttpServer
import com.ahmed.exfileexplorer.ui.theme.JetBrainsMono
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.TintDanger
import com.ahmed.exfileexplorer.ui.theme.TintSuccess
import java.io.File
import java.security.MessageDigest

@Composable
fun WifiShareScreen(rootPath: String, onClose: () -> Unit, onToast: (String) -> Unit) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val colors = LocalTwinTreeColors.current
    val scope = rememberCoroutineScope()
    val logs = remember { mutableStateListOf<String>() }
    var running by remember { mutableStateOf(false) }

    val server = remember(rootPath) {
        WifiHttpServer(File(rootPath), port = 8080) { msg ->
            logs.add(0, msg)
            if (logs.size > 50) logs.removeAt(logs.lastIndex)
        }
    }
    DisposableEffect(server) {
        onDispose { server.stop() }
    }

    val url = remember(running) { server.getUrl() }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("WiFi File Sharing (HTTP)", style = MaterialTheme.typography.titleMedium)
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.activePaneBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.Wifi,
                            contentDescription = null,
                            tint = if (running) TintSuccess else colors.textSecondary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            if (running) "Server Active on LAN" else "Server Stopped",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (running) TintSuccess else colors.textPrimary
                        )
                        Text(
                            url,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent
                        )
                        Text("Sharing: $rootPath", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Spacer(modifier = Modifier.height(12.dp))
                        if (running) {
                            MatrixVisualBadge(data = url, modifier = Modifier.size(132.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("TwinTree URL", url))
                                    onToast("URL copied")
                                }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy URL")
                                }
                                OutlinedButton(onClick = {
                                    val i = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, url)
                                    }
                                    context.startActivity(Intent.createChooser(i, "Share server URL"))
                                }) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (running) { server.stop(); running = false }
                                else { running = server.start(scope) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = if (running) TintDanger else colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (running) "Stop Server" else "Start WiFi Server")
                        }
                    }
                }
            }

            Text("Activity log", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp))
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                items(logs) { line ->
                    Text(line, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun MatrixVisualBadge(data: String, modifier: Modifier = Modifier) {
    val hash = remember(data) { MessageDigest.getInstance("SHA-256").digest(data.toByteArray()) }
    Box(
        modifier = modifier
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grid = 15
            val cell = size.width / grid
            fun finder(ox: Int, oy: Int) {
                drawRect(Color.Black, Offset(ox * cell, oy * cell), Size(5 * cell, 5 * cell))
                drawRect(Color.White, Offset((ox + 1) * cell, (oy + 1) * cell), Size(3 * cell, 3 * cell))
                drawRect(Color.Black, Offset((ox + 2) * cell, (oy + 2) * cell), Size(cell, cell))
            }
            finder(0, 0)
            finder(grid - 5, 0)
            finder(0, grid - 5)
            for (y in 0 until grid) {
                for (x in 0 until grid) {
                    val inCorner = (x < 6 && y < 6) || (x >= grid - 6 && y < 6) || (x < 6 && y >= grid - 6)
                    if (!inCorner) {
                        val bit = (hash[(x * grid + y) % hash.size].toInt() and (1 shl ((x + y) % 8))) != 0
                        if (bit) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell, cell))
                    }
                }
            }
        }
    }
}
