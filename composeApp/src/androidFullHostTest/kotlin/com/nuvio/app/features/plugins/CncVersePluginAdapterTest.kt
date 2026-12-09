package com.nuvio.app.features.plugins

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CncVersePluginAdapterTest {
    @Test
    fun normalizeManifestUrlPreservesDirectJsonAndCncJsonUrls() {
        val cncUrl = "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json"
        assertEquals(cncUrl, PluginUrlNormalizer.normalizeManifestUrl(cncUrl))

        val withQueryAndFragment = "$cncUrl?token=abc123#section"
        assertEquals("$cncUrl?token=abc123", PluginUrlNormalizer.normalizeManifestUrl(withQueryAndFragment))

        val nuvioManifest = "https://plugins.example.com/repo/manifest.json"
        assertEquals(nuvioManifest, PluginUrlNormalizer.normalizeManifestUrl(nuvioManifest))
    }

    @Test
    fun normalizeManifestUrlAppendsManifestJsonOnlyWhenNotJson() {
        assertEquals(
            "https://plugins.example.com/repo/manifest.json",
            PluginUrlNormalizer.normalizeManifestUrl("https://plugins.example.com/repo/"),
        )
        assertEquals(
            "https://plugins.example.com/repo/manifest.json?v=2",
            PluginUrlNormalizer.normalizeManifestUrl("plugins.example.com/repo?v=2#top"),
        )
    }

    @Test
    fun normalizeManifestUrlRejectsInvalidSchemesAndHosts() {
        assertFailsWith<IllegalArgumentException> {
            PluginUrlNormalizer.normalizeManifestUrl("ftp://plugins.example.com/CNC.json")
        }
        assertFailsWith<IllegalArgumentException> {
            PluginUrlNormalizer.normalizeManifestUrl("   ")
        }
        assertFailsWith<IllegalArgumentException> {
            PluginUrlNormalizer.normalizeManifestUrl("https://invalidhost")
        }
    }

    @Test
    fun formatDetectorParsesNuvioAndCncVerseManifests() {
        val nuvioJson = """
            {
              "name": "NavPlay Official",
              "version": "1.2.0",
              "description": "JS scrapers",
              "scrapers": [
                {
                  "id": "demo",
                  "name": "Demo JS",
                  "version": "1.0.0",
                  "filename": "demo.js"
                }
              ]
            }
        """.trimIndent()

        val nuvioParsed = PluginFormatDetector.parseManifest(nuvioJson, "https://example.com/manifest.json")
        assertIs<ParsedRepositoryManifest.Nuvio>(nuvioParsed)
        assertEquals("NavPlay Official", nuvioParsed.manifest.name)
        assertEquals(1, nuvioParsed.manifest.scrapers.size)

        val cncJson = """
            {
              "name": "CNC Repo(All Language)",
              "iconUrl": "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/cnc.png",
              "description": "All Language Contents",
              "manifestVersion": 1,
              "pluginLists": [
                "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/plugins.json"
              ]
            }
        """.trimIndent()

        val cncParsed = PluginFormatDetector.parseManifest(
            cncJson,
            "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/refs/heads/builds/CNC.json",
        )
        assertIs<ParsedRepositoryManifest.CncVerse>(cncParsed)
        assertEquals("CNC Repo(All Language)", cncParsed.manifest.name)
        assertEquals(1, cncParsed.manifest.pluginLists.size)
    }

    @Test
    fun cncVerseAdapterMarksCs3AsUnsupportedAndJsAsCompatible() {
        val listJson = """
            [
              {
                "iconUrl": "https://anikototv.to/favicon.png",
                "fileHash": "sha256-5ce4df1",
                "apiVersion": 1,
                "status": 1,
                "language": "en",
                "authors": ["NivinCNC"],
                "tvTypes": ["Anime", "AnimeMovie", "OVA"],
                "version": 12,
                "internalName": "AniKoto",
                "url": "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/AniKoto.cs3",
                "name": "AniKoto"
              },
              {
                "internalName": "JsDemo",
                "url": "JsDemo.js",
                "name": "JsDemo",
                "version": "2",
                "language": "hi",
                "tvTypes": ["Movie", "TvSeries"],
                "status": 1
              }
            ]
        """.trimIndent()

        val listUrl = "https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/plugins.json"
        val entries = PluginFormatDetector.parseCncVersePluginList(listJson, listUrl)
        assertEquals(2, entries.size)

        val cs3Adapted = CncVerseProviderAdapter.adapt(
            entry = entries[0],
            repositoryUrl = "https://example.com/CNC.json",
            resolvedDownloadUrl = PluginUrlNormalizer.resolveUrl(listUrl, entries[0].url),
            fetchedJsCode = null,
            previousScraper = null,
        )
        assertFalse(cs3Adapted.isCompatible)
        assertFalse(cs3Adapted.enabled)
        assertEquals(PluginProviderCompatibility.UNSUPPORTED, cs3Adapted.compatibility)
        assertTrue(cs3Adapted.unsupportedReason?.contains(".cs3") == true)
        assertEquals("", cs3Adapted.code)
        assertEquals(listOf("tv", "movie"), cs3Adapted.supportedTypes)
        assertEquals("12", cs3Adapted.version)
        assertEquals("sha256-5ce4df1", cs3Adapted.fileHash)

        val jsUrl = PluginUrlNormalizer.resolveUrl(listUrl, entries[1].url)
        assertEquals("https://raw.githubusercontent.com/NivinCNC/CNCVerse-Cloud-Stream-Extension/builds/JsDemo.js", jsUrl)
        val jsAdapted = CncVerseProviderAdapter.adapt(
            entry = entries[1],
            repositoryUrl = "https://example.com/CNC.json",
            resolvedDownloadUrl = jsUrl,
            fetchedJsCode = "function getStreams() { return []; }",
            previousScraper = null,
        )
        assertTrue(jsAdapted.isCompatible)
        assertTrue(jsAdapted.enabled)
        assertEquals(PluginProviderCompatibility.COMPATIBLE, jsAdapted.compatibility)
        assertEquals(listOf("movie", "tv"), jsAdapted.supportedTypes)
    }
}
