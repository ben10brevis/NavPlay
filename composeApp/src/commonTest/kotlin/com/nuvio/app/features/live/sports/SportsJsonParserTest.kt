package com.nuvio.app.features.live.sports

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SportsJsonParserTest {

    @Test
    fun parsesValidCatalogAndClassifiesChannels() {
        val json = """
            {
              "last_updated": "22/12/2026, 8:41:17 pm",
              "announcement": "Service notice",
              "channels": [
                {
                  "id": "STEN1",
                  "name": "Sony Sports 1 HD",
                  "stream_url": "https://example.com/sten1/manifest.mpd",
                  "cookie": "__hdnea__=sample_cookie",
                  "cookie_expire": 1999999999,
                  "key_id": "00112233445566778899aabbccddeeff",
                  "key": "ffeeddccbbaa99887766554433221100",
                  "sonuxs": "NavPlayTestAgent/1.0"
                },
                {
                  "id": "STENTU",
                  "name": "Sony Sports 4 Telugu",
                  "stream_url": "https://example.com/stentu/manifest.mpd"
                },
                {
                  "id": "STAR_TAMIL",
                  "name": "Star Sports 1 Tamil SD",
                  "stream_url": "https://example.com/startamil/index.m3u8"
                },
                {
                  "id": "INVALID_MISSING_URL",
                  "name": "Broken Channel"
                },
                {
                  "id": "INVALID_SCHEME",
                  "name": "Bad Scheme",
                  "stream_url": "ftp://example.com/stream.mpd"
                }
              ]
            }
        """.trimIndent()

        val result = SportsJsonParser.parseCatalog(json, fetchedAtEpochMs = 123456L)
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()

        assertEquals("22/12/2026, 8:41:17 pm", payload.lastUpdated)
        assertEquals("Service notice", payload.announcement)
        assertEquals(3, payload.channels.size)

        val sony1 = payload.channels[0]
        assertEquals("STEN1", sony1.id)
        assertEquals(SportsNetworkGroup.SONY_SPORTS, sony1.networkGroup)
        assertEquals(SportsQualityBadge.HD, sony1.qualityBadge)
        assertEquals("dash", sony1.streamTypeHint)
        assertTrue(sony1.authConfig.hasCookie)
        assertTrue(sony1.authConfig.hasClearKey)
        assertFalse(sony1.authConfig.isSessionLikelyExpired(nowEpochSeconds = 1800000000L))
        assertTrue(sony1.authConfig.isSessionLikelyExpired(nowEpochSeconds = 2000000000L))

        // Verify redaction in toString()
        assertFalse(sony1.authConfig.toString().contains("sample_cookie"))
        assertFalse(sony1.authConfig.toString().contains("00112233445566778899aabbccddeeff"))
        assertTrue(sony1.authConfig.toString().contains("REDACTED"))

        val sonyTelugu = payload.channels[1]
        assertEquals("Telugu", sonyTelugu.language)
        assertNull(sonyTelugu.qualityBadge)

        val starTamil = payload.channels[2]
        assertEquals(SportsNetworkGroup.STAR_SPORTS, starTamil.networkGroup)
        assertEquals("Tamil", starTamil.language)
        assertEquals(SportsQualityBadge.SD, starTamil.qualityBadge)
        assertEquals("hls", starTamil.streamTypeHint)
    }

    @Test
    fun handlesMalformedJsonGracefully() {
        val result = SportsJsonParser.parseCatalog("{ not valid json", fetchedAtEpochMs = 0L)
        assertTrue(result.isFailure)
    }

    @Test
    fun handlesMissingChannelsArrayGracefully() {
        val result = SportsJsonParser.parseCatalog("""{"last_updated":"now"}""", fetchedAtEpochMs = 0L)
        assertTrue(result.isFailure)
    }

    @Test
    fun deduplicatesChannelsById() {
        val json = """
            {
              "channels": [
                {"id": "CH1", "name": "Channel One", "stream_url": "https://example.com/1.mpd"},
                {"id": "CH1", "name": "Channel One Duplicate", "stream_url": "https://example.com/2.mpd"}
              ]
            }
        """.trimIndent()
        val payload = SportsJsonParser.parseCatalog(json, 0L).getOrThrow()
        assertEquals(1, payload.channels.size)
        assertEquals("Channel One", payload.channels.first().name)
    }

    @Test
    fun parsesSonuxsArrayOfClearKeyPairsWhenKeyIdAndKeyAreNull() {
        val json = """
            {
              "channels": [
                {
                  "id": "STEN1",
                  "name": "Sony Sports 1 HD",
                  "stream_url": "https://jiotvpllive.cdn.jio.com/bpk-tv/SonySportsTen1HDSTB_BTS/WDVLive/index.mpd",
                  "cookie": "__hdnea__=sample",
                  "key_id": null,
                  "key": null,
                  "sonuxs": [
                    "3cd96ce073bb51428a454251943143b8:9cf359bd8e323b05248caacc2b4da6c9",
                    "4ad1bbe0ba195aceb58a6e5f1ee3cc6f:4804a8a9a97bb14b0488e08942ab85e3",
                    "3cd96ce073bb51428a454251943143b8:9cf359bd8e323b05248caacc2b4da6c9"
                  ]
                }
              ]
            }
        """.trimIndent()

        val payload = SportsJsonParser.parseCatalog(json, 0L).getOrThrow()
        assertEquals(1, payload.channels.size)
        val channel = payload.channels.first()
        assertTrue(channel.authConfig.hasClearKey)
        assertEquals(
            "3cd96ce073bb51428a454251943143b8:9cf359bd8e323b05248caacc2b4da6c9," +
                "4ad1bbe0ba195aceb58a6e5f1ee3cc6f:4804a8a9a97bb14b0488e08942ab85e3",
            channel.authConfig.clearKeyPairs,
        )
        assertNull(channel.authConfig.customHeaderToken)
    }
}
