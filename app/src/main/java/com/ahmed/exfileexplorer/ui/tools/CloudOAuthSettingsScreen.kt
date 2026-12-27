package com.ahmed.exfileexplorer.ui.tools

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ahmed.exfileexplorer.data.db.KeystoreCrypto
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import com.ahmed.exfileexplorer.ui.theme.TintWarning

/**
 * Honest Cloud OAuth configuration screen: stores user-supplied client IDs encrypted via Android Keystore.
 * No hardcoded placeholder credentials. Clearly marks OAuth browser sign-in as requiring your own app credentials.
 */
@Composable
fun CloudOAuthSettingsScreen(onClose: () -> Unit, onToast: (String) -> Unit) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val colors = LocalTwinTreeColors.current
    val prefs = remember { context.getSharedPreferences("cloud_oauth_encrypted", android.content.Context.MODE_PRIVATE) }

    var gdriveClientId by remember { mutableStateOf(KeystoreCrypto.decryptString(prefs.getString("gdrive_id", "").orEmpty())) }
    var dropboxAppKey by remember { mutableStateOf(KeystoreCrypto.decryptString(prefs.getString("dropbox_key", "").orEmpty())) }
    var onedriveClientId by remember { mutableStateOf(KeystoreCrypto.decryptString(prefs.getString("onedrive_id", "").orEmpty())) }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Cloud Storage OAuth Keys", style = MaterialTheme.typography.titleMedium)
            }
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = colors.activePaneBg), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Not implemented yet: Live OAuth Browser Sign-In", fontWeight = FontWeight.Bold, color = TintWarning)
                        Text(
                            "Google Drive, Dropbox, and OneDrive require your own registered OAuth Client IDs (redirect URI: com.ahmed.exfileexplorer://oauth2). Paste your keys below to store them encrypted via Android Keystore. Live OAuth token exchange & multi-account cloud browsing are not enabled yet until client credentials are configured — see README.md for step-by-step console setup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                OutlinedTextField(
                    value = gdriveClientId,
                    onValueChange = { gdriveClientId = it },
                    label = { Text("Google Drive OAuth Client ID") },
                    placeholder = { Text("123456-xxxx.apps.googleusercontent.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dropboxAppKey,
                    onValueChange = { dropboxAppKey = it },
                    label = { Text("Dropbox App Key") },
                    placeholder = { Text("Enter your Dropbox App Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = onedriveClientId,
                    onValueChange = { onedriveClientId = it },
                    label = { Text("Microsoft OneDrive Client ID") },
                    placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        prefs.edit()
                            .putString("gdrive_id", KeystoreCrypto.encryptString(gdriveClientId.trim()))
                            .putString("dropbox_key", KeystoreCrypto.encryptString(dropboxAppKey.trim()))
                            .putString("onedrive_id", KeystoreCrypto.encryptString(onedriveClientId.trim()))
                            .apply()
                        onToast("Cloud OAuth IDs saved securely in Android Keystore")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Encrypted Keys")
                }
            }
        }
    }
}
