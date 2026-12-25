package com.example.playnitecompanion.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerUrlTest {

    @Test
    fun normalize_addsHttpSchemeWhenMissing() {
        assertEquals("http://192.168.1.222:9999", ServerUrl.normalize("192.168.1.222:9999"))
        assertEquals("http://localhost:9999", ServerUrl.normalize("localhost:9999"))
    }

    @Test
    fun normalize_trimsWhitespaceAndTrailingSlashes() {
        assertEquals(
            "http://192.168.1.222:9999",
            ServerUrl.normalize("  http://192.168.1.222:9999/  "),
        )
        assertEquals(
            "http://192.168.1.222:9999/bridge",
            ServerUrl.normalize("http://192.168.1.222:9999/bridge///"),
        )
    }

    @Test
    fun normalize_lowercasesHostOnly() {
        assertEquals(
            "http://my-pc.local:9999/Bridge",
            ServerUrl.normalize("HTTP://My-PC.Local:9999/Bridge/"),
        )
    }

    @Test
    fun normalize_keepsHttpsAddresses() {
        assertEquals(
            "https://playnite.example.com",
            ServerUrl.normalize("https://playnite.example.com/"),
        )
    }

    @Test
    fun normalize_rejectsBlankInput() {
        assertNull(ServerUrl.normalize(""))
        assertNull(ServerUrl.normalize("   "))
    }

    @Test
    fun normalize_rejectsNonHttpSchemes() {
        assertNull(ServerUrl.normalize("ftp://192.168.1.222:9999"))
        assertNull(ServerUrl.normalize("file:///tmp/library.json"))
        assertNull(ServerUrl.normalize("ws://192.168.1.222:9999"))
    }

    @Test
    fun normalize_rejectsQueryStrings() {
        assertNull(ServerUrl.normalize("http://192.168.1.222:9999?page=2"))
        assertNull(ServerUrl.normalize("http://192.168.1.222:9999/games?sort=name"))
    }

    @Test
    fun normalize_rejectsFragments() {
        assertNull(ServerUrl.normalize("http://192.168.1.222:9999#library"))
        assertNull(ServerUrl.normalize("http://192.168.1.222:9999/games#top"))
    }

    @Test
    fun normalize_acceptsDefaultAddress() {
        assertEquals(ServerUrl.DEFAULT, ServerUrl.normalize(ServerUrl.DEFAULT))
    }
}

