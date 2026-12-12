package com.nuvio.app.features.streams

import kotlin.test.Test
import kotlin.test.assertEquals

class StreamSearchAndLanguageFilterTest {
    private fun stream(
        name: String,
        description: String? = null,
        filename: String? = null,
        addonName: String = "Torrentio",
    ) = StreamItem(
        name = name,
        description = description,
        url = "https://example.com/video.mkv",
        addonName = addonName,
        addonId = addonName.lowercase(),
        behaviorHints = StreamBehaviorHints(filename = filename),
    )

    @Test
    fun languageFilterMatchesExplicitLanguageFirstThenMultiAudio() {
        val multi = stream("1080p", description = "Multi-Audio DD+ 5.1")
        val telugu = stream("1080p", description = "Telugu DD+ 5.1")
        val englishOnly = stream("1080p", description = "English Only")

        val filtered = StreamSearchAndLanguageMatcher.filterAndSortStreams(
            streams = listOf(multi, englishOnly, telugu),
            searchQuery = "",
            selectedLanguage = "Telugu",
        )

        assertEquals(listOf(telugu, multi), filtered)
    }

    @Test
    fun searchQueryMatchesAnyTextInStreamDetails() {
        val s1 = stream("4K HDR", description = "Telugu + Hindi Atmos", filename = "Movie.2026.Telugu.1080p.mkv")
        val s2 = stream("720p", description = "English WEB-DL")

        val filtered = StreamSearchAndLanguageMatcher.filterAndSortStreams(
            streams = listOf(s1, s2),
            searchQuery = "telugu atmos",
            selectedLanguage = null,
        )

        assertEquals(listOf(s1), filtered)
    }
}
