package com.ahmed.exfileexplorer.ui.viewers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.ui.theme.JetBrainsMono
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

@Composable
fun TextEditorScreen(
    item: FileItem,
    onClose: () -> Unit,
    onToast: (String) -> Unit,
    onSavedFile: ((File) -> Unit)? = null
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    val scope = rememberCoroutineScope()
    val encodings = listOf("UTF-8", "ISO-8859-1", "UTF-16", "windows-1256")
    var encoding by remember { mutableStateOf("UTF-8") }
    var encMenu by remember { mutableStateOf(false) }
    var content by remember { mutableStateOf("") }
    var dirty by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    LaunchedEffect(item.path, encoding) {
        content = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(item.path)
                val bytes = f.readBytes().take(512 * 1024).toByteArray()
                String(bytes, Charset.forName(encoding))
            }.getOrElse { "Could not read file: ${it.message}" }
        }
        dirty = false
    }

    val lines = remember(content) { content.split('\n') }
    val matchCount = remember(content, searchQuery) {
        if (searchQuery.isBlank()) 0 else Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE).findAll(content).count()
    }

    Surface(color = colors.activePaneBg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name + if (dirty) " •" else "",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("${lines.size} lines  •  $encoding", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
                Box {
                    TextButton(onClick = { encMenu = true }) { Text(encoding, fontSize = 11.sp) }
                    DropdownMenu(expanded = encMenu, onDismissRequest = { encMenu = false }) {
                        encodings.forEach { enc ->
                            DropdownMenuItem(text = { Text(enc) }, onClick = { encoding = enc; encMenu = false })
                        }
                    }
                }
                IconButton(onClick = { showSearch = !showSearch }) {
                    Icon(Icons.Outlined.Search, contentDescription = "Find in file")
                }
                IconButton(
                    enabled = dirty,
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    File(item.path).writeText(content, Charset.forName(encoding))
                                    true
                                }.getOrDefault(false)
                            }
                            if (ok) {
                                dirty = false
                                onToast("Saved ${item.name}")
                                onSavedFile?.invoke(File(item.path))
                            }
                            else onToast("Save failed (read-only file)")
                        }
                    }
                ) {
                    Icon(
                        Icons.Outlined.Save,
                        contentDescription = "Save",
                        tint = if (dirty) colors.accent else colors.textSecondary
                    )
                }
            }

            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search text…") },
                    trailingIcon = { Text("$matchCount", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 8.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 8.dp)
            ) {
                // Line number gutter
                Column(
                    modifier = Modifier
                        .background(colors.inactivePaneBg)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    val gutterText = remember(lines.size) { (1..lines.size.coerceAtLeast(1)).joinToString("\n") }
                    Text(
                        text = gutterText,
                        style = TextStyle(fontFamily = JetBrainsMono, fontSize = 12.sp, lineHeight = 19.sp),
                        color = colors.textSecondary.copy(alpha = 0.65f)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = content,
                    onValueChange = { content = it; dirty = true },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = colors.textPrimary
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
            }
        }
    }
}
