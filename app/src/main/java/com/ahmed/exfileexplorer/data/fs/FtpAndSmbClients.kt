package com.ahmed.exfileexplorer.data.fs

import com.ahmed.exfileexplorer.data.db.KeystoreCrypto
import com.ahmed.exfileexplorer.data.db.ServerEntity
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.SortConfig
import com.ahmed.exfileexplorer.data.model.SourceType
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPSClient
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.EnumSet

/**
 * Real FTP & FTPS (explicit TLS) client powered by Apache Commons Net.
 * Supports passive mode, upload, download, resume, delete, rename, and mkdir.
 */
object FtpClientEngine {

    private fun connect(server: ServerEntity, passwordOverride: String? = null): FTPClient {
        val isFtps = server.protocol == "FTPS"
        val client = if (isFtps) FTPSClient("TLS", false) else FTPClient()
        client.connectTimeout = 8000
        client.defaultTimeout = 10000
        client.controlEncoding = "UTF-8"
        client.connect(server.host, server.port)
        val pw = passwordOverride ?: KeystoreCrypto.decryptString(server.encryptedPassword)
        val user = server.username.ifBlank { "anonymous" }
        val loggedIn = client.login(user, pw.ifBlank { "anonymous@" })
        if (!loggedIn) {
            val reply = client.replyString
            client.disconnect()
            error("FTP login failed: $reply")
        }
        if (isFtps && client is FTPSClient) {
            client.execPBSZ(0)
            client.execPROT("P")
        }
        client.enterLocalPassiveMode()
        client.setFileType(FTP.BINARY_FILE_TYPE)
        return client
    }

    suspend fun listDirectory(
        server: ServerEntity,
        remotePath: String,
        sortConfig: SortConfig,
        checkedPaths: Set<String>,
        passwordOverride: String? = null
    ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val client = connect(server, passwordOverride)
            try {
                val target = remotePath.ifBlank { server.startDirectory.ifBlank { "/" } }
                val raw = client.listFiles(target) ?: emptyArray()
                val items = raw.mapNotNull { f ->
                    val name = f.name ?: return@mapNotNull null
                    if (name == "." || name == "..") return@mapNotNull null
                    val full = if (target.endsWith("/")) "$target$name" else "$target/$name"
                    FileItem(
                        id = "ftp_${server.id}_$full",
                        name = name,
                        path = full,
                        isDirectory = f.isDirectory,
                        size = if (f.isDirectory) 0L else f.size.coerceAtLeast(0L),
                        lastModified = f.timestamp?.timeInMillis ?: 0L,
                        permissions = f.rawListing?.take(10).orEmpty(),
                        mimeType = if (f.isDirectory) "inode/directory" else FormatUtils.guessMimeType(name),
                        isChecked = full in checkedPaths,
                        isHidden = name.startsWith("."),
                        sourceType = SourceType.FTP,
                        extraSubtitle = server.name
                    )
                }
                FormatUtils.sortItems(items, sortConfig)
            } finally {
                runCatching { client.logout(); client.disconnect() }
            }
        }
    }

    suspend fun downloadFile(
        server: ServerEntity,
        remotePath: String,
        localFile: File,
        resume: Boolean = true,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val client = connect(server)
            try {
                val total = runCatching { client.mlistFile(remotePath)?.size ?: 0L }.getOrDefault(0L)
                localFile.parentFile?.mkdirs()
                val canResume = resume && localFile.exists() && localFile.length() > 0L
                val offset = if (canResume) localFile.length() else 0L
                if (canResume) client.restartOffset = offset
                FileOutputStream(localFile, canResume).use { fos ->
                    val inp = client.retrieveFileStream(remotePath) ?: error("FTP retrieve failed: ${client.replyString}")
                    val buf = ByteArray(16 * 1024)
                    var done = offset
                    inp.use {
                        while (true) {
                            val r = it.read(buf)
                            if (r <= 0) break
                            fos.write(buf, 0, r)
                            done += r
                            onProgress(done, total.coerceAtLeast(done))
                        }
                    }
                    if (!client.completePendingCommand()) error("FTP transfer incomplete: ${client.replyString}")
                }
            } finally {
                runCatching { client.logout(); client.disconnect() }
            }
        }
    }

    suspend fun uploadFile(
        server: ServerEntity,
        localFile: File,
        remotePath: String,
        resume: Boolean = true,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val client = connect(server)
            try {
                val total = localFile.length().coerceAtLeast(1L)
                val existing = if (resume) runCatching { client.mlistFile(remotePath)?.size ?: 0L }.getOrDefault(0L) else 0L
                val canResume = resume && existing in 1 until total
                FileInputStream(localFile).use { fis ->
                    if (canResume) fis.skip(existing)
                    val out = (if (canResume) client.appendFileStream(remotePath) else client.storeFileStream(remotePath))
                        ?: error("FTP upload failed: ${client.replyString}")
                    val buf = ByteArray(16 * 1024)
                    var done = if (canResume) existing else 0L
                    out.use {
                        while (true) {
                            val r = fis.read(buf)
                            if (r <= 0) break
                            it.write(buf, 0, r)
                            done += r
                            onProgress(done, total)
                        }
                    }
                    if (!client.completePendingCommand()) error("FTP upload incomplete: ${client.replyString}")
                }
            } finally {
                runCatching { client.logout(); client.disconnect() }
            }
        }
    }

    suspend fun mkdir(server: ServerEntity, remotePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val client = connect(server)
            try {
                if (!client.makeDirectory(remotePath)) error("mkdir failed: ${client.replyString}")
            } finally {
                runCatching { client.logout(); client.disconnect() }
            }
        }
    }

    suspend fun rename(server: ServerEntity, oldPath: String, newPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val client = connect(server)
            try {
                if (!client.rename(oldPath, newPath)) error("rename failed: ${client.replyString}")
            } finally {
                runCatching { client.logout(); client.disconnect() }
            }
        }
    }

    suspend fun delete(server: ServerEntity, remotePath: String, isDir: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val client = connect(server)
            try {
                val ok = if (isDir) client.removeDirectory(remotePath) else client.deleteFile(remotePath)
                if (!ok) error("delete failed: ${client.replyString}")
            } finally {
                runCatching { client.logout(); client.disconnect() }
            }
        }
    }
}

/**
 * Real SMB2 / SMB3 client powered by hierynomus/smbj 0.13.0.
 * Server startDirectory represents the share name (e.g. "Shared" or "Shared/Docs").
 */
object SmbClientEngine {

    private fun splitShareAndSubpath(rawPath: String): Pair<String, String> {
        val clean = rawPath.trim('/').replace('\\', '/')
        val share = clean.substringBefore('/')
        val sub = if (clean.contains('/')) clean.substringAfter('/').replace('/', '\\') else ""
        return share to sub
    }

    private fun <T> withShare(
        server: ServerEntity,
        rawPath: String,
        passwordOverride: String? = null,
        block: (DiskShare, String) -> T
    ): T {
        val (shareName, subPath) = splitShareAndSubpath(rawPath.ifBlank { server.startDirectory })
        if (shareName.isBlank()) error("Specify the SMB share name in Start Dir (e.g. 'Public' or 'Share/Folder').")
        val client = SMBClient()
        client.use { c ->
            val conn = c.connect(server.host, server.port.takeIf { it > 0 } ?: 445)
            conn.use { connection ->
                val pw = passwordOverride ?: KeystoreCrypto.decryptString(server.encryptedPassword)
                val auth = if (server.username.isBlank()) {
                    AuthenticationContext.guest()
                } else {
                    AuthenticationContext(server.username, pw.toCharArray(), "")
                }
                val session = connection.authenticate(auth)
                val share = session.connectShare(shareName) as DiskShare
                share.use { return block(it, subPath) }
            }
        }
    }

    suspend fun listDirectory(
        server: ServerEntity,
        rawPath: String,
        sortConfig: SortConfig,
        checkedPaths: Set<String>,
        passwordOverride: String? = null
    ): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val (shareName, _) = splitShareAndSubpath(rawPath.ifBlank { server.startDirectory })
            withShare(server, rawPath, passwordOverride) { share, subPath ->
                val list = share.list(subPath)
                val items = list.mapNotNull { info ->
                    val name = info.fileName
                    if (name == "." || name == "..") return@mapNotNull null
                    val isDir = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                    val relForward = if (subPath.isEmpty()) name else "${subPath.replace('\\', '/')}/$name"
                    val fullVirtual = "$shareName/$relForward"
                    FileItem(
                        id = "smb_${server.id}_$fullVirtual",
                        name = name,
                        path = fullVirtual,
                        isDirectory = isDir,
                        size = if (isDir) 0L else info.endOfFile,
                        lastModified = info.lastWriteTime?.toEpochMillis() ?: 0L,
                        mimeType = if (isDir) "inode/directory" else FormatUtils.guessMimeType(name),
                        isChecked = fullVirtual in checkedPaths,
                        isHidden = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_HIDDEN.value) != 0L,
                        sourceType = SourceType.SMB,
                        extraSubtitle = "SMB • $shareName"
                    )
                }
                FormatUtils.sortItems(items, sortConfig)
            }
        }
    }

    suspend fun downloadFile(server: ServerEntity, rawPath: String, localFile: File): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                withShare(server, rawPath) { share, subPath ->
                    val remote = share.openFile(
                        subPath,
                        EnumSet.of(AccessMask.GENERIC_READ),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OPEN,
                        null
                    )
                    remote.use { rf ->
                        localFile.parentFile?.mkdirs()
                        rf.inputStream.use { inp -> FileOutputStream(localFile).use { inp.copyTo(it) } }
                    }
                    Unit
                }
            }
        }

    suspend fun uploadFile(server: ServerEntity, localFile: File, rawPath: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                withShare(server, rawPath) { share, subPath ->
                    val remote = share.openFile(
                        subPath,
                        EnumSet.of(AccessMask.GENERIC_WRITE),
                        null,
                        SMB2ShareAccess.ALL,
                        SMB2CreateDisposition.FILE_OVERWRITE_IF,
                        null
                    )
                    remote.use { rf ->
                        FileInputStream(localFile).use { inp -> rf.outputStream.use { inp.copyTo(it) } }
                    }
                    Unit
                }
            }
        }

    suspend fun mkdir(server: ServerEntity, rawPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { withShare(server, rawPath) { share, subPath -> share.mkdir(subPath) } }
    }

    suspend fun delete(server: ServerEntity, rawPath: String, isDir: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            withShare(server, rawPath) { share, subPath ->
                if (isDir) share.rmdir(subPath, true) else share.rm(subPath)
            }
        }
    }

    suspend fun rename(server: ServerEntity, oldRawPath: String, newRawPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val (_, newSub) = splitShareAndSubpath(newRawPath)
            withShare(server, oldRawPath) { share, oldSub ->
                val f = share.openFile(
                    oldSub,
                    EnumSet.of(AccessMask.DELETE),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null
                )
                f.use { it.rename(newSub, true) }
            }
        }
    }
}
