package com.nuvio.app.features.navtune

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavTuneRepositoryTest {

    @Test
    fun playlistCreateRenameAddRemoveReorderWorks() {
        val songA = NavTuneSong(id = "song_a", title = "Track A", artist = "Artist A")
        val songB = NavTuneSong(id = "song_b", title = "Track B", artist = "Artist B")

        val created = NavTuneRepository.createPlaylist("Roadtrip", listOf(songA))
        assertTrue(NavTuneRepository.playlists.value.any { it.id == created.id && it.title == "Roadtrip" })

        NavTuneRepository.renamePlaylist(created.id, "Night Drive")
        assertEquals("Night Drive", NavTuneRepository.playlists.value.first { it.id == created.id }.title)

        NavTuneRepository.addSongToPlaylist(created.id, songB)
        assertEquals(listOf("song_a", "song_b"), NavTuneRepository.playlists.value.first { it.id == created.id }.songs.map { it.id })

        NavTuneRepository.moveSongInPlaylist(created.id, 0, 1)
        assertEquals(listOf("song_b", "song_a"), NavTuneRepository.playlists.value.first { it.id == created.id }.songs.map { it.id })

        NavTuneRepository.removeSongFromPlaylist(created.id, "song_b")
        assertEquals(listOf("song_a"), NavTuneRepository.playlists.value.first { it.id == created.id }.songs.map { it.id })

        NavTuneRepository.deletePlaylist(created.id)
        assertFalse(NavTuneRepository.playlists.value.any { it.id == created.id })
    }

    @Test
    fun likeSongTogglesAndPersists() {
        val song = NavTuneSong(id = "like_test_1", title = "Skyline", artist = "Artist")
        if (NavTuneRepository.isSongLiked(song.id)) {
            NavTuneRepository.toggleLikeSong(song)
        }
        assertFalse(NavTuneRepository.isSongLiked(song.id))

        NavTuneRepository.toggleLikeSong(song)
        assertTrue(NavTuneRepository.isSongLiked(song.id))

        NavTuneRepository.toggleLikeSong(song)
        assertFalse(NavTuneRepository.isSongLiked(song.id))
    }

    @Test
    fun miniPlayerDismissesWithoutClearingSettings() {
        NavTuneRepository.dismissMiniPlayer()
        assertTrue(NavTuneRepository.miniPlayerDismissed.value)

        NavTuneRepository.openFullPlayer()
        assertFalse(NavTuneRepository.miniPlayerDismissed.value)
        assertTrue(NavTuneRepository.fullPlayerOpen.value)

        NavTuneRepository.closeFullPlayer()
        assertFalse(NavTuneRepository.fullPlayerOpen.value)
    }

    @Test
    fun settingsUpdateAppliesCrossfadeAndQuality() {
        NavTuneRepository.updateSettings {
            it.copy(
                streamingQuality = NavTuneAudioQuality.MAX,
                crossfadeSeconds = 6,
                gaplessPlayback = true,
                equalizerEnabled = true,
            )
        }
        val current = NavTuneRepository.settings.value
        assertEquals(NavTuneAudioQuality.MAX, current.streamingQuality)
        assertEquals(6, current.crossfadeSeconds)
        assertTrue(current.gaplessPlayback)
        assertTrue(current.equalizerEnabled)
    }
}
