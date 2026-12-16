package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoQualitySelectionTest {
    @Test
    fun singleVariantStreamFallsBackToUnsupportedDefault() {
        val single = listOf(
            RawVideoQualityCandidate(id = "0:0", width = 1920, height = 1080, bitrate = 5_000_000, isSelected = true),
        )
        val options = buildVideoQualityOptions(single)
        assertTrue(options.isEmpty())
        assertEquals(
            "Default",
            resolveVideoQualityShortLabel(options, isAuto = true, selectedId = null),
        )
    }

    @Test
    fun multiVariantStreamSortsDescendingAndDisambiguatesSameResolutionByBitrate() {
        val variants = listOf(
            RawVideoQualityCandidate(id = "0:0", width = 854, height = 480, bitrate = 1_200_000),
            RawVideoQualityCandidate(id = "0:1", width = 1920, height = 1080, bitrate = 4_000_000),
            RawVideoQualityCandidate(id = "0:2", width = 1920, height = 1080, bitrate = 8_000_000, isSelected = true),
            RawVideoQualityCandidate(id = "0:3", width = 3840, height = 2160, bitrate = 16_000_000),
            RawVideoQualityCandidate(id = "0:4", width = 1280, height = 720, bitrate = 2_500_000),
        )

        val options = buildVideoQualityOptions(variants)
        assertEquals(5, options.size)
        assertEquals("2160p", options[0].label)
        assertEquals("1080p · 8.0 Mbps", options[1].label)
        assertEquals("1080p · 4.0 Mbps", options[2].label)
        assertEquals("720p", options[3].label)
        assertEquals("480p", options[4].label)

        assertEquals(
            "Auto",
            resolveVideoQualityShortLabel(options, isAuto = true, selectedId = null),
        )
        assertEquals(
            "1080p",
            resolveVideoQualityShortLabel(options, isAuto = false, selectedId = "0:2"),
        )
    }
}
