package com.example.ui.tools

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.DeleteOutline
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
import com.example.data.db.KeystoreCrypto
import com.example.data.db.ServerEntity
import com.example.data.fs.DiscoveredHost
import com.example.data.fs.NetworkClients
import com.example.data.model.ProtocolType
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTwinTreeColors
import com.example.ui.theme.TintWarning
import kotlinx.coroutines.launch

@Composable
fun ServerManagerScreen(
    servers: List<ServerEntity>,
    filterCategory: String?,
    onSaveServer: (
        name: String, protocol: String, host: String, port: Int,
        username: String, password: String, startDir: String,
        authMethod: String, privateKey: String, passphrase: String
    ) -> Unit,
    onDeleteServer: (Long) -> Unit,
    onUpdateFingerprint: (Long, String) -> Unit,
    onOpenTerminal: (Long) -> Unit,
    onClose: () -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    val scope = rememberCoroutineScope()
    var activeFilter by remember { mutableStateOf(filterCategory ?: "all") }
    var showAddDialog by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var discovered by remember { mutableStateOf<List<DiscoveredHost>>(emptyList()) }
    var verifyDialog by remember { mutableStateOf<Triple<ServerEntity, String, String>?>(null) }
    var ftpResultDialog by remember { mutableStateOf<Pair<String, List<String>>?>(null) }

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

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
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

            if (scanning) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Scanning local network…", style = MaterialTheme.typography.bodyMedium)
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
                                        host.label,
                                        if (host.service.contains("DLNA")) ProtocolType.DLNA.name else ProtocolType.SMB.name,
                                        host.address,
                                        if (host.service.contains("DLNA")) 1900 else 445,
                                        "", "", "/", "prompt", "", ""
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
                            Text("Tap + to add SFTP, FTP/FTPS, SMB, WebDAV, Google Drive, Dropbox, OneDrive, Box, or MEGA.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { srv ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when (srv.protocol) {
                                        ProtocolType.SFTP.name -> {
                                            scope.launch {
                                                val res = NetworkClients.probeSshServer(srv.host, srv.port)
                                                res.onSuccess { (banner, fp) ->
                                                    verifyDialog = Triple(srv, banner, fp)
                                                }.onFailure {
                                                    onToast("SSH probe failed: ${it.message}")
                                                }
                                            }
                                        }
                                        ProtocolType.FTP.name, ProtocolType.FTPS.name -> {
                                            scope.launch {
                                                val pw = KeystoreCrypto.decryptString(srv.encryptedPassword)
                                                val res = NetworkClients.testFtpList(srv.host, srv.port, srv.username, pw, srv.startDirectory)
                                                res.onSuccess { lines -> ftpResultDialog = srv.name to lines }
                                                    .onFailure { onToast("FTP failed: ${it.message}") }
                                            }
                                        }
                                        else -> onToast("Saved ${srv.protocol} profile (${srv.host}) — credentials encrypted via Android Keystore")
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
                                    "${srv.protocol} • ${srv.username.ifBlank { "anon" }}@${srv.host}:${srv.port} • ${srv.authMethod}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (srv.protocol == ProtocolType.SFTP.name) {
                                IconButton(onClick = { onOpenTerminal(srv.id) }) {
                                    Icon(Icons.Outlined.Terminal, contentDescription = "Open SSH terminal", tint = colors.accent)
                                }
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
        AddServerDialog(
            initialCategory = activeFilter,
            onSave = { n, p, h, port, u, pw, dir, auth, key, pp ->
                onSaveServer(n, p, h, port, u, pw, dir, auth, key, pp)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    verifyDialog?.let { (srv, banner, fp) ->
        val changed = srv.knownHostFingerprint.isNotEmpty() && srv.knownHostFingerprint != fp
        AlertDialog(
            onDismissRequest = { verifyDialog = null },
            title = { Text(if (changed) "WARNING: Host Key Changed!" else "Verify Host Fingerprint") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${srv.host}:${srv.port}", fontWeight = FontWeight.Bold)
                    Text("Banner: $banner", fontFamily = JetBrainsMono, fontSize = 11.sp)
                    Text("Fingerprint:\n$fp", fontFamily = JetBrainsMono, fontSize = 11.sp, color = if (changed) TintWarning else colors.accent)
                    if (changed) {
                        Text("This server's key differs from the previously trusted fingerprint. Only proceed if you expect this change.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateFingerprint(srv.id, fp)
                    verifyDialog = null
                    onOpenTerminal(srv.id)
                }) { Text("Trust & Open Terminal") }
            },
            dismissButton = { TextButton(onClick = { verifyDialog = null }) { Text("Cancel") } }
        )
    }

    ftpResultDialog?.let { (name, lines) ->
        AlertDialog(
            onDismissRequest = { ftpResultDialog = null },
            title = { Text("FTP Listing: $name") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    lines.ifEmpty { listOf("Empty directory") }.forEach {
                        Text(it, fontFamily = JetBrainsMono, fontSize = 11.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { ftpResultDialog = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun AddServerDialog(
    initialCategory: String,
    onSave: (String, String, String, Int, String, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val defaultProto = ProtocolType.entries.firstOrNull { it.category == initialCategory } ?: ProtocolType.SFTP
    var protocol by remember { mutableStateOf(defaultProto) }
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf(defaultProto.defaultPort.toString()) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var startDir by remember { mutableStateOf("/") }
    var authMethod by remember { mutableStateOf("password") }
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
        title = { Text("Add Connection") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProtocolType.entries) { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p; portText = p.defaultPort.toString() },
                            label = { Text(p.label, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP / Endpoint") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = portText, onValueChange = { portText = it.filter(Char::isDigit) }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(0.35f))
                    OutlinedTextField(value = startDir, onValueChange = { startDir = it }, label = { Text("Start dir") }, singleLine = true, modifier = Modifier.weight(0.65f))
                }
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password (Keystore encrypted)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                if (protocol == ProtocolType.SFTP) {
                    OutlinedButton(onClick = { keyPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (privateKeyPem.isBlank()) "Import OpenSSH Private Key (RSA/Ed25519)" else "Private key loaded (${privateKeyPem.length} chars)")
                    }
                    if (privateKeyPem.isNotBlank()) {
                        OutlinedTextField(value = passphrase, onValueChange = { passphrase = it }, label = { Text("Key passphrase (optional)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = host.isNotBlank(),
                onClick = {
                    onSave(name, protocol.name, host, portText.toIntOrNull() ?: protocol.defaultPort, username, password, startDir, authMethod, privateKeyPem, passphrase)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SshTerminalScreen(server: ServerEntity?, onClose: () -> Unit) {
    BackHandler { onClose() }
    val scope = rememberCoroutineScope()
    val transcript = remember { mutableStateListOf<String>() }
    var command by remember { mutableStateOf("") }
    var ctrlArmed by remember { mutableStateOf(false) }

    LaunchedEffect(server?.id) {
        if (server == null) return@LaunchedEffect
        transcript.add("TwinTree SSH Terminal — ${server.username}@${server.host}:${server.port}")
        transcript.add("Auth mode: ${server.authMethod} (stored encrypted in Android Keystore)")
        val res = NetworkClients.probeSshServer(server.host, server.port)
        res.onSuccess { (banner, fp) ->
            transcript.add("Connected TCP socket • Server banner: $banner")
            transcript.add("Host fingerprint: $fp")
            transcript.add("Note: Full interactive SSH2 channel negotiation requires an external SSH2 transport plugin; use extra keys below to draft commands.")
        }.onFailure {
            transcript.add("Connection failed: ${it.message}")
        }
    }

    Surface(color = Color(0xFF0A0D12), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF131922)).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White) }
                Text("SSH: ${server?.name ?: "Disconnected"}", color = Color.White, style = MaterialTheme.typography.titleSmall)
            }
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(transcript) { line ->
                    Text(line, fontFamily = JetBrainsMono, fontSize = 12.sp, color = Color(0xFFB8F2B0))
                }
            }
            // Extra key bar: Ctrl, Esc, Tab, Arrows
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
                                transcript.add("[KEY] ${if (ctrlArmed) "Ctrl+" else ""}$key")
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
                    placeholder = { Text("Enter command…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(onClick = {
                    val cmd = command.trim()
                    if (cmd.isNotEmpty()) {
                        transcript.add("$ $cmd")
                        if (cmd == "clear") transcript.clear()
                        else if (cmd == "probe" && server != null) {
                            scope.launch {
                                val r = NetworkClients.probeSshServer(server.host, server.port)
                                transcript.add(r.fold({ "Banner: ${it.first} (${it.second})" }, { "Error: ${it.message}" }))
                            }
                        }
                        command = ""
                    }
                }) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send command", tint = Color(0xFF5B9DFF))
                }
            }
        }
    }
}
