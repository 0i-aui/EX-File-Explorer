package com.ahmed.exfileexplorer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DonutSmall
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ahmed.exfileexplorer.data.model.AppSettings
import com.ahmed.exfileexplorer.data.model.CenterAction
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors

@Composable
fun TextInputDialog(
    title: String,
    initialValue: String = "",
    hint: String = "",
    confirmLabel: String = "OK",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text(hint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("text_input_field")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value) },
                enabled = value.isNotBlank(),
                modifier = Modifier.testTag("text_input_confirm")
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BatchRenameDialog(
    items: List<FileItem>,
    onConfirm: (prefix: String, suffix: String, startNum: Int, padDigits: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var prefix by remember { mutableStateOf("file_") }
    var suffix by remember { mutableStateOf("") }
    var startNumText by remember { mutableStateOf("1") }
    var padText by remember { mutableStateOf("3") }
    val startNum = startNumText.toIntOrNull() ?: 1
    val pad = (padText.toIntOrNull() ?: 3).coerceIn(1, 5)

    val preview = items.take(3).mapIndexed { i, item ->
        val ext = if (!item.isDirectory && item.extension.isNotEmpty()) ".${item.extension}" else ""
        val num = (startNum + i).toString().padStart(pad, '0')
        "${item.name} → $prefix$num$suffix$ext"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batch Rename (${items.size} items)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Prefix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = suffix, onValueChange = { suffix = it }, label = { Text("Suffix") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startNumText, onValueChange = { startNumText = it.filter(Char::isDigit) }, label = { Text("Start #") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = padText, onValueChange = { padText = it.filter(Char::isDigit) }, label = { Text("Digits") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                HorizontalDivider()
                Text("Preview:", style = MaterialTheme.typography.labelLarge)
                preview.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(prefix, suffix, startNum, pad) }) { Text("Rename All") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ButtonBarConfigDialog(
    currentIds: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val active = remember {
        mutableStateListOf<CenterAction>().apply {
            currentIds.mapNotNull { CenterAction.fromId(it) }.forEach { add(it) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Center Button Bar") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Add, remove, or reorder ribbon buttons. Each documents its long-press alternate action.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Active buttons", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                active.forEachIndexed { idx, action ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(action.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(action.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(action.altDescription, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            if (idx > 0) {
                                val item = active.removeAt(idx)
                                active.add(idx - 1, item)
                            }
                        }, enabled = idx > 0) {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            if (idx < active.lastIndex) {
                                val item = active.removeAt(idx)
                                active.add(idx + 1, item)
                            }
                        }, enabled = idx < active.lastIndex) {
                            Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { if (active.size > 1) active.removeAt(idx) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text("Available operations", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                CenterAction.entries.filter { it !in active }.forEach { action ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { active.add(action) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(action.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(action.label, style = MaterialTheme.typography.bodyMedium)
                            Text(action.altDescription, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Outlined.Add, contentDescription = "Add button", modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(active.map { it.id }) }) { Text("Save Bar") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    active.clear()
                    active.addAll(CenterAction.defaultBar)
                }) { Text("Reset") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun MoreMenuDialog(
    onAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("More Operations") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                MenuLine(Icons.Outlined.CreateNewFolder, "New folder") { onAction("new_folder") }
                MenuLine(Icons.Outlined.NoteAdd, "New file") { onAction("new_file") }
                MenuLine(Icons.Outlined.SwapHoriz, "Switch pane") { onAction("switch") }
                MenuLine(Icons.Outlined.SyncAlt, "Same folder (mirror target)") { onAction("same_folder") }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                MenuLine(Icons.Outlined.CheckBox, "Mark all") { onAction("mark_all") }
                MenuLine(Icons.Outlined.Flip, "Invert marking") { onAction("invert") }
                MenuLine(Icons.Outlined.CheckBox, "Unmark all") { onAction("unmark_all") }
                MenuLine(Icons.Outlined.Search, "Mark by pattern (e.g. *.jpg)") { onAction("mark_pattern") }
                MenuLine(Icons.Outlined.Search, "Mark newer than 24h") { onAction("mark_newer") }
                MenuLine(Icons.Outlined.Search, "Mark larger than 1 MB") { onAction("mark_larger") }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                MenuLine(Icons.Outlined.Search, "Recursive search") { onAction("search") }
                MenuLine(Icons.Outlined.PhotoLibrary, "Gallery view") { onAction("gallery") }
                MenuLine(Icons.Outlined.DonutSmall, "Disk Map (treemap)") { onAction("disk_map") }
                MenuLine(Icons.Outlined.StarOutline, "Favorites") { onAction("favorites") }
                MenuLine(Icons.Outlined.Tune, "Configure center button bar") { onAction("configure_bar") }
                MenuLine(Icons.Outlined.Settings, "Settings") { onAction("settings") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun MenuLine(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = LocalTwinTreeColors.current.accent)
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun QuickSettingsOverlay(
    settings: AppSettings,
    onToggleHidden: (Boolean) -> Unit,
    onToggleClipboard: (Boolean) -> Unit,
    onCycleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickToggle("Show hidden files", settings.showHiddenFiles, onToggleHidden)
                QuickToggle("Clipboard bottom toolbar", settings.showClipboardBar, onToggleClipboard)
                OutlinedButton(onClick = onCycleTheme, modifier = Modifier.fillMaxWidth()) {
                    Text("Theme: ${settings.themeMode}")
                }
                OutlinedButton(onClick = onToggleLanguage, modifier = Modifier.fillMaxWidth()) {
                    Text(if (settings.languageCode == "ar") "Language: العربية (RTL)" else "Language: English (LTR)")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onDismiss(); onOpenSettings() }) { Text("All Settings") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun QuickToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
