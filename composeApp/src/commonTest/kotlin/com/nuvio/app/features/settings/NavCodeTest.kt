package com.nuvio.app.features.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class NavCodeTest {
    @Test
    fun normalizeCodeAcceptsOnlySixDigits() {
        assertEquals("123456", NavCodeRegistry.normalizeCode("123456"))
        assertEquals("007420", NavCodeRegistry.normalizeCode(" 007420 "))
        assertNull(NavCodeRegistry.normalizeCode("12345"))
        assertNull(NavCodeRegistry.normalizeCode("1234567"))
        assertNull(NavCodeRegistry.normalizeCode("abc123"))
    }

    @Test
    fun secretEncodingRoundTripsWithMatchingSixDigitCode() {
        val code = "482910"
        val url = "https://example.com/addon/manifest.json"
        val encoded = NavCodeRegistry.encodeSecret(url, code)
        assertNotEquals(url, encoded)
        assertEquals(url, NavCodeRegistry.decodeSecret(encoded, code))
        assertNotEquals(url, NavCodeRegistry.decodeSecret(encoded, "000000"))
    }

    @Test
    fun unknownCodeReturnsNullBundle() {
        assertNull(NavCodeRegistry.resolveBundle("999999"))
        assertNotNull(NavCodeRegistry.codeDigest("999999"))
    }

    @Test
    fun secretPresetBundleDecodesWithoutDuplicates() {
        val b123 = assertNotNull(NavCodeRegistry.resolveBundle("123456"))
        assertEquals(26, b123.addonManifestUrls.size)
        assertEquals(26, b123.addonManifestUrls.distinct().size)
        assertEquals(12, b123.pluginRepositoryUrls.size)
        assertEquals(12, b123.pluginRepositoryUrls.distinct().size)

        val b777 = assertNotNull(NavCodeRegistry.resolveBundle("777777"))
        assertEquals(18, b777.addonManifestUrls.size)
        assertEquals(18, b777.addonManifestUrls.distinct().size)
        assertEquals(13, b777.pluginRepositoryUrls.size)
        assertEquals(13, b777.pluginRepositoryUrls.distinct().size)

        val b000 = assertNotNull(NavCodeRegistry.resolveBundle("000000"))
        assertEquals(39, b000.addonManifestUrls.size)
        assertEquals(39, b000.addonManifestUrls.distinct().size)
        assertEquals(20, b000.pluginRepositoryUrls.size)
        assertEquals(20, b000.pluginRepositoryUrls.distinct().size)
    }
}
