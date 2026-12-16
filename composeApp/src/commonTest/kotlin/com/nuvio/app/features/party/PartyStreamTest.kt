package com.nuvio.app.features.party

import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.downloads.DownloadStatus
import com.nuvio.app.features.streams.StreamBadge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartyStreamTest {
    private val stream = PartyStream(
        mediaKey = "movie|tt1||",
        url = "https://cdn.example.com/movie.mkv",
        headers = mapOf("Referer" to "https://example.com"),
        responseHeaders = mapOf("Content-Type" to "video/x-matroska"),
        name = "TB HD",
        description = "Movie 2017\n1.5 GB",
        addonName = "Torrentio",
        addonId = "addon:torrentio",
        addonLogo = "https://example.com/logo.png",
        filename = "movie.mkv",
        videoSize = 1_500_000_000L,
        bingeGroup = "torrentio|720p",
        badges = listOf(StreamBadge(name = "HDR", imageURL = "https://example.com/hdr.png")),
    )

    @Test
    fun remoteLinksCanBeShared() {
        assertTrue(isShareableStreamUrl("https://cdn.example.com/movie.mkv"))
        assertTrue(isShareableStreamUrl("http://192.168.1.20:8096/video"))
    }

    @Test
    fun localAndNonWebLinksCannotBeShared() {
        assertFalse(isShareableStreamUrl("http://127.0.0.1:11470/stream"))
        assertFalse(isShareableStreamUrl("http://localhost:8080/video"))
        assertFalse(isShareableStreamUrl("http://[::1]:8080/video"))
        assertFalse(isShareableStreamUrl("http://0.0.0.0/video"))
        assertFalse(isShareableStreamUrl("file:///data/movie.mkv"))
        assertFalse(isShareableStreamUrl("magnet:?xt=urn:btih:abc"))
    }

    @Test
    fun sharedStreamKeepsCardDetailsAndHeaders() {
        val item = stream.toStreamItem()
        assertEquals("https://cdn.example.com/movie.mkv", item.playableDirectUrl)
        assertEquals("TB HD", item.streamLabel)
        assertEquals("Movie 2017\n1.5 GB", item.streamSubtitle)
        assertEquals("Torrentio", item.addonName)
        assertEquals("https://example.com/logo.png", item.addonLogo)
        assertEquals(1_500_000_000L, item.behaviorHints.videoSize)
        assertEquals("movie.mkv", item.behaviorHints.filename)
        assertEquals(mapOf("Referer" to "https://example.com"), item.behaviorHints.proxyHeaders?.request)
        assertEquals("HDR", item.badges.single().name)
        assertFalse(item.isTorrentStream)
    }

    @Test
    fun guestsGetTheHostClearKeys() {
        val keys = "00112233445566778899aabbccddeeff:ffeeddccbbaa99887766554433221100"
        val payload = PartyApi.json.encodeToString(PartyStream.serializer(), stream.copy(clearKeys = keys))
        assertTrue(payload.contains("\"clear_keys\""))
        val decoded = PartyApi.json.decodeFromString(PartyStream.serializer(), payload)
        assertEquals(keys, decoded.toStreamItem().behaviorHints.clearKeys)
    }

    @Test
    fun sharedStreamSurvivesTheWire() {
        val encoded = PartyApi.json.encodeToString(PartyStream.serializer(), stream)
        assertEquals(stream, PartyApi.json.decodeFromString(PartyStream.serializer(), encoded))
    }

    @Test
    fun matchesDownloadedTitleOnlyWhenCompletedForExactTitleAndEpisode() {
        val movieDownload = DownloadItem(
            id = "dl_movie",
            contentType = "movie",
            parentMetaId = "tt1375666",
            parentMetaType = "movie",
            videoId = "tt1375666",
            title = "Inception",
            streamTitle = "Inception.1080p.mkv",
            providerName = "Torrentio",
            sourceUrl = "https://cdn.example.com/inception.mkv",
            localFileUri = "file:///downloads/inception.mkv",
            fileName = "inception.mkv",
            status = DownloadStatus.Completed,
            createdAtEpochMs = 1L,
            updatedAtEpochMs = 1L,
        )
        val episode1Download = DownloadItem(
            id = "dl_s1e1",
            contentType = "series",
            parentMetaId = "tt0944947",
            parentMetaType = "series",
            videoId = "tt0944947:1:1",
            title = "Game of Thrones",
            seasonNumber = 1,
            episodeNumber = 1,
            episodeTitle = "Winter Is Coming",
            streamTitle = "GoT.S01E01.mkv",
            providerName = "Torrentio",
            sourceUrl = "https://cdn.example.com/s01e01.mkv",
            localFileUri = "file:///downloads/s01e01.mkv",
            fileName = "s01e01.mkv",
            status = DownloadStatus.Completed,
            createdAtEpochMs = 2L,
            updatedAtEpochMs = 2L,
        )
        val incompleteOtherMovie = movieDownload.copy(
            id = "dl_other",
            parentMetaId = "tt9999999",
            videoId = "tt9999999",
            title = "Other Movie",
            status = DownloadStatus.Downloading,
            localFileUri = null,
        )
        val items = listOf(movieDownload, episode1Download, incompleteOtherMovie)

        assertEquals(
            movieDownload,
            matchPlayableDownloadForPartyMedia(
                items,
                PartyMedia(type = "movie", metaId = "tt1375666", metaType = "movie", videoId = "tt1375666"),
            ),
        )
        assertEquals(
            episode1Download,
            matchPlayableDownloadForPartyMedia(
                items,
                PartyMedia(
                    type = "series",
                    metaId = "tt0944947",
                    metaType = "series",
                    videoId = "other-addon:1:1",
                    season = 1,
                    episode = 1,
                ),
            ),
        )
        assertNull(
            matchPlayableDownloadForPartyMedia(
                items,
                PartyMedia(
                    type = "series",
                    metaId = "tt0944947",
                    metaType = "series",
                    videoId = "tt0944947:1:2",
                    season = 1,
                    episode = 2,
                ),
            ),
        )
        assertNull(
            matchPlayableDownloadForPartyMedia(
                items,
                PartyMedia(type = "movie", metaId = "tt9999999", metaType = "movie", videoId = "tt9999999"),
            ),
        )
    }
}
