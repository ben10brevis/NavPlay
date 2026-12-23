package com.nuvio.app.features.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DirectMediaPlaybackTest {

    @Test
    fun normalizeNetworkStreamUrl_acceptsSupportedSchemesAndDomains() {
        assertEquals(
            "https://example.com/video.mp4",
            normalizeNetworkStreamUrl("  https://example.com/video.mp4  "),
        )
        assertEquals(
            "rtsp://192.168.1.10:554/stream",
            normalizeNetworkStreamUrl("RTSP://192.168.1.10:554/stream"),
        )
        assertEquals(
            "srt://10.0.0.5:9000",
            normalizeNetworkStreamUrl("srt://10.0.0.5:9000"),
        )
        assertEquals(
            "https://cdn.example.com/live/master.m3u8",
            normalizeNetworkStreamUrl("cdn.example.com/live/master.m3u8"),
        )
    }

    @Test
    fun normalizeNetworkStreamUrl_rejectsBlankOrUnsupportedInputs() {
        assertNull(normalizeNetworkStreamUrl(""))
        assertNull(normalizeNetworkStreamUrl("   "))
        assertNull(normalizeNetworkStreamUrl("not a valid url"))
        assertNull(normalizeNetworkStreamUrl("javascript:alert(1)"))
        assertNull(normalizeNetworkStreamUrl("https://"))
    }

    @Test
    fun deriveTitleFromFilename_stripsVideoExtension() {
        assertEquals("Movie.2025.1080p", deriveTitleFromFilename("Movie.2025.1080p.mkv"))
        assertEquals("clip", deriveTitleFromFilename("/storage/emulated/0/Movies/clip.mp4"))
        assertEquals("sample", deriveTitleFromFilename("sample"))
    }

    @Test
    fun deriveTitleFromStreamUrl_extractsFilenameOrHost() {
        assertEquals("BigBuckBunny", deriveTitleFromStreamUrl("https://example.com/videos/BigBuckBunny.mp4?token=123"))
        assertEquals("stream.example.com", deriveTitleFromStreamUrl("https://stream.example.com/live/playlist.m3u8"))
    }
}
