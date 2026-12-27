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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ahmed.exfileexplorer.data.fs.LocalFileProvider
import com.ahmed.exfileexplorer.data.model.AppSettings
import com.ahmed.exfileexplorer.data.model.RootEntryType
import com.ahmed.exfileexplorer.ui.theme.AccentPreset
import com.ahmed.exfileexplorer.ui.theme.AppThemeMode
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.TintWarning

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateTheme: (String) -> Unit,
    onUpdateAccent: (String) -> Unit,
    onUpdateLanguage: (String) -> Unit,
    onUpdateFontScale: (Float) -> Unit,
    onUpdateIconSize: (Int) -> Unit,
    onUpdateRowDensity: (Int) -> Unit,
    onUpdateShowHidden: (Boolean) -> Unit,
    onUpdateShowClipboard: (Boolean) -> Unit,
    onUpdateVolumeScroll: (Boolean) -> Unit,
    onUpdateHiddenRoots: (Set<String>) -> Unit,
    onUpdateRootMode: (Boolean) -> Unit,
    onSetAppLockPin: (String?) -> Unit,
    onOpenButtonBarConfig: () -> Unit,
    onOpenStoragePerms: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var showPinDialog by remember { mutableStateOf(false) }
    var showRootHideDialog by remember { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Settings", style = MaterialTheme.typography.titleMedium)
            }

            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { SectionHeader("Appearance") }
                item {
                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode.name,
                                onClick = { onUpdateTheme(mode.name) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
                item {
                    Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                        items(AccentPreset.entries) { preset ->
                            val selected = settings.accentKey == preset.key
                            val swatch = if (colors.isDark) preset.darkPrimary else preset.lightPrimary
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(if (selected) 3.dp else 1.dp, if (selected) colors.textPrimary else colors.border, CircleShape)
                                    .clickable { onUpdateAccent(preset.key) }
                            )
                        }
                    }
                }
                item {
                    Text("Language & Direction", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = settings.languageCode == "en", onClick = { onUpdateLanguage("en") }, label = { Text("English (LTR)") })
                        FilterChip(selected = settings.languageCode == "ar", onClick = { onUpdateLanguage("ar") }, label = { Text("العربية (RTL)") })
                    }
                }
                item {
                    Text("Font scale: ${String.format("%.2f×", settings.fontScale)}", style = MaterialTheme.typography.labelLarge)
                    Slider(value = settings.fontScale, onValueChange = onUpdateFontScale, valueRange = 0.85f..1.35f)
                }
                item {
                    Text("Icon size: ${settings.iconSizeDp}dp", style = MaterialTheme.typography.labelLarge)
                    Slider(value = settings.iconSizeDp.toFloat(), onValueChange = { onUpdateIconSize(it.toInt()) }, valueRange = 22f..38f)
                }
                item {
                    Text("Row density", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Compact", 1 to "Normal", 2 to "Comfortable").forEach { (id, label) ->
                            FilterChip(selected = settings.rowDensity == id, onClick = { onUpdateRowDensity(id) }, label = { Text(label) })
                        }
                    }
                }

                item { HorizontalDivider(); SectionHeader("Browsing & Workflow") }
                item { ToggleRow("Show hidden files (dotfiles)", settings.showHiddenFiles, onUpdateShowHidden) }
                item { ToggleRow("Show clipboard bottom toolbar", settings.showClipboardBar, onUpdateShowClipboard) }
                item { ToggleRow("Volume keys scroll file list", settings.volumeKeyScroll, onUpdateVolumeScroll) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenButtonBarConfig, modifier = Modifier.weight(1f)) { Text("Center Bar") }
                        OutlinedButton(onClick = { showRootHideDialog = true }, modifier = Modifier.weight(1f)) { Text("Root List") }
                    }
                }
                item {
                    OutlinedButton(onClick = onOpenStoragePerms, modifier = Modifier.fillMaxWidth()) {
                        Text("Storage Permissions & SAF Setup")
                    }
                }

                item { HorizontalDivider(); SectionHeader("Security & Power User") }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Lock (PIN)", style = MaterialTheme.typography.bodyLarge)
                            Text(if (settings.appLockEnabled) "Enabled" else "Off", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                        if (settings.appLockEnabled) {
                            TextButton(onClick = { onSetAppLockPin(null) }) { Text("Disable") }
                        } else {
                            OutlinedButton(onClick = { showPinDialog = true }) { Text("Set PIN") }
                        }
                    }
                }
                item {
                    val rooted = remember { LocalFileProvider.isDeviceRooted() }
                    Column {
                        ToggleRow("Root Mode (advanced)", settings.rootModeEnabled) { onUpdateRootMode(it) }
                        Text(
                            if (rooted) "Root binary detected. Modifying /system can brick your device."
                            else "No root binary detected on this device; Root mode stays read-only.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (rooted) TintWarning else colors.textSecondary
                        )
                    }
                }

                item { HorizontalDivider(); SectionHeader("Keyboard & D-Pad Shortcuts") }
                item {
                    Text(
                        "• Volume Up/Down: Move row highlight\n• Left/Right swipe: Switch active pane\n• Long-press center button: Alternate action\n• Tap edge checkbox: Multi-select (cascades to children)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                item {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "TwinTree • No ads, no analytics, no tracking. All features unlocked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accent,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }
            }
        }
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    label = { Text("4–8 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(enabled = pin.length >= 4, onClick = { onSetAppLockPin(pin); showPinDialog = false }) { Text("Enable") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRootHideDialog) {
        AlertDialog(
            onDismissRequest = { showRootHideDialog = false },
            title = { Text("Visible Root Entries") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(RootEntryType.entries) { entry ->
                        val visible = entry.id !in settings.hiddenRootIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = if (visible) settings.hiddenRootIds + entry.id else settings.hiddenRootIds - entry.id
                                    onUpdateHiddenRoots(next)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = visible,
                                onCheckedChange = {
                                    val next = if (visible) settings.hiddenRootIds + entry.id else settings.hiddenRootIds - entry.id
                                    onUpdateHiddenRoots(next)
                                }
                            )
                            Text(entry.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showRootHideDialog = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LocalTwinTreeColors.current.accent, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
