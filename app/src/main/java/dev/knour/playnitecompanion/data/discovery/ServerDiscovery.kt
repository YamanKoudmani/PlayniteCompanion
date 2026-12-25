package dev.knour.playnitecompanion.data.discovery

import dev.knour.playnitecompanion.data.model.DiscoveredServer
import dev.knour.playnitecompanion.data.model.DiscoveryResponse
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Discovers Playnite Companion servers on the local network via UDP broadcast.
 */
class ServerDiscovery(
    private val timeoutMs: Int = 2500,
    private val discoveryPort: Int = DISCOVERY_PORT,
) {
    suspend fun discover(): List<DiscoveredServer> = withContext(Dispatchers.IO) {
        val effectiveTimeoutMs = timeoutMs.coerceAtLeast(1)
        val deadline = System.currentTimeMillis() + effectiveTimeoutMs
        val collected = LinkedHashMap<Pair<String, Int>, DiscoveredServer>()
        var socket: DatagramSocket? = null
        try {
            val udpSocket = DatagramSocket()
            socket = udpSocket
            udpSocket.broadcast = true
            udpSocket.soTimeout = remainingMs(deadline).coerceAtLeast(1)

            val payload = REQUEST_PAYLOAD.toByteArray(Charsets.UTF_8)
            for (address in broadcastAddresses()) {
                try {
                    udpSocket.send(
                        DatagramPacket(payload, payload.size, address, discoveryPort),
                    )
                } catch (_: Exception) {
                    // One unreachable broadcast target should not stop the others.
                }
            }

            val buffer = ByteArray(2048)
            while (true) {
                val remaining = remainingMs(deadline)
                if (remaining <= 0) break
                udpSocket.soTimeout = remaining
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    udpSocket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    break
                }
                val raw = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                val host = packet.address?.hostAddress ?: continue
                val server = parseResponse(raw, host) ?: continue
                collected[server.host to server.port] = server
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            // Normal completion: no (more) replies arrived before the deadline.
        } catch (_: Exception) {
            // Socket and network problems never escape discovery.
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
        collected.values.sortedWith(
            compareBy<DiscoveredServer> { it.name.lowercase() }.thenBy { it.host },
        )
    }

    private fun remainingMs(deadline: Long): Int {
        val remaining = deadline - System.currentTimeMillis()
        return if (remaining <= 0L) {
            0
        } else {
            remaining.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
    }

    private fun broadcastAddresses(): List<InetAddress> {
        val addresses = LinkedHashSet<InetAddress>()
        try {
            addresses.add(InetAddress.getByName("255.255.255.255"))
        } catch (_: Exception) {
        }
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                try {
                    if (!iface.isUp) continue
                    for (interfaceAddress in iface.interfaceAddresses) {
                        val broadcast = interfaceAddress.broadcast
                        if (broadcast is Inet4Address) {
                            addresses.add(broadcast)
                        }
                    }
                } catch (_: Exception) {
                    // Skip interfaces that cannot be inspected.
                }
            }
        } catch (_: Exception) {
            // Fall back to the limited broadcast address.
        }
        return addresses.toList()
    }

    companion object {
        const val DISCOVERY_PORT = 9998
        const val REQUEST_PAYLOAD = "PLAYNITE_COMPANION_DISCOVER"

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun parseResponse(raw: String, host: String): DiscoveredServer? {
            if (raw.isBlank()) return null
            val response = try {
                json.decodeFromString(DiscoveryResponse.serializer(), raw)
            } catch (_: Exception) {
                return null
            }
            if (!response.isCompanion) return null
            if (response.port !in 1..65535) return null
            return DiscoveredServer(
                name = response.name.takeIf { it.isNotBlank() } ?: host,
                host = host,
                port = response.port,
                version = response.version,
            )
        }
    }
}
