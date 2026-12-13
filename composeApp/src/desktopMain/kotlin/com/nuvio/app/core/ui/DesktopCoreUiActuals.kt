package com.nuvio.app.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SettingsInputComponent
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.Image
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import coil3.toBitmap
import com.nuvio.app.core.storage.DesktopStorageSupport
import okio.Path.Companion.toOkioPath
import java.io.File
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent
import kotlin.system.exitProcess

private const val CARD_DEPTH_STORE = "nuvio_card_depth_style"
private const val POSTER_STYLE_STORE = "nuvio_poster_card_style"

internal actual object CardDepthStyleStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload(CARD_DEPTH_STORE)
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload(CARD_DEPTH_STORE, payload)
}

internal actual object PosterCardStyleStorage {
    actual fun loadPayload(): String? = DesktopStorageSupport.loadPayload(POSTER_STYLE_STORE)
    actual fun savePayload(payload: String) = DesktopStorageSupport.savePayload(POSTER_STYLE_STORE, payload)
}

internal actual val nuvioPlatformExtraTopPadding: Dp = 0.dp
internal actual val nuvioPlatformExtraBottomPadding: Dp = 0.dp
internal actual val nuvioBottomNavigationExtraVerticalPadding: Dp = 4.dp

@Composable
internal actual fun nuvioBottomNavigationBarInsets(): WindowInsets = WindowInsets(0.dp)

@Composable
internal actual fun platformPhysicalTopInset(): Dp = 0.dp

@Composable
internal actual fun ResizeForKeyboard() = Unit

actual fun platformExitApp() {
    exitProcess(0)
}

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    val currentOnBack = rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose { }
        val dispatcher = KeyEventDispatcher { event ->
            if (event.id == KeyEvent.KEY_PRESSED && event.keyCode == KeyEvent.VK_ESCAPE) {
                currentOnBack.value()
                true
            } else {
                false
            }
        }
        val manager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
        manager.addKeyEventDispatcher(dispatcher)
        onDispose { manager.removeKeyEventDispatcher(dispatcher) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal actual fun NuvioNativeModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    containerColor: Color,
    contentColor: Color,
    showDragHandle: Boolean,
    fullHeight: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) = Unit

internal actual val usesNativeNuvioBottomSheet: Boolean = false

internal actual fun dismissNativeNuvioBottomSheet() = Unit

internal actual fun isLiquidGlassNativeTabBarSupported(): Boolean = false
internal actual fun publishLiquidGlassNativeTabBarEnabled(enabled: Boolean) = Unit
internal actual fun publishNativeTabBarVisible(visible: Boolean) = Unit
internal actual fun publishNativeSelectedTab(tabName: String) = Unit
internal actual fun publishNativeTabAccentColor(hexColor: String) = Unit
internal actual fun publishNativeTabTitles(home: String, search: String, library: String, profile: String) = Unit
internal actual fun publishNativeProfileTabIcon(
    name: String?,
    avatarColorHex: String?,
    avatarImageUrl: String?,
    avatarBackgroundColorHex: String?,
) = Unit

internal actual fun ImageLoader.Builder.configurePlatformImageLoader(): ImageLoader.Builder =
    crossfade(120)
        .memoryCache {
            MemoryCache.Builder()
                .maxSizeBytes(64L * 1024 * 1024)
                .build()
        }
        .diskCache {
            val cacheDir = File(DesktopStorageSupport.appDataDir, "image_cache").apply { mkdirs() }
            DiskCache.Builder()
                .directory(cacheDir.toOkioPath())
                .maxSizeBytes(150L * 1024 * 1024)
                .build()
        }
internal actual val platformProvidesImageLoader: Boolean = false

internal actual fun prepareArtworkBackdrop(image: Image): ImageBitmap =
    image.toBitmap().asComposeImageBitmap()

internal actual fun sampleBackdropPixels(image: Image, targetWidth: Int): SampledPixels? {
    val bmp = runCatching { image.toBitmap() }.getOrNull() ?: return null
    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return null
    val bytes = runCatching { bmp.readPixels() }.getOrNull() ?: return null
    val pixels = IntArray(w * h)
    var i = 0
    var p = 0
    while (p < pixels.size && i + 3 < bytes.size) {
        val b = bytes[i].toInt() and 0xFF
        val g = bytes[i + 1].toInt() and 0xFF
        val r = bytes[i + 2].toInt() and 0xFF
        val a = bytes[i + 3].toInt() and 0xFF
        pixels[p] = (a shl 24) or (r shl 16) or (g shl 8) or b
        i += 4
        p += 1
    }
    return downsampleArgb(pixels, w, h, targetWidth)
}

internal actual val ashSwarmMaxGrainBudget: Int = 80

internal actual class AshSwarmRenderer actual constructor(maxGrains: Int) {
    actual fun draw(
        scope: DrawScope,
        count: Int,
        centersX: FloatArray,
        centersY: FloatArray,
        halfWidths: FloatArray,
        halfHeights: FloatArray,
        colors: IntArray,
    ) {
        val limit = count.coerceAtMost(centersX.size)
        for (i in 0 until limit) {
            scope.drawCircle(
                color = Color(colors[i]),
                radius = maxOf(halfWidths[i], halfHeights[i]).coerceAtLeast(1f),
                center = Offset(centersX[i], centersY[i]),
            )
        }
    }
}

@Composable
actual fun appIconPainter(icon: AppIconResource): Painter = rememberVectorPainter(
    when (icon) {
        AppIconResource.PlayerPlay -> Icons.Rounded.PlayArrow
        AppIconResource.PlayerPause -> Icons.Rounded.Pause
        AppIconResource.PlayerAspectRatio -> Icons.Rounded.AspectRatio
        AppIconResource.PlayerSubtitles -> Icons.Rounded.Subtitles
        AppIconResource.PlayerAudioFilled -> Icons.Rounded.VolumeUp
        AppIconResource.PlayerSource -> Icons.Rounded.SettingsInputComponent
        AppIconResource.PlayerEpisodes -> Icons.AutoMirrored.Rounded.PlaylistPlay
        AppIconResource.LibraryAddPlus -> Icons.Rounded.Add
    },
)
