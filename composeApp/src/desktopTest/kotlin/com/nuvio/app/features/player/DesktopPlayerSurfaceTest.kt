package com.nuvio.app.features.player

import androidx.compose.ui.graphics.asComposeImageBitmap
import com.sun.jna.NativeLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory

class DesktopPlayerSurfaceTest {
    @Test
    fun resolveDesktopMediaSourceMrl_preservesHttpAndConvertsFileUri() {
        assertEquals(
            "https://example.com/movie.mkv",
            resolveDesktopMediaSourceMrl("https://example.com/movie.mkv"),
        )
        val temp = File.createTempFile("navplay-test", ".mp4")
        try {
            val resolved = resolveDesktopMediaSourceMrl(temp.toURI().toString())
            assertTrue(resolved.endsWith(temp.name))
        } finally {
            temp.delete()
        }
    }

    @Test
    fun parseVlcTrackLanguage_extractsBracketedLanguageAndIgnoresUnd() {
        assertEquals("Hindi", parseVlcTrackLanguage("Track 1 - [Hindi]"))
        assertEquals("English", parseVlcTrackLanguage("Audio 2 [English]"))
        assertNull(parseVlcTrackLanguage("Track 3 - [und]"))
        assertNull(parseVlcTrackLanguage("Stereo"))
        assertNull(parseVlcTrackLanguage(null))
    }

    @Test
    fun buildDesktopAudioTracks_fallsBackToMediaInfoAndSelectsPreferredLanguage() {
        val fallbackTracks = buildDesktopAudioTracks(
            descriptions = emptyList(),
            mediaTracks = listOf(
                DesktopVlcMediaTrackInfo(id = 1, language = "eng", description = null, codecName = "ac3", channels = 6),
                DesktopVlcMediaTrackInfo(id = 2, language = "hin", description = "Hindi Dub", codecName = "aac", channels = 2),
            ),
            selectedTrackId = 1,
        )
        assertEquals(2, fallbackTracks.size)
        assertEquals("eng (AC3 5.1)", fallbackTracks[0].label)
        assertTrue(fallbackTracks[0].isSelected)
        assertEquals("Hindi Dub (AAC Stereo)", fallbackTracks[1].label)

        val preferred = findPreferredDesktopAudioTrack(fallbackTracks, listOf("hi", "en"))
        assertEquals(2, preferred?.index)
    }

    @Test
    fun buildDesktopSubtitleTracks_attachesCodecBadgeFromMediaInfo() {
        val subs = buildDesktopSubtitleTracks(
            descriptions = listOf(DesktopVlcTrackDescription(id = 4, description = "Track 1 - [English]")),
            mediaTracks = listOf(DesktopVlcMediaTrackInfo(id = 4, language = "en", description = null, codecName = "ass")),
            selectedTrackId = 4,
        )
        assertEquals(1, subs.size)
        assertEquals("en", subs.first().language)
        assertEquals(SubtitleFormatBadge.ASS, subs.first().formatBadge)
        assertTrue(subs.first().isSelected)
    }

    @Test
    fun skiaReusableBitmap_installPixelsAndComposeImageBitmapWorks() {
        val info = ImageInfo(64, 64, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        val pixels = ByteArray(64 * 64 * 4) { 0x40 }
        val bmp = Bitmap().apply { allocPixels(info) }
        try {
            val composeBmp = bmp.asComposeImageBitmap()
            assertEquals(64, composeBmp.width)
            assertEquals(64, composeBmp.height)
            bmp.installPixels(info, pixels, 64 * 4)
            bmp.notifyPixelsChanged()
            assertNotNull(composeBmp)
        } finally {
            bmp.close()
        }
    }

    @Test
    fun vlcFactoryInitializesWithDesktopFlagsWhenVlcPresent() {
        val vlcDir = listOf(
            "C:\\Program Files\\VideoLAN\\VLC",
            "C:\\Program Files (x86)\\VideoLAN\\VLC",
        ).firstOrNull { File(it, "libvlc.dll").isFile } ?: return

        NativeLibrary.addSearchPath("libvlc", vlcDir)
        NativeLibrary.addSearchPath("libvlccore", vlcDir)
        val factory = MediaPlayerFactory(
            "--no-video-title-show",
            "--quiet",
            "--no-osd",
            "--avcodec-hw=none",
            "--avcodec-threads=4",
            "--network-caching=800",
            "--file-caching=300",
        )
        val player = factory.mediaPlayers().newEmbeddedMediaPlayer()
        try {
            assertNotNull(player)
        } finally {
            player.release()
            factory.release()
        }
    }
}
