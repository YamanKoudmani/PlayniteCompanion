package dev.knour.playnitecompanion.data.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerDiscoveryTest {

    @Test
    fun parseResponse_parsesValidResponse() {
        val raw = """{"Service":"playnite-companion","Name":"Living Room PC","Port":9999,"Version":"1.4.0","ApiVersion":2}"""

        val server = ServerDiscovery.parseResponse(raw, "192.168.1.50")

        assertNotNull(server)
        assertEquals("Living Room PC", server!!.name)
        assertEquals("192.168.1.50", server.host)
        assertEquals(9999, server.port)
        assertEquals("1.4.0", server.version)
    }

    @Test
    fun parseResponse_fallsBackToHostWhenNameMissingOrBlank() {
        val missingName = """{"Service":"playnite-companion","Port":9999,"Version":"1.0.0","ApiVersion":2}"""
        val blankName = """{"Service":"playnite-companion","Name":"   ","Port":9999,"Version":"1.0.0","ApiVersion":2}"""

        val fromMissing = ServerDiscovery.parseResponse(missingName, "10.0.0.7")
        val fromBlank = ServerDiscovery.parseResponse(blankName, "10.0.0.8")

        assertNotNull(fromMissing)
        assertEquals("10.0.0.7", fromMissing!!.name)
        assertNotNull(fromBlank)
        assertEquals("10.0.0.8", fromBlank!!.name)
    }

    @Test
    fun parseResponse_rejectsWrongService() {
        val wrongService = """{"Service":"some-other-service","Name":"Other","Port":9999,"Version":"1.0.0","ApiVersion":2}"""
        val missingService = """{"Name":"No Service","Port":9999,"Version":"1.0.0"}"""

        assertNull(ServerDiscovery.parseResponse(wrongService, "192.168.1.50"))
        assertNull(ServerDiscovery.parseResponse(missingService, "192.168.1.50"))
    }

    @Test
    fun parseResponse_rejectsInvalidJson() {
        assertNull(ServerDiscovery.parseResponse("not json at all {{{", "192.168.1.50"))
        assertNull(ServerDiscovery.parseResponse("""{"Service":"playnite-companion","Port":"not-a-number"}""", "192.168.1.50"))
    }

    @Test
    fun parseResponse_rejectsInvalidPorts() {
        val zero = """{"Service":"playnite-companion","Name":"Zero","Port":0,"Version":"1.0.0"}"""
        val tooHigh = """{"Service":"playnite-companion","Name":"High","Port":70000,"Version":"1.0.0"}"""
        val negative = """{"Service":"playnite-companion","Name":"Negative","Port":-1,"Version":"1.0.0"}"""

        assertNull(ServerDiscovery.parseResponse(zero, "192.168.1.50"))
        assertNull(ServerDiscovery.parseResponse(tooHigh, "192.168.1.50"))
        assertNull(ServerDiscovery.parseResponse(negative, "192.168.1.50"))
    }

    @Test
    fun parseResponse_toleratesUnknownFields() {
        val raw = """{"Service":"playnite-companion","Name":"Den","Port":9999,"Version":"2.0.0","ApiVersion":2,"Extra":"ignored","Nested":{"a":1}}"""

        val server = ServerDiscovery.parseResponse(raw, "192.168.1.60")

        assertNotNull(server)
        assertEquals("Den", server!!.name)
        assertEquals("192.168.1.60", server.host)
        assertEquals(9999, server.port)
        assertEquals("2.0.0", server.version)
    }

    @Test
    fun parseResponse_rejectsBlankRaw() {
        assertNull(ServerDiscovery.parseResponse("", "192.168.1.50"))
        assertNull(ServerDiscovery.parseResponse("   ", "192.168.1.50"))
        assertNull(ServerDiscovery.parseResponse("\n\t ", "192.168.1.50"))
    }

    @Test
    fun requestPayload_matchesProtocolConstant() {
        assertEquals("PLAYNITE_COMPANION_DISCOVER", ServerDiscovery.REQUEST_PAYLOAD)
        assertEquals(9998, ServerDiscovery.DISCOVERY_PORT)
        assertTrue(ServerDiscovery.REQUEST_PAYLOAD.all { it.code in 0..127 })
    }
}
