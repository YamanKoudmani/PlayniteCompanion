package dev.knour.playnitecompanion.data.wol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WakeOnLanTest {

    @Test
    fun normalizeMac_acceptsColonSeparated() {
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLan.normalizeMac("AA:BB:CC:DD:EE:FF"))
    }

    @Test
    fun normalizeMac_acceptsDashSeparated() {
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLan.normalizeMac("AA-BB-CC-DD-EE-FF"))
    }

    @Test
    fun normalizeMac_acceptsPlainTwelveHexDigits() {
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLan.normalizeMac("AABBCCDDEEFF"))
    }

    @Test
    fun normalizeMac_isCaseInsensitiveAndUppercase() {
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLan.normalizeMac("aa:bb:cc:dd:ee:ff"))
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLan.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLan.normalizeMac("AaBbCcDdEeFf"))
    }

    @Test
    fun normalizeMac_trimsSurroundingWhitespace() {
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLan.normalizeMac("  aa:bb:cc:dd:ee:ff  "))
    }

    @Test
    fun normalizeMac_rejectsInvalidInput() {
        assertNull(WakeOnLan.normalizeMac(""))
        assertNull(WakeOnLan.normalizeMac("   "))
        assertNull(WakeOnLan.normalizeMac("AA:BB:CC:DD:EE"))
        assertNull(WakeOnLan.normalizeMac("AA:BB:CC:DD:EE:FF:00"))
        assertNull(WakeOnLan.normalizeMac("GG:BB:CC:DD:EE:FF"))
        assertNull(WakeOnLan.normalizeMac("AA:BB:CC:DD:EE:FG"))
        assertNull(WakeOnLan.normalizeMac("AA.BB.CC.DD.EE.FF"))
        assertNull(WakeOnLan.normalizeMac("AA BB CC DD EE FF"))
        assertNull(WakeOnLan.normalizeMac("AA:BB:CC:DD:EE:FF!"))
    }

    @Test
    fun buildMagicPacket_startsWithSixBroadcastBytes() {
        val packet = WakeOnLan.buildMagicPacket("AA:BB:CC:DD:EE:FF")

        assertNotNull(packet)
        assertEquals(102, packet!!.size)
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }
    }

    @Test
    fun buildMagicPacket_containsSixteenCopiesOfMacInSequence() {
        val packet = WakeOnLan.buildMagicPacket("01:23:45:67:89:AB")

        assertNotNull(packet)
        assertEquals(102, packet!!.size)
        val mac = byteArrayOf(0x01, 0x23, 0x45, 0x67, 0x89.toByte(), 0xAB.toByte())
        for (copyIndex in 0 until 16) {
            val start = 6 + copyIndex * 6
            assertArrayEquals(mac, packet.copyOfRange(start, start + 6))
        }
    }

    @Test
    fun buildMagicPacket_acceptsAnyNormalizedMacFormat() {
        val expected = WakeOnLan.buildMagicPacket("AA:BB:CC:DD:EE:FF")

        assertNotNull(expected)
        assertArrayEquals(expected, WakeOnLan.buildMagicPacket("aa-bb-cc-dd-ee-ff"))
        assertArrayEquals(expected, WakeOnLan.buildMagicPacket("AABBCCDDEEFF"))
        assertArrayEquals(expected, WakeOnLan.buildMagicPacket("  aa:bb:cc:dd:ee:ff  "))
    }

    @Test
    fun buildMagicPacket_returnsNullForInvalidMac() {
        assertNull(WakeOnLan.buildMagicPacket(""))
        assertNull(WakeOnLan.buildMagicPacket("not-a-mac"))
        assertNull(WakeOnLan.buildMagicPacket("AA:BB:CC:DD:EE"))
    }
}
