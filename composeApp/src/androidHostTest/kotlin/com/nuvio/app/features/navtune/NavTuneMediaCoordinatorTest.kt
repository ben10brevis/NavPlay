package com.nuvio.app.features.navtune

import com.nuvio.app.features.navtune.engine.NavTuneMediaCoordinator
import kotlin.test.Test
import kotlin.test.assertEquals

class NavTuneMediaCoordinatorTest {

    @Test
    fun startingMoviePausesMusicAndStartingMusicPausesMovie() {
        var musicPausedCount = 0
        var moviePausedCount = 0

        val unregMusic = NavTuneMediaCoordinator.registerMusicPauseCallback { musicPausedCount++ }
        val unregMovie = NavTuneMediaCoordinator.registerMoviePauseCallback { moviePausedCount++ }

        try {
            NavTuneMediaCoordinator.onMoviePlaybackStarted()
            assertEquals(1, musicPausedCount)
            assertEquals(0, moviePausedCount)

            NavTuneMediaCoordinator.onMusicPlaybackStarted()
            assertEquals(1, musicPausedCount)
            assertEquals(1, moviePausedCount)
        } finally {
            unregMusic()
            unregMovie()
        }
    }
}
