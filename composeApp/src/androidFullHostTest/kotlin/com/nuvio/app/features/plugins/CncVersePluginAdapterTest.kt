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
    fun normalizeManifestUrlDoesNotForceManifestJson() {
        val pastebinUrl = "https://pastebin.com/raw/Cd2g2tfz"
        assertEquals(pastebinUrl, PluginUrlNormalizer.normalizeManifestUrl(pastebinUrl))

        assertEquals(
            "https://plugins.example.com/repo",
            PluginUrlNormalizer.normalizeManifestUrl("https://plugins.example.com/repo/"),
        )
        assertEquals(
            "https://plugins.example.com/repo?v=2",
            PluginUrlNormalizer.normalizeManifestUrl("plugins.example.com/repo?v=2#top"),
        )
        assertEquals(
            "https://plugins.example.com/repo/manifest.json?v=2",
            PluginUrlNormalizer.manifestFallbackUrl("https://plugins.example.com/repo?v=2"),
        )
        assertEquals(
            null,
            PluginUrlNormalizer.manifestFallbackUrl("https://plugins.example.com/repo/manifest.json"),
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

        val directArrayJson = """
            [
              {
                "name": "CineVoodProvider",
                "internalName": "CineVoodProvider",
                "url": "https://example.com/CineVoodProvider.cs3",
                "version": 9,
                "language": "hi",
                "tvTypes": ["Movie", "TvSeries"],
                "status": 1
              }
            ]
        """.trimIndent()
        val directParsed = PluginFormatDetector.parseManifest(
            directArrayJson,
            "https://pastebin.com/raw/Cd2g2tfz",
        )
        assertIs<ParsedRepositoryManifest.DirectCncVerseList>(directParsed)
        assertEquals("Cd2g2tfz", directParsed.name)
        assertEquals(1, directParsed.entries.size)
        assertEquals("CineVoodProvider", directParsed.entries[0].name)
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

        val cs3Compatible = CncVerseProviderAdapter.adapt(
            entry = entries[0],
            repositoryUrl = "https://example.com/CNC.json",
            resolvedDownloadUrl = PluginUrlNormalizer.resolveUrl(listUrl, entries[0].url),
            fetchedJsCode = null,
            previousScraper = null,
            cs3Supported = true,
            cs3Downloaded = true,
        )
        assertTrue(cs3Compatible.isCompatible)
        assertTrue(cs3Compatible.enabled)
        assertTrue(cs3Compatible.isCs3Plugin)
        assertEquals(PluginProviderCompatibility.COMPATIBLE, cs3Compatible.compatibility)
        assertEquals(null, cs3Compatible.unsupportedReason)
        assertEquals("", cs3Compatible.code)
        assertEquals(listOf("tv", "movie"), cs3Compatible.supportedTypes)
        assertEquals("12", cs3Compatible.version)
        assertEquals("sha256-5ce4df1", cs3Compatible.fileHash)

        val cs3UnsupportedPlatform = CncVerseProviderAdapter.adapt(
            entry = entries[0],
            repositoryUrl = "https://example.com/CNC.json",
            resolvedDownloadUrl = PluginUrlNormalizer.resolveUrl(listUrl, entries[0].url),
            fetchedJsCode = null,
            previousScraper = null,
            cs3Supported = false,
            cs3Downloaded = false,
        )
        assertFalse(cs3UnsupportedPlatform.isCompatible)
        assertFalse(cs3UnsupportedPlatform.enabled)
        assertEquals(PluginProviderCompatibility.UNSUPPORTED, cs3UnsupportedPlatform.compatibility)
        assertTrue(cs3UnsupportedPlatform.unsupportedReason?.contains(".cs3") == true)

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
