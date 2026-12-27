package com.ahmed.exfileexplorer.data.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket

data class DiscoveredHost(
    val address: String,
    val label: String,
    val service: String
)

/**
 * Real LAN discovery helpers (TCP 445 SMB host scan and UDP SSDP DLNA/UPnP multicast).
 * All SSH/SFTP, FTP/FTPS, and SMB2/3 protocol operations live in SftpClient.kt and FtpAndSmbClients.kt.
 */
object NetworkClients {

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
}
