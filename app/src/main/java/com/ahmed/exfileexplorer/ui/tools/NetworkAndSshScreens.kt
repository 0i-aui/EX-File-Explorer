package com.ahmed.exfileexplorer.ui.tools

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.exfileexplorer.data.db.ServerEntity
import com.ahmed.exfileexplorer.data.fs.DiscoveredHost
import com.ahmed.exfileexplorer.data.fs.NetworkClients
import com.ahmed.exfileexplorer.data.fs.SftpClient
import com.ahmed.exfileexplorer.data.fs.SftpHostCheckResult
import com.ahmed.exfileexplorer.data.model.ProtocolType
import com.ahmed.exfileexplorer.ui.theme.JetBrainsMono
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.TintDanger
import com.ahmed.exfileexplorer.ui.theme.TintWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ServerManagerScreen(
    servers: List<ServerEntity>,
    filterCategory: String?,
    onSaveServer: (
        id: Long, name: String, protocol: String, host: String, port: Int,
        username: String, password: String, startDir: String,
        authMethod: String, privateKey: String, passphrase: String
    ) -> Unit,
    onDeleteServer: (Long) -> Unit,
    onUpdateFingerprint: (Long, String) -> Unit,
    onBrowseServer: (ServerEntity, passwordOverride: String?) -> Unit,
    onOpenTerminal: (Long) -> Unit,
    onOpenCloudOAuth: () -> Unit,
    onClose: () -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    val scope = rememberCoroutineScope()
    var activeFilter by remember { mutableStateOf(filterCategory ?: "all") }
    var editingServer by remember { mutableStateOf<ServerEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var discovered by remember { mutableStateOf<List<DiscoveredHost>>(emptyList()) }
    var verifyingHost by remember { mutableStateOf(false) }
    var hostCheckDialog by remember { mutableStateOf<Triple<ServerEntity, SftpHostCheckResult, Boolean>?>(null) } // Boolean = openTerminal
    var promptPasswordFor by remember { mutableStateOf<ServerEntity?>(null) }

    val filtered = remember(servers, activeFilter) {
        if (activeFilter == "all") servers
        else servers.filter { srv ->
            ProtocolType.entries.find { it.name == srv.protocol }?.category == activeFilter
        }
    }

    val title = when (activeFilter) {
        "sftp" -> "SSH / SFTP Connections"
        "ftp" -> "FTP / FTPS Servers"
        "lan" -> "LAN / SMB Shares"
        "cloud" -> "Web Storage & Cloud"
        "dlna" -> "DLNA / UPnP Media"
        else -> "Network & Cloud"
    }

    fun startSftpConnect(srv: ServerEntity, openTerminal: Boolean) {
        verifyingHost = true
        scope.launch {
            val res = SftpClient.inspectHostKey(srv)
            verifyingHost = false
            res.onSuccess { check ->
                when (check) {
                    is SftpHostCheckResult.Trusted -> {
                        if (openTerminal) onOpenTerminal(srv.id) else onBrowseServer(srv, null)
                    }
                    else -> hostCheckDialog = Triple(srv, check, openTerminal)
                }
            }.onFailure {
                onToast("SSH handshake failed: ${it.message}")
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { editingServer = null; showAddDialog = true }) {
                Icon(Icons.Outlined.Add, contentDescription = "Add connection")
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (activeFilter == "lan" || activeFilter == "dlna" || activeFilter == "all") {
                    IconButton(onClick = {
                        scanning = true
                        scope.launch {
                            discovered = if (activeFilter == "dlna") NetworkClients.discoverDlnaServers()
                            else NetworkClients.scanLanSmb()
                            scanning = false
                            onToast("Found ${discovered.size} host(s)")
                        }
                    }) {
                        Icon(Icons.Outlined.Radar, contentDescription = "Scan network")
                    }
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val cats = listOf("all" to "All", "sftp" to "SFTP", "ftp" to "FTP", "lan" to "LAN/SMB", "cloud" to "Cloud", "dlna" to "DLNA")
                items(cats) { (key, label) ->
                    FilterChip(selected = activeFilter == key, onClick = { activeFilter = key }, label = { Text(label) })
                }
            }

            if (activeFilter == "cloud") {
                OutlinedButton(
                    onClick = onOpenCloudOAuth,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Configure Drive / Dropbox / OneDrive OAuth Keys")
                }
            }

            if (scanning || verifyingHost) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(if (verifyingHost) "Verifying real SSH host key…" else "Scanning local network…", style = MaterialTheme.typography.bodyMedium)
                }
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                if (discovered.isNotEmpty()) {
                    item {
                        Text("Discovered on LAN", style = MaterialTheme.typography.labelLarge, color = colors.accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                    items(discovered) { host ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSaveServer(
                                        0L,
                                        host.label,
                                        if (host.service.contains("DLNA")) ProtocolType.DLNA.name else ProtocolType.SMB.name,
                                        host.address,
                                        if (host.service.contains("DLNA")) 1900 else 445,
                                        "", "", "Public", "prompt", "", ""
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Radar, contentDescription = null, tint = colors.accent)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(host.label, style = MaterialTheme.typography.bodyLarge)
                                Text("${host.address} • ${host.service}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            Text("Add", color = colors.accent, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
                }

                if (filtered.isEmpty()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.Cloud, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No saved connections yet", style = MaterialTheme.typography.titleMedium)
                            Text("Tap + to add real SFTP, FTP/FTPS, or SMB2/3 servers. Credentials & OpenSSH keys are encrypted via Android Keystore.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { srv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when (srv.protocol) {
                                        ProtocolType.SFTP.name -> startSftpConnect(srv, openTerminal = false)
                                        ProtocolType.FTP.name, ProtocolType.FTPS.name, ProtocolType.SMB.name -> {
                                            if (srv.authMethod == "prompt") promptPasswordFor = srv
                                            else onBrowseServer(srv, null)
                                        }
                                        else -> onOpenCloudOAuth()
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (srv.protocol == ProtocolType.SFTP.name) Icons.Outlined.Terminal else Icons.Outlined.Storage,
                                contentDescription = null,
                                tint = colors.accent
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(srv.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${srv.protocol} • ${srv.username.ifBlank { "guest" }}@${srv.host}:${srv.port} • ${srv.authMethod}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (srv.knownHostFingerprint.isNotBlank()) {
                                    Text("Trusted key: ${srv.knownHostFingerprint.take(24)}…", style = MaterialTheme.typography.labelSmall, color = colors.accent)
                                }
                            }
                            if (srv.protocol == ProtocolType.SFTP.name) {
                                IconButton(onClick = { startSftpConnect(srv, openTerminal = true) }) {
                                    Icon(Icons.Outlined.Terminal, contentDescription = "Open SSH terminal", tint = colors.accent)
                                }
                            }
                            IconButton(onClick = { editingServer = srv; showAddDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit server")
                            }
                            IconButton(onClick = { onDeleteServer(srv.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete server", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        HorizontalDivider(color = colors.border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddOrEditServerDialog(
            existing = editingServer,
            initialCategory = activeFilter,
            onSave = { id, n, p, h, port, u, pw, dir, auth, key, pp ->
                onSaveServer(id, n, p, h, port, u, pw, dir, auth, key, pp)
                showAddDialog = false
                editingServer = null
            },
            onDismiss = { showAddDialog = false; editingServer = null }
        )
    }

    hostCheckDialog?.let { (srv, result, openTerm) ->
        val (titleText, bodyText, fpToTrust, isMismatch) = when (result) {
            is SftpHostCheckResult.UntrustedNewHost -> HostDialogData(
                "Verify New SSH Host Key",
                "Server: ${srv.host}:${srv.port}\nKey Type: ${result.keyType}\n\nSHA-256 Fingerprint:\n${result.sha256Fingerprint}\n\nDo you trust this host key for future connections?",
                result.sha256Fingerprint,
                false
            )
            is SftpHostCheckResult.KeyMismatch -> HostDialogData(
                "⚠ WARNING: HOST KEY CHANGED",
                "The SSH host key for ${srv.host}:${srv.port} DOES NOT MATCH the previously trusted key!\n\nExpected:\n${result.expectedFingerprint}\n\nReceived (${result.keyType}):\n${result.actualFingerprint}\n\nThis could indicate a man-in-the-middle attack or a reinstalled server.",
                result.actualFingerprint,
                true
            )
            else -> HostDialogData("Trusted", "", "", false)
        }
        AlertDialog(
            onDismissRequest = { hostCheckDialog = null },
            title = { Text(titleText, color = if (isMismatch) TintDanger else colors.textPrimary) },
            text = { Text(bodyText, fontFamily = JetBrainsMono, fontSize = 11.sp) },
            confirmButton = {
                Button(onClick = {
                    onUpdateFingerprint(srv.id, fpToTrust)
                    val updated = srv.copy(knownHostFingerprint = fpToTrust)
                    hostCheckDialog = null
                    if (openTerm) onOpenTerminal(updated.id) else onBrowseServer(updated, null)
                }) { Text(if (isMismatch) "Replace & Connect" else "Trust & Connect") }
            },
            dismissButton = { TextButton(onClick = { hostCheckDialog = null }) { Text("Abort") } }
        )
    }

    promptPasswordFor?.let { srv ->
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { promptPasswordFor = null },
            title = { Text("Connect to ${srv.name}") },
            text = {
                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it },
                    label = { Text("Password for ${srv.username.ifBlank { "guest" }}") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { promptPasswordFor = null; onBrowseServer(srv, pw) }) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { promptPasswordFor = null }) { Text("Cancel") } }
        )
    }
}

private data class HostDialogData(val title: String, val body: String, val fp: String, val mismatch: Boolean)

@Composable
private fun AddOrEditServerDialog(
    existing: ServerEntity?,
    initialCategory: String,
    onSave: (Long, String, String, String, Int, String, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val defaultProto = existing?.let { e -> ProtocolType.entries.find { it.name == e.protocol } }
        ?: ProtocolType.entries.firstOrNull { it.category == initialCategory }
        ?: ProtocolType.SFTP
    var protocol by remember { mutableStateOf(defaultProto) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var host by remember { mutableStateOf(existing?.host.orEmpty()) }
    var portText by remember { mutableStateOf((existing?.port ?: defaultProto.defaultPort).toString()) }
    var username by remember { mutableStateOf(existing?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var startDir by remember { mutableStateOf(existing?.startDirectory ?: if (defaultProto == ProtocolType.SMB) "Public" else "/") }
    var authMethod by remember { mutableStateOf(existing?.authMethod ?: "password") }
    var privateKeyPem by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }

    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            privateKeyPem = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            authMethod = "key"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Connection" else "Edit Connection") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(ProtocolType.SFTP, ProtocolType.FTP, ProtocolType.FTPS, ProtocolType.SMB, ProtocolType.WEBDAV)) { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p; portText = p.defaultPort.toString() },
                            label = { Text(p.label, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = portText, onValueChange = { portText = it.filter(Char::isDigit) }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(0.32f))
                    OutlinedTextField(
                        value = startDir,
                        onValueChange = { startDir = it },
                        label = { Text(if (protocol == ProtocolType.SMB) "Share name" else "Start dir") },
                        singleLine = true,
                        modifier = Modifier.weight(0.68f)
                    )
                }
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = authMethod == "password", onClick = { authMethod = "password" }, label = { Text("Password", fontSize = 11.sp) })
                    FilterChip(selected = authMethod == "prompt", onClick = { authMethod = "prompt" }, label = { Text("Prompt", fontSize = 11.sp) })
                    if (protocol == ProtocolType.SFTP) {
                        FilterChip(selected = authMethod == "key", onClick = { authMethod = "key" }, label = { Text("SSH Key", fontSize = 11.sp) })
                    }
                }
                if (authMethod == "password") {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (existing == null) "Password (Keystore encrypted)" else "New password (leave blank to keep)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (protocol == ProtocolType.SFTP && authMethod == "key") {
                    OutlinedButton(onClick = { keyPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (privateKeyPem.isBlank()) "Pick RSA / Ed25519 OpenSSH Key" else "Key loaded (${privateKeyPem.length} chars)")
                    }
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Key passphrase (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = host.isNotBlank(),
                onClick = {
                    onSave(existing?.id ?: 0L, name, protocol.name, host, portText.toIntOrNull() ?: protocol.defaultPort, username, password, startDir, authMethod, privateKeyPem, passphrase)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Real interactive SSH PTY terminal powered by mwiede/jsch ChannelShell.
 */
@Composable
fun SshTerminalScreen(server: ServerEntity?, onClose: () -> Unit) {
    BackHandler { onClose() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val lines = remember { mutableStateListOf<String>() }
    var command by remember { mutableStateOf("") }
    var ctrlArmed by remember { mutableStateOf(false) }
    var shell by remember { mutableStateOf<SftpClient.LiveShellSession?>(null) }

    DisposableEffect(Unit) {
        onDispose { shell?.close() }
    }

    LaunchedEffect(server?.id) {
        if (server == null) return@LaunchedEffect
        lines.add("Connecting SSH shell to ${server.username}@${server.host}:${server.port}…")
        val res = SftpClient.openShellSession(server)
        res.onSuccess { live ->
            shell = live
            lines.add("Connected. Real PTY shell active.")
            scope.launch {
                live.outputFlow().collect { chunk ->
                    val cleaned = chunk.replace(Regex("\u001B\\[[;\\d]*[ -/]*[@-~]"), "")
                    cleaned.split('\n').forEach { part ->
                        if (part.isNotBlank()) lines.add(part.trimEnd('\r'))
                    }
                    if (lines.size > 400) repeat(lines.size - 400) { lines.removeAt(0) }
                    if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
                }
            }
        }.onFailure {
            lines.add("SSH shell failed: ${it.message}")
        }
    }

    Surface(color = Color(0xFF0A0D12), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF131922)).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { shell?.close(); onClose() }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Text("SSH: ${server?.name ?: "Disconnected"}", color = Color.White, style = MaterialTheme.typography.titleSmall)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(lines) { line ->
                    Text(line, fontFamily = JetBrainsMono, fontSize = 11.5.sp, color = Color(0xFFB8F2B0))
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF131922)).padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("Ctrl", "Esc", "Tab", "←", "↑", "↓", "→").forEach { key ->
                    FilterChip(
                        selected = key == "Ctrl" && ctrlArmed,
                        onClick = {
                            if (key == "Ctrl") ctrlArmed = !ctrlArmed
                            else {
                                val seq = when (key) {
                                    "Esc" -> "\u001B"
                                    "Tab" -> "\t"
                                    "↑" -> "\u001B[A"
                                    "↓" -> "\u001B[B"
                                    "→" -> "\u001B[C"
                                    "←" -> "\u001B[D"
                                    else -> key
                                }
                                scope.launch(Dispatchers.IO) { shell?.sendText(seq) }
                                ctrlArmed = false
                            }
                        },
                        label = { Text(key, fontFamily = JetBrainsMono, fontSize = 11.sp) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF0F141C)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    placeholder = { Text("Type command…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(onClick = {
                    val text = command
                    if (ctrlArmed && text.length == 1) {
                        val ctrlChar = (text[0].uppercaseChar().code - 64).toChar().toString()
                        scope.launch(Dispatchers.IO) { shell?.sendText(ctrlChar) }
                        ctrlArmed = false
                    } else {
                        scope.launch(Dispatchers.IO) { shell?.sendText("$text\n") }
                    }
                    command = ""
                }) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send command", tint = Color(0xFF5B9DFF))
                }
            }
        }
    }
}
