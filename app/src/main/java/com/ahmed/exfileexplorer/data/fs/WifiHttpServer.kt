package com.ahmed.exfileexplorer.data.fs

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Real embedded HTTP server for PC web browser file browsing, download, and upload over LAN WiFi.
 */
class WifiHttpServer(
    private val rootDir: File,
    private val port: Int = 8080,
    private val onLog: (String) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null

    val isRunning: Boolean get() = serverSocket != null && serverSocket?.isClosed == false

    fun getUrl(): String {
        return "http://${getLocalIpAddress()}:$port/"
    }

    fun start(scope: CoroutineScope): Boolean {
        if (isRunning) return true
        return runCatching {
            val socket = ServerSocket(port)
            serverSocket = socket
            onLog("Server started at ${getUrl()}")
            serverJob = scope.launch(Dispatchers.IO) {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) { handleClient(client) }
                }
            }
            true
        }.onFailure {
            onLog("Failed to bind port $port: ${it.message}")
        }.getOrDefault(false)
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
        onLog("Server stopped.")
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val input = BufferedInputStream(s.getInputStream())
            val output = BufferedOutputStream(s.getOutputStream())
            val headerBytes = ByteArrayOutputStream()
            var prev = -1
            var state = 0
            while (true) {
                val b = input.read()
                if (b == -1) return
                headerBytes.write(b)
                state = when {
                    b == '\r'.code && (state == 0 || state == 2) -> state + 1
                    b == '\n'.code && (state == 1 || state == 3) -> state + 1
                    else -> 0
                }
                if (state == 4) break
                if (headerBytes.size() > 64 * 1024) return
                prev = b
            }
            val headerText = headerBytes.toString("UTF-8")
            val lines = headerText.split("\r\n")
            val reqLine = lines.firstOrNull()?.split(" ") ?: return
            if (reqLine.size < 2) return
            val method = reqLine[0]
            val rawPath = reqLine[1].substringBefore('?')
            val decodedPath = runCatching { URLDecoder.decode(rawPath, "UTF-8") }.getOrDefault(rawPath)

            val contentLength = lines.firstOrNull { it.startsWith("Content-Length:", true) }
                ?.substringAfter(':')?.trim()?.toIntOrNull() ?: 0
            val contentType = lines.firstOrNull { it.startsWith("Content-Type:", true) }
                ?.substringAfter(':')?.trim() ?: ""

            val canonicalRoot = rootDir.canonicalFile
            val target = File(canonicalRoot, decodedPath.trimStart('/')).canonicalFile
            if (!target.path.startsWith(canonicalRoot.path)) {
                sendText(output, "403 Forbidden", "text/plain", "Access denied")
                return
            }

            if (method == "POST" && contentType.contains("multipart/form-data")) {
                handleUpload(target.takeIf { it.isDirectory } ?: canonicalRoot, contentType, contentLength, input, output)
                return
            }

            if (!target.exists()) {
                sendText(output, "404 Not Found", "text/plain", "Not found")
                return
            }

            if (target.isDirectory) {
                onLog("Browse: $decodedPath")
                val html = renderDirectoryHtml(target, decodedPath)
                sendText(output, "200 OK", "text/html; charset=utf-8", html)
            } else {
                onLog("Download: ${target.name} (${FormatUtils.formatBytes(target.length())})")
                val mime = FormatUtils.guessMimeType(target.name)
                val headers = "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: $mime\r\n" +
                    "Content-Length: ${target.length()}\r\n" +
                    "Content-Disposition: attachment; filename=\"${target.name.replace("\"", "")}\"\r\n" +
                    "Connection: close\r\n\r\n"
                output.write(headers.toByteArray(Charsets.UTF_8))
                FileInputStream(target).use { it.copyTo(output, 16 * 1024) }
                output.flush()
            }
        }
    }

    private fun handleUpload(
        dir: File,
        contentType: String,
        contentLength: Int,
        input: BufferedInputStream,
        output: BufferedOutputStream
    ) {
        if (contentLength <= 0 || contentLength > 50 * 1024 * 1024) {
            sendText(output, "400 Bad Request", "text/plain", "Invalid upload size (max 50MB)")
            return
        }
        val boundary = contentType.substringAfter("boundary=", "").trim().removeSurrounding("\"")
        if (boundary.isEmpty()) {
            sendText(output, "400 Bad Request", "text/plain", "Missing boundary")
            return
        }
        val body = ByteArray(contentLength)
        var readTotal = 0
        while (readTotal < contentLength) {
            val r = input.read(body, readTotal, contentLength - readTotal)
            if (r <= 0) break
            readTotal += r
        }
        val bodyLatin = String(body, Charsets.ISO_8859_1)
        val fileName = Regex("filename=\"([^\"]+)\"").find(bodyLatin)?.groupValues?.get(1)
            ?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
        val headerEnd = bodyLatin.indexOf("\r\n\r\n")
        val endMarker = "\r\n--$boundary"
        val fileEnd = bodyLatin.indexOf(endMarker, (headerEnd + 4).coerceAtLeast(0))
        if (fileName.isNullOrBlank() || headerEnd < 0 || fileEnd <= headerEnd + 4) {
            sendText(output, "400 Bad Request", "text/plain", "Could not parse uploaded file")
            return
        }
        val outFile = FormatUtils.uniqueChildFile(dir, fileName)
        FileOutputStream(outFile).use { it.write(body, headerEnd + 4, fileEnd - (headerEnd + 4)) }
        onLog("Uploaded: ${outFile.name} (${FormatUtils.formatBytes(outFile.length())})")
        val headers = "HTTP/1.1 303 See Other\r\nLocation: /\r\nConnection: close\r\n\r\n"
        output.write(headers.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun renderDirectoryHtml(dir: File, relPath: String): String {
        val norm = if (relPath.endsWith('/')) relPath else "$relPath/"
        val children = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()
        val rows = buildString {
            if (dir.canonicalPath != rootDir.canonicalPath) {
                val parent = norm.trimEnd('/').substringBeforeLast('/', "")
                append("<tr><td><a href='/${parent.trimStart('/')}'>⬆ ..</a></td><td>Folder</td><td>—</td></tr>")
            }
            for (f in children) {
                val encoded = URLEncoder.encode(f.name, "UTF-8").replace("+", "%20")
                val href = "${norm.trimEnd('/')}/$encoded"
                val escName = f.name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                val kind = if (f.isDirectory) "Folder" else "File"
                val sz = if (f.isDirectory) "—" else FormatUtils.formatBytes(f.length())
                append("<tr><td><a href='$href'>$escName</a></td><td>$kind</td><td>$sz</td></tr>")
            }
        }
        return """
            <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>TwinTree WiFi Share</title>
            <style>body{font-family:system-ui,sans-serif;background:#0e131b;color:#e6edf7;max-width:860px;margin:0 auto;padding:20px}
            h2{color:#5b9dff;margin-bottom:4px}.path{font-family:monospace;color:#94a3b8;margin-bottom:16px}
            form{background:#151c27;padding:12px;border-radius:10px;border:1px solid #232f42;margin-bottom:16px;display:flex;gap:8px;flex-wrap:wrap}
            table{width:100%;border-collapse:collapse;background:#151c27;border-radius:10px;overflow:hidden}
            th,td{padding:10px 12px;text-align:left;border-bottom:1px solid #232f42}
            a{color:#7cb3ff;text-decoration:none}a:hover{text-decoration:underline}</style></head>
            <body><h2>TwinTree WiFi Share</h2><div class="path">$norm</div>
            <form method="post" enctype="multipart/form-data"><input type="file" name="file" required><button type="submit">Upload</button></form>
            <table><thead><tr><th>Name</th><th>Type</th><th>Size</th></tr></thead><tbody>$rows</tbody></table></body></html>
        """.trimIndent()
    }

    private fun sendText(output: BufferedOutputStream, status: String, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        output.write(headers.toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }

    companion object {
        fun getLocalIpAddress(): String {
            return runCatching {
                NetworkInterface.getNetworkInterfaces().toList()
                    .flatMap { it.inetAddresses.toList() }
                    .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                    ?.hostAddress ?: "127.0.0.1"
            }.getOrDefault("127.0.0.1")
        }
    }
}
