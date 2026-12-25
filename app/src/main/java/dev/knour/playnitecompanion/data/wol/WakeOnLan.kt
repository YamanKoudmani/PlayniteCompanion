package dev.knour.playnitecompanion.data.wol

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Builds and sends Wake-on-LAN magic packets over UDP broadcast.
 */
object WakeOnLan {
    const val DEFAULT_PORT = 9

    private const val SEND_ROUNDS = 3
    private const val ROUND_DELAY_MS = 100L
    private const val HEX_DIGITS = "0123456789abcdefABCDEF"

    fun normalizeMac(raw: String): String? {
        val compact = raw.trim().replace(":", "").replace("-", "")
        if (compact.length != 12) return null
        if (!compact.all { it in HEX_DIGITS }) return null
        return compact.uppercase().chunked(2).joinToString(":")
    }

    fun buildMagicPacket(mac: String): ByteArray? {
        val normalized = normalizeMac(mac) ?: return null
        val macBytes = normalized.split(":").map { it.toInt(16).toByte() }
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) {
            packet[i] = 0xFF.toByte()
        }
        var offset = 6
        repeat(16) {
            for (byte in macBytes) {
                packet[offset++] = byte
            }
        }
        return packet
    }

    suspend fun send(mac: String, port: Int = DEFAULT_PORT): Boolean = withContext(Dispatchers.IO) {
        val packetBytes = buildMagicPacket(mac) ?: return@withContext false
        if (port !in 1..65535) return@withContext false
        var socket: DatagramSocket? = null
        try {
            val udpSocket = DatagramSocket()
            socket = udpSocket
            udpSocket.broadcast = true
            val targets = broadcastAddresses()
            var sentAny = false
            repeat(SEND_ROUNDS) { roundIndex ->
                for (address in targets) {
                    try {
                        udpSocket.send(
                            DatagramPacket(packetBytes, packetBytes.size, address, port),
                        )
                        sentAny = true
                    } catch (_: Exception) {
                        // Keep trying the remaining broadcast targets.
                    }
                }
                if (roundIndex < SEND_ROUNDS - 1) {
                    delay(ROUND_DELAY_MS)
                }
            }
            sentAny
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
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
}
