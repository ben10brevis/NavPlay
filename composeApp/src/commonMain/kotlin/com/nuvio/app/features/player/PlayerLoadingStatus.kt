package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.player_loading_buffering
import nuvio.composeapp.generated.resources.player_loading_building
import nuvio.composeapp.generated.resources.player_loading_starting
import nuvio.composeapp.generated.resources.player_loading_subtitles
import nuvio.composeapp.generated.resources.player_loading_subtitles_from
import nuvio.composeapp.generated.resources.player_loading_subtitles_progress
import nuvio.composeapp.generated.resources.player_loading_subtitles_addon
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * The player start-up steps, as NuvioTV shows them: the engine is created, then it opens the
 * source and reads its tracks, then it buffers until it can play.
 */
internal fun playerLoadingStatusResource(
    showStatus: Boolean,
    controllerReady: Boolean,
    snapshot: PlayerPlaybackSnapshot,
): StringResource? = when {
    !showStatus -> null
    !controllerReady -> Res.string.player_loading_building
    snapshot.isLoading && snapshot.isOpening -> Res.string.player_loading_starting
    else -> Res.string.player_loading_buffering
}

internal fun playerLoadingProgressFraction(
    controllerReady: Boolean,
    snapshot: PlayerPlaybackSnapshot,
    elapsedMs: Long = 0L,
    targetBufferMs: Long = 1_200L,
): Float {
    val elapsedSec = (elapsedMs.coerceAtLeast(0L) / 1000f)
    val safeTargetMs = targetBufferMs.coerceAtLeast(500L).toFloat()
    val bufferedAheadMs = (snapshot.bufferedPositionMs - snapshot.positionMs)
        .coerceAtLeast(if (snapshot.positionMs <= 0L) snapshot.bufferedPositionMs else 0L)
        .coerceAtLeast(0L)
    return when {
        !controllerReady -> {
            if (elapsedMs > 0L) {
                (0.04f + 0.14f * (1f - exp(-elapsedSec / 0.6f))).coerceIn(0.04f, 0.18f)
            } else {
                0.12f
            }
        }
        snapshot.isLoading && snapshot.isOpening -> {
            val baseOpen = if (elapsedMs > 0L) {
                0.18f + 0.28f * (1f - exp(-elapsedSec / 1.4f))
            } else {
                0.32f
            }
            val realBufferRatio = if (bufferedAheadMs > 0L) {
                0.42f + 0.57f * (bufferedAheadMs.toFloat() / safeTargetMs).coerceIn(0f, 1f)
            } else {
                0f
            }
            maxOf(baseOpen, realBufferRatio).coerceIn(0.18f, 0.99f)
        }
        snapshot.isLoading -> {
            if (bufferedAheadMs > 0L) {
                (0.20f + 0.79f * (bufferedAheadMs.toFloat() / safeTargetMs)).coerceIn(0.20f, 0.99f)
            } else if (elapsedMs > 0L) {
                (0.20f + 0.45f * (1f - exp(-elapsedSec / 2.0f))).coerceIn(0.20f, 0.65f)
            } else {
                0.25f
            }
        }
        else -> 1f
    }
}

@Composable
internal fun playerLoadingStatusMessage(
    showStatus: Boolean,
    controllerReady: Boolean,
    snapshot: PlayerPlaybackSnapshot,
    elapsedMs: Long = 0L,
): String? {
    val base = playerLoadingStatusResource(showStatus, controllerReady, snapshot)
        ?.let { stringResource(it) } ?: return null
    val percent = (playerLoadingProgressFraction(controllerReady, snapshot, elapsedMs) * 100f)
        .roundToInt()
        .coerceIn(1, 99)
    return "$base • $percent%"
}

@Composable
internal fun subtitleLoadingStatusMessage(): String {
    val progress by SubtitleRepository.loadingProgress.collectAsStateWithLifecycle()
    return subtitleLoadingStatusMessage(progress)
}

@Composable
internal fun subtitleLoadingStatusMessage(progress: SubtitleLoadingProgress?): String = when {
    progress == null -> stringResource(Res.string.player_loading_subtitles)
    progress.completed == 0 -> stringResource(Res.string.player_loading_subtitles_from, progress.total)
    !progress.addonName.isNullOrBlank() -> stringResource(
        Res.string.player_loading_subtitles_addon,
        progress.addonName,
        progress.completed,
        progress.total,
    )
    else -> stringResource(Res.string.player_loading_subtitles_progress, progress.completed, progress.total)
}
