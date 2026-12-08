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
): Float = when {
    !controllerReady -> 0.18f
    snapshot.isLoading && snapshot.isOpening -> {
        if (snapshot.durationMs > 0L && snapshot.bufferedPositionMs > 0L) {
            (0.42f + (snapshot.bufferedPositionMs.toFloat() / snapshot.durationMs).coerceIn(0f, 0.52f))
        } else {
            0.45f
        }
    }
    snapshot.isLoading -> {
        val bufferedAheadMs = (snapshot.bufferedPositionMs - snapshot.positionMs).coerceAtLeast(0L)
        when {
            bufferedAheadMs > 0L -> (bufferedAheadMs.toFloat() / 8_000f).coerceIn(0.08f, 0.99f)
            snapshot.durationMs > 0L && snapshot.bufferedPositionMs > 0L ->
                (snapshot.bufferedPositionMs.toFloat() / snapshot.durationMs).coerceIn(0.12f, 0.99f)
            else -> 0.72f
        }
    }
    else -> 1f
}

@Composable
internal fun playerLoadingStatusMessage(
    showStatus: Boolean,
    controllerReady: Boolean,
    snapshot: PlayerPlaybackSnapshot,
): String? {
    val base = playerLoadingStatusResource(showStatus, controllerReady, snapshot)
        ?.let { stringResource(it) } ?: return null
    val percent = (playerLoadingProgressFraction(controllerReady, snapshot) * 100f)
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
