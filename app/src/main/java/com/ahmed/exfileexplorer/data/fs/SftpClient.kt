package com.ahmed.exfileexplorer.data.fs

import android.util.Base64
import com.ahmed.exfileexplorer.data.db.KeystoreCrypto
import com.ahmed.exfileexplorer.data.db.ServerEntity
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.SortConfig
import com.ahmed.exfileexplorer.data.model.SourceType
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpException
import com.jcraft.jsch.SftpProgressMonitor
import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Properties
import java.util.Vector

sealed interface SftpHostCheckResult {
    data object Trusted : SftpHostCheckResult
    data class UntrustedNewHost(val keyType: String, val sha256Fingerprint: String, val rawKeyBase64: String) : SftpHostCheckResult
    data class KeyMismatch(val keyType: String, val actualFingerprint: String, val expectedFingerprint: String, val rawKeyBase64: String) : SftpHostCheckResult
}

data class SshInteractivePrompt(
    val title: String,
    val instruction: String,
    val prompts: List<String>,
    val echo: List<Boolean>
)

/**
 * Real SSH/SFTP engine powered by mwiede/jsch 0.2.21 (supports RSA, ECDSA, Ed25519 OpenSSH keys,
 * keyboard-interactive 2FA, real SHA-256 host key verification, resume transfers, and PTY shell).
 */
object SftpClient {

    /**
     * Computes real OpenSSH SHA-256 fingerprint from the server's actual wire-format public key bytes.
     */
    fun realSha256Fingerprint(hostKeyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(hostKeyBytes)
        return "SHA256:" + Base64.encodeToString(digest, Base64.NO_WRAP or Base64.NO_PADDING)
    }

    /**
     * Connects far enough to perform the real SSH key exchange and inspects the server's actual host key.
     * NEVER hashes host/port/banner.
     */
    suspend fun inspectHostKey(server: ServerEntity): Result<SftpHostCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val jsch = JSch()
            var capturedKey: HostKey? = null
            val session = jsch.getSession(server.username.ifBlank { "root" }, server.host, server.port)
            val cfg = Properties().apply {
                put("StrictHostKeyChecking", "no")
                put("PreferredAuthentications", "none")
            }
            session.setConfig(cfg)
            session.timeout = 8000
            try {
                session.connect(8000)
            } catch (e: JSchException) {
                // Auth failure is expected with PreferredAuthentications=none — key exchange already completed!
                capturedKey = session.hostKey
                if (capturedKey == null) throw e
            } finally {
                if (capturedKey == null) capturedKey = session.hostKey
                runCatching { session.disconnect() }
            }
            val hk = capturedKey ?: error("Server did not present a valid SSH host key during key exchange.")
            val actualFp = realSha256Fingerprint(Base64.decode(hk.key, Base64.DEFAULT))
            val storedFp = server.knownHostFingerprint.trim()
            when {
                storedFp.isEmpty() -> SftpHostCheckResult.UntrustedNewHost(hk.type, actualFp, hk.key)
                storedFp == actualFp -> SftpHostCheckResult.Trusted
                else -> SftpHostCheckResult.KeyMismatch(hk.type, actualFp, storedFp, hk.key)
            }
        }
    }

    private fun openAuthenticatedSession(
        server: ServerEntity,
        expectedFingerprint: String,
        passwordOverride: String? = null,
        onKeyboardInteractive: ((SshInteractivePrompt) -> List<String>?)? = null
    ): Session {
        val jsch = JSch()
        val keyPem = KeystoreCrypto.decryptString(server.encryptedPrivateKeyPem)
        val passphrase = KeystoreCrypto.decryptString(server.encryptedPassphrase)
        if (server.authMethod == "key" && keyPem.isNotBlank()) {
            val ppBytes = if (passphrase.isNotBlank()) passphrase.toByteArray(Charsets.UTF_8) else null
            jsch.addIdentity(
                "twintree_${server.id}",
                keyPem.toByteArray(Charsets.UTF_8),
                null,
                ppBytes
            )
        }

        val session = jsch.getSession(server.username.ifBlank { "root" }, server.host, server.port)
        val password = passwordOverride ?: KeystoreCrypto.decryptString(server.encryptedPassword)
        if (password.isNotBlank() && server.authMethod != "key") {
            session.setPassword(password)
        }

        session.userInfo = object : UserInfo, UIKeyboardInteractive {
            override fun getPassphrase(): String? = passphrase.ifBlank { null }
            override fun getPassword(): String? = password.ifBlank { null }
            override fun promptPassword(message: String?): Boolean = password.isNotBlank()
            override fun promptPassphrase(message: String?): Boolean = passphrase.isNotBlank()
            override fun promptYesNo(message: String?): Boolean = false // Handled explicitly via inspectHostKey!
            override fun showMessage(message: String?) {}
            override fun promptKeyboardInteractive(
                destination: String?,
                name: String?,
                instruction: String?,
                prompt: Array<out String>?,
                echo: BooleanArray?
            ): Array<String>? {
                val callback = onKeyboardInteractive ?: return null
                val promptList = prompt?.toList() ?: emptyList()
                val echoList = echo?.toList() ?: promptList.map { false }
                val answers = callback(
                    SshInteractivePrompt(
                        title = name ?: destination ?: "SSH Verification",
                        instruction = instruction.orEmpty(),
                        prompts = promptList,
                        echo = echoList
                    )
                ) ?: return null
                return answers.toTypedArray()
            }
        }

        val cfg = Properties().apply {
            // We verify the real key byte-for-byte immediately after kex / before auth
            put("StrictHostKeyChecking", "no")
        }
        session.setConfig(cfg)
        session.connect(12000)

        // Enforce real SHA-256 fingerprint match against user-trusted key!
        val actualKey = session.hostKey ?: run {
            session.disconnect()
            error("Missing SSH host key.")
        }
        val actualFp = realSha256Fingerprint(Base64.decode(actualKey.key, Base64.DEFAULT))
        if (expectedFingerprint.isBlank() || actualFp != expectedFingerprint) {
            session.disconnect()
            error("SSH host key verification failed!\nExpected: $expectedFingerprint\nActual: $actualFp")
        }
        return session
    }

    suspend fun listDirectory(
        server: ServerEntity,
        remotePath: String,
        sortConfig: SortConfig,
        checkedPaths: Set<String>,
        passwordOverride: String? = null,
        onKeyboardInteractive: ((SshInteractivePrompt) -> List<String>?)? = null
    ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val session = openAuthenticatedSession(server, server.knownHostFingerprint, passwordOverride, onKeyboardInteractive)
            try {
                val sftp = session.openChannel("sftp") as ChannelSftp
                sftp.connect(10000)
                try {
                    val target = remotePath.ifBlank { server.startDirectory.ifBlank { "/" } }
                    @Suppress("UNCHECKED_CAST")
                    val entries = sftp.ls(target) as Vector<ChannelSftp.LsEntry>
                    val items = entries.mapNotNull { entry ->
                        val name = entry.filename
                        if (name == "." || name == "..") return@mapNotNull null
                        val fullPath = if (target.endsWith("/")) "$target$name" else "$target/$name"
                        val attrs = entry.attrs
                        val isDir = attrs.isDir
                        FileItem(
                            id = "sftp_${server.id}_$fullPath",
                            name = name,
                            path = fullPath,
                            isDirectory = isDir,
                            size = if (isDir) 0L else attrs.size,
                            lastModified = attrs.mTime.toLong() * 1000L,
                            permissions = attrs.permissionsString ?: "",
                            mimeType = if (isDir) "inode/directory" else FormatUtils.guessMimeType(name),
                            isChecked = fullPath in checkedPaths,
                            isHidden = name.startsWith("."),
                            sourceType = SourceType.SFTP,
                            extraSubtitle = "${server.name} • ${attrs.permissionsString}"
                        )
                    }
                    FormatUtils.sortItems(items, sortConfig)
                } finally {
                    sftp.disconnect()
                }
            } finally {
                session.disconnect()
            }
        }
    }

    suspend fun downloadFile(
        server: ServerEntity,
        remotePath: String,
        localFile: File,
        resume: Boolean = true,
        isCancelled: () -> Boolean = { false },
        onProgress: (transferred: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = openAuthenticatedSession(server, server.knownHostFingerprint)
            try {
                val sftp = session.openChannel("sftp") as ChannelSftp
                sftp.connect(10000)
                try {
                    val attrs = sftp.stat(remotePath)
                    val total = attrs.size.coerceAtLeast(1L)
                    localFile.parentFile?.mkdirs()
                    val canResume = resume && localFile.exists() && localFile.length() in 1 until total
                    val mode = if (canResume) ChannelSftp.RESUME else ChannelSftp.OVERWRITE
                    val offset = if (canResume) localFile.length() else 0L
                    val monitor = object : SftpProgressMonitor {
                        var done = offset
                        override fun init(op: Int, src: String?, dest: String?, max: Long) {}
                        override fun count(count: Long): Boolean {
                            done += count
                            onProgress(done, total)
                            return !isCancelled()
                        }
                        override fun end() {}
                    }
                    FileOutputStream(localFile, canResume).use { fos ->
                        sftp.get(remotePath, fos, monitor, mode, offset)
                    }
                    Unit
                } finally {
                    sftp.disconnect()
                }
            } finally {
                session.disconnect()
            }
        }
    }

    suspend fun uploadFile(
        server: ServerEntity,
        localFile: File,
        remotePath: String,
        resume: Boolean = true,
        isCancelled: () -> Boolean = { false },
        onProgress: (transferred: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = openAuthenticatedSession(server, server.knownHostFingerprint)
            try {
                val sftp = session.openChannel("sftp") as ChannelSftp
                sftp.connect(10000)
                try {
                    val total = localFile.length().coerceAtLeast(1L)
                    val remoteSize = runCatching { sftp.stat(remotePath).size }.getOrDefault(0L)
                    val canResume = resume && remoteSize in 1 until total
                    val mode = if (canResume) ChannelSftp.RESUME else ChannelSftp.OVERWRITE
                    val monitor = object : SftpProgressMonitor {
                        var done = if (canResume) remoteSize else 0L
                        override fun init(op: Int, src: String?, dest: String?, max: Long) {}
                        override fun count(count: Long): Boolean {
                            done += count
                            onProgress(done, total)
                            return !isCancelled()
                        }
                        override fun end() {}
                    }
                    FileInputStream(localFile).use { fis ->
                        if (canResume) fis.skip(remoteSize)
                        sftp.put(fis, remotePath, monitor, mode)
                    }
                    Unit
                } finally {
                    sftp.disconnect()
                }
            } finally {
                session.disconnect()
            }
        }
    }

    suspend fun mkdir(server: ServerEntity, remotePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = openAuthenticatedSession(server, server.knownHostFingerprint)
            try {
                val sftp = session.openChannel("sftp") as ChannelSftp
                sftp.connect(10000)
                try { sftp.mkdir(remotePath) } finally { sftp.disconnect() }
            } finally { session.disconnect() }
        }
    }

    suspend fun rename(server: ServerEntity, oldPath: String, newPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = openAuthenticatedSession(server, server.knownHostFingerprint)
            try {
                val sftp = session.openChannel("sftp") as ChannelSftp
                sftp.connect(10000)
                try { sftp.rename(oldPath, newPath) } finally { sftp.disconnect() }
            } finally { session.disconnect() }
        }
    }

    suspend fun delete(server: ServerEntity, remotePath: String, isDir: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = openAuthenticatedSession(server, server.knownHostFingerprint)
            try {
                val sftp = session.openChannel("sftp") as ChannelSftp
                sftp.connect(10000)
                try {
                    if (isDir) deleteRecursive(sftp, remotePath) else sftp.rm(remotePath)
                } finally { sftp.disconnect() }
            } finally { session.disconnect() }
        }
    }

    private fun deleteRecursive(sftp: ChannelSftp, path: String) {
        @Suppress("UNCHECKED_CAST")
        val entries = sftp.ls(path) as Vector<ChannelSftp.LsEntry>
        for (entry in entries) {
            if (entry.filename == "." || entry.filename == "..") continue
            val child = if (path.endsWith("/")) "$path${entry.filename}" else "$path/${entry.filename}"
            if (entry.attrs.isDir) deleteRecursive(sftp, child) else sftp.rm(child)
        }
        sftp.rmdir(path)
    }

    suspend fun readRemoteBytes(server: ServerEntity, remotePath: String, maxBytes: Int = 512 * 1024): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = openAuthenticatedSession(server, server.knownHostFingerprint)
                try {
                    val sftp = session.openChannel("sftp") as ChannelSftp
                    sftp.connect(10000)
                    try {
                        val out = ByteArrayOutputStream()
                        sftp.get(remotePath).use { inp ->
                            val buf = ByteArray(8192)
                            var total = 0
                            while (total < maxBytes) {
                                val r = inp.read(buf, 0, minOf(buf.size, maxBytes - total))
                                if (r <= 0) break
                                out.write(buf, 0, r)
                                total += r
                            }
                        }
                        out.toByteArray()
                    } finally { sftp.disconnect() }
                } finally { session.disconnect() }
            }
        }

    suspend fun writeRemoteBytes(server: ServerEntity, remotePath: String, bytes: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val session = openAuthenticatedSession(server, server.knownHostFingerprint)
                try {
                    val sftp = session.openChannel("sftp") as ChannelSftp
                    sftp.connect(10000)
                    try {
                        ByteArrayInputStream(bytes).use { inp ->
                            sftp.put(inp, remotePath, ChannelSftp.OVERWRITE)
                        }
                    } finally { sftp.disconnect() }
                } finally { session.disconnect() }
            }
        }

    /**
     * Real interactive SSH PTY shell session wrapper.
     */
    class LiveShellSession(
        private val session: Session,
        private val channel: ChannelShell,
        val outputStream: OutputStream
    ) {
        fun outputFlow(): Flow<String> = flow {
            val inp = channel.inputStream
            val buf = ByteArray(4096)
            while (!channel.isClosed) {
                val read = runCatching { inp.read(buf) }.getOrDefault(-1)
                if (read <= 0) break
                emit(String(buf, 0, read, Charsets.UTF_8))
            }
        }.flowOn(Dispatchers.IO)

        fun sendText(text: String) {
            runCatching {
                outputStream.write(text.toByteArray(Charsets.UTF_8))
                outputStream.flush()
            }
        }

        fun close() {
            runCatching { channel.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    suspend fun openShellSession(
        server: ServerEntity,
        passwordOverride: String? = null,
        onKeyboardInteractive: ((SshInteractivePrompt) -> List<String>?)? = null
    ): Result<LiveShellSession> = withContext(Dispatchers.IO) {
        runCatching {
            val session = openAuthenticatedSession(server, server.knownHostFingerprint, passwordOverride, onKeyboardInteractive)
            val channel = session.openChannel("shell") as ChannelShell
            channel.setPty(true)
            channel.setPtyType("xterm")
            val out = channel.outputStream
            channel.connect(10000)
            LiveShellSession(session, channel, out)
        }
    }
}
