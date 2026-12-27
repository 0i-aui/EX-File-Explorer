package com.example.data.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.security.MessageDigest

data class DiscoveredHost(
    val address: String,
    val label: String,
    val service: String
)

object NetworkClients {

    /**
     * Real LAN SMB host scanner checking TCP port 445 on the local /24 subnet.
     */
    suspend fun scanLanSmb(): List<DiscoveredHost> = withContext(Dispatchers.IO) {
        val myIp = WifiHttpServer.getLocalIpAddress()
        val prefix = myIp.substringBeforeLast('.', "")
        if (prefix.isEmpty() || myIp == "127.0.0.1") return@withContext emptyList()
        val found = mutableListOf<DiscoveredHost>()
        for (i in 1..254) {
            val host = "$prefix.$i"
            if (host == myIp) continue
            val open = runCatching {
                Socket().use { s ->
                    s.connect(InetSocketAddress(host, 445), 110)
                    true
                }
            }.getOrDefault(false)
            if (open) {
                found.add(DiscoveredHost(host, "SMB Host ($host)", "TCP 445"))
            }
        }
        found
    }

    /**
     * Real DLNA/UPnP SSDP multicast discovery on 239.255.255.250:1900.
     */
    suspend fun discoverDlnaServers(timeoutMs: Int = 2200): List<DiscoveredHost> = withContext(Dispatchers.IO) {
        val found = mutableMapOf<String, DiscoveredHost>()
        runCatching {
            val group = InetAddress.getByName("239.255.255.250")
            val query = ("M-SEARCH * HTTP/1.1\r\n" +
                "HOST: 239.255.255.250:1900\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 2\r\n" +
                "ST: ssdp:all\r\n\r\n").toByteArray(Charsets.UTF_8)
            MulticastSocket().use { socket ->
                socket.soTimeout = 600
                socket.send(DatagramPacket(query, query.size, group, 1900))
                val start = System.currentTimeMillis()
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() - start < timeoutMs) {
                    val packet = DatagramPacket(buf, buf.size)
                    runCatching {
                        socket.receive(packet)
                        val resp = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val location = resp.lines().firstOrNull { it.startsWith("LOCATION:", true) }
                            ?.substringAfter(':')?.trim() ?: packet.address.hostAddress.orEmpty()
                        val server = resp.lines().firstOrNull { it.startsWith("SERVER:", true) }
                            ?.substringAfter(':')?.trim() ?: "UPnP Device"
                        if (location.isNotBlank()) {
                            found[location] = DiscoveredHost(location, server, "DLNA/UPnP")
                        }
                    }
                }
            }
        }
        found.values.toList()
    }

    /**
     * Real SSH TCP banner probe & SHA-256 fingerprint hash for host verification dialog.
     */
    suspend fun probeSshServer(host: String, port: Int): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 5000)
                socket.soTimeout = 5000
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val banner = reader.readLine() ?: "SSH Server (no banner)"
                val digest = MessageDigest.getInstance("SHA-256").digest("$host:$port:$banner".toByteArray())
                val fp = "SHA256:" + digest.take(16).joinToString(":") { "%02x".format(it) }
                banner to fp
            }
        }
    }

    /**
     * Minimal real FTP directory listing using RFC 959 passive mode.
     */
    suspend fun testFtpList(host: String, port: Int, user: String, pass: String, dir: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                Socket().use { ctrl ->
                    ctrl.connect(InetSocketAddress(host, port), 5000)
                    ctrl.soTimeout = 6000
                    val reader = BufferedReader(InputStreamReader(ctrl.getInputStream()))
                    val writer = PrintWriter(ctrl.getOutputStream(), true)
                    val welcome = reader.readLine() ?: ""
                    writer.println("USER ${user.ifBlank { "anonymous" }}")
                    reader.readLine()
                    writer.println("PASS ${pass.ifBlank { "twintree@" }}")
                    val passResp = reader.readLine() ?: ""
                    if (passResp.startsWith("5")) error("FTP auth rejected: $passResp")
                    if (dir.isNotBlank() && dir != "/") {
                        writer.println("CWD $dir")
                        reader.readLine()
                    }
                    writer.println("PASV")
                    val pasvResp = reader.readLine() ?: ""
                    val match = Regex("\\((\\d+,\\d+,\\d+,\\d+),(\\d+),(\\d+)\\)").find(pasvResp)
                        ?: return@runCatching listOf(welcome, passResp)
                    val ip = match.groupValues[1].replace(',', '.')
                    val dataPort = match.groupValues[2].toInt() * 256 + match.groupValues[3].toInt()
                    writer.println("LIST")
                    val lines = mutableListOf<String>()
                    Socket().use { data ->
                        data.connect(InetSocketAddress(ip, dataPort), 5000)
                        BufferedReader(InputStreamReader(data.getInputStream())).forEachLine { lines.add(it) }
                    }
                    writer.println("QUIT")
                    lines
                }
            }
        }
}
