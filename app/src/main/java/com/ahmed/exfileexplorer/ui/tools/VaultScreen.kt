package com.ahmed.exfileexplorer.ui.tools

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahmed.exfileexplorer.data.db.KeystoreCrypto
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@Composable
fun VaultScreen(
    storedVerifier: String?,
    exportDirPath: String,
    onSaveVerifier: (String) -> Unit,
    onClose: () -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val colors = LocalTwinTreeColors.current
    val scope = rememberCoroutineScope()
    val vaultDir = remember { File(context.filesDir, "vault_aes256").apply { mkdirs() } }

    var passwordInput by remember { mutableStateOf("") }
    var unlockedPassword by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var vaultFiles by remember { mutableStateOf(vaultDir.listFiles()?.toList() ?: emptyList()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val pw = unlockedPassword ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else "secret_${System.currentTimeMillis()}"
            } ?: "secret_${System.currentTimeMillis()}"
            withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { inp ->
                    val out = File(vaultDir, "$name.ttvault")
                    FileOutputStream(out).use { fos -> KeystoreCrypto.encryptStream(pw, inp, fos) }
                }
            }
            vaultFiles = vaultDir.listFiles()?.toList() ?: emptyList()
            onToast("Encrypted $name (AES-256-GCM)")
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Encrypted Vault (AES-256)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (unlockedPassword != null) {
                    IconButton(onClick = { unlockedPassword = null; passwordInput = "" }) {
                        Icon(Icons.Outlined.Lock, contentDescription = "Lock vault")
                    }
                }
            }

            if (unlockedPassword == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.EnhancedEncryption, contentDescription = null, tint = colors.accent, modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        if (storedVerifier == null) "Create Vault Master Password" else "Unlock Vault",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "Files are encrypted locally with AES-256-GCM and PBKDF2-SHA256.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it; errorMsg = null },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            if (passwordInput.length < 4) {
                                errorMsg = "Use at least 4 characters"
                                return@Button
                            }
                            if (storedVerifier == null) {
                                onSaveVerifier(KeystoreCrypto.hashPasswordVerifier(passwordInput))
                                unlockedPassword = passwordInput
                                onToast("Vault initialized")
                            } else if (KeystoreCrypto.verifyPassword(passwordInput, storedVerifier)) {
                                unlockedPassword = passwordInput
                            } else {
                                errorMsg = "Incorrect password"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (storedVerifier == null) "Create & Unlock" else "Unlock")
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${vaultFiles.size} encrypted file(s)", style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = { picker.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Encrypt File")
                        }
                    }
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(vaultFiles, key = { it.absolutePath }) { encFile ->
                            val cleanName = encFile.name.removeSuffix(".ttvault")
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cleanName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(FormatUtils.formatBytes(encFile.length()), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                IconButton(onClick = {
                                    val pw = unlockedPassword ?: return@IconButton
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val out = FormatUtils.uniqueChildFile(File(exportDirPath), cleanName)
                                                FileInputStream(encFile).use { inp ->
                                                    FileOutputStream(out).use { fos -> KeystoreCrypto.decryptStream(pw, inp, fos) }
                                                }
                                                true
                                            }.getOrDefault(false)
                                        }
                                        onToast(if (ok) "Decrypted to $cleanName" else "Decrypt failed")
                                    }
                                }) {
                                    Icon(Icons.Outlined.LockOpen, contentDescription = "Decrypt & export")
                                }
                                IconButton(onClick = {
                                    encFile.delete()
                                    vaultFiles = vaultDir.listFiles()?.toList() ?: emptyList()
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
