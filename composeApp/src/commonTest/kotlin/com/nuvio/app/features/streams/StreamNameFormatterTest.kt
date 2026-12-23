package com.nuvio.app.features.streams

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StreamNameFormatterTest {
    @Test
    fun `formats blank stream name with quality and server`() {
        val stream = StreamItem(
            name = null,
            description = "Movie.2025.2160p.DV.HEVC.10bit.Atmos.mkv",
            url = "https://fsl.example.com/video.m3u8",
            addonName = "Movy",
            addonId = "plugin:movy",
        )
        val formatted = StreamNameFormatter.format(stream)
        assertEquals("4K", formatted.qualityTag)
        assertEquals("FSL R2", formatted.serverLabel)
        assertEquals("[4K] FSL R2", formatted.displayTitle)
        assertTrue("DV" in formatted.techTags)
        assertTrue("HEVC" in formatted.techTags)
        assertTrue("10-bit" in formatted.techTags)
        assertTrue("Atmos" in formatted.techTags)
        assertTrue("Adaptive HLS" in formatted.techTags)
    }

    @Test
    fun `appends detected server to named stream when missing`() {
        val stream = StreamItem(
            name = "4KHDHub 1080p",
            description = "HDR10 HEVC Direct MP4",
            url = "https://pixeldrain.com/api/file/abc",
            addonName = "4KHDHub",
            addonId = "plugin:4khdhub",
        )
        val formatted = StreamNameFormatter.format(stream)
        assertEquals("1080p", formatted.qualityTag)
        assertEquals("Pixeldrain", formatted.serverLabel)
        assertEquals("4KHDHub 1080p • Pixeldrain", formatted.displayTitle)
        assertTrue("HDR" in formatted.techTags)
        assertTrue("HEVC" in formatted.techTags)
    }

    @Test
    fun `formats instant chip label when cached`() {
        val stream = StreamItem(
            name = "Torrentio 4K",
            addonName = "Torrentio",
            addonId = "addon:torrentio",
            debridCacheStatus = StreamDebridCacheStatus(
                providerId = "realdebrid",
                providerName = "Real-Debrid",
                state = StreamDebridCacheState.CACHED,
            ),
        )
        val chip = StreamNameFormatter.instantChipLabel(stream)
        assertTrue(chip?.contains("Instant") == true)
        assertEquals(4, StreamNameFormatter.qualityRank(stream))
    }

    @Test
    fun `extracts multi audio and language tags`() {
        val stream = StreamItem(
            name = "UHDMovies 1080p",
            description = "Movie.2025.1080p.WEB-DL.Dual.Audio.Hindi.English.HEVC",
            addonName = "UHDMovies",
            addonId = "plugin:uhdmovies",
        )
        val formatted = StreamNameFormatter.format(stream)
        assertTrue("Multi-Audio" in formatted.techTags)
        assertTrue("WEB-DL" in formatted.techTags)
        assertTrue("HI" in formatted.techTags)
    }
}
