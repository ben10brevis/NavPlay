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
): Float {
    val elapsedSec = (elapsedMs.coerceAtLeast(0L) / 1000f)
    return when {
        !controllerReady -> {
            if (elapsedMs > 0L) {
                (0.04f + 0.14f * (1f - exp(-elapsedSec / 0.85f))).coerceIn(0.04f, 0.18f)
            } else {
                0.18f
            }
        }
        snapshot.isLoading && snapshot.isOpening -> {
            val timeCurve = if (elapsedMs > 0L) {
                0.18f + 0.38f * (1f - exp(-elapsedSec / 2.2f))
            } else {
                0.45f
            }
            val bufferBoost = if (snapshot.durationMs > 0L && snapshot.bufferedPositionMs > 0L) {
                0.42f + (snapshot.bufferedPositionMs.toFloat() / snapshot.durationMs).coerceIn(0f, 0.52f)
            } else {
                0f
            }
            maxOf(timeCurve, bufferBoost).coerceIn(0.18f, 0.94f)
        }
        snapshot.isLoading -> {
            val bufferedAheadMs = (snapshot.bufferedPositionMs - snapshot.positionMs).coerceAtLeast(0L)
            val bufferFraction = when {
                bufferedAheadMs > 0L -> (0.58f + 0.41f * (bufferedAheadMs.toFloat() / 5_000f)).coerceIn(0.58f, 0.99f)
                snapshot.durationMs > 0L && snapshot.bufferedPositionMs > 0L ->
                    (0.52f + 0.47f * (snapshot.bufferedPositionMs.toFloat() / snapshot.durationMs)).coerceIn(0.52f, 0.99f)
                elapsedMs > 0L -> (0.58f + 0.39f * (1f - exp(-elapsedSec / 3.0f))).coerceIn(0.58f, 0.97f)
                else -> 0.72f
            }
            bufferFraction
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
