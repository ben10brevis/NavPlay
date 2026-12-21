package com.nuvio.app.features.navtune.engine

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Coordinates audio playback between NavPlay (movies/TV/trailers) and NavTune (music)
 * so two audio sessions never play simultaneously unintentionally.
 *
 * Rules:
 * - Starting NavTune music pauses any active NavPlay movie/trailer session.
 * - Starting a NavPlay movie pauses NavTune music automatically.
 * - Exiting movie playback does NOT auto-resume NavTune music unless the user explicitly resumes.
 */
object NavTuneMediaCoordinator {
    private val moviePauseCallbacks = CopyOnWriteArrayList<() -> Unit>()
    private val musicPauseCallbacks = CopyOnWriteArrayList<() -> Unit>()

    fun registerMoviePauseCallback(callback: () -> Unit): () -> Unit {
        moviePauseCallbacks.add(callback)
        return { moviePauseCallbacks.remove(callback) }
    }

    fun registerMusicPauseCallback(callback: () -> Unit): () -> Unit {
        musicPauseCallbacks.add(callback)
        return { musicPauseCallbacks.remove(callback) }
    }

    fun onMoviePlaybackStarted() {
        musicPauseCallbacks.forEach { runCatching { it() } }
    }

    fun onMusicPlaybackStarted() {
        moviePauseCallbacks.forEach { runCatching { it() } }
    }
}
