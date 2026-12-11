package com.nuvio.app.features.player

import androidx.compose.ui.graphics.asComposeImageBitmap
import com.sun.jna.NativeLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.factory.MediaPlayerFactory

class DesktopPlayerSurfaceTest {
    @Test
    fun parseVlcTrackLanguage_extractsBracketedLanguageAndIgnoresUnd() {
        assertEquals("Hindi", parseVlcTrackLanguage("Track 1 - [Hindi]"))
        assertEquals("English", parseVlcTrackLanguage("Audio 2 [English]"))
        assertNull(parseVlcTrackLanguage("Track 3 - [und]"))
        assertNull(parseVlcTrackLanguage("Stereo"))
        assertNull(parseVlcTrackLanguage(null))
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
