package com.nuvio.app.features.shuffle

import com.nuvio.app.core.storage.DesktopStorageSupport

internal actual object EpisodeShuffleStorage {
    actual fun load(profileId: Int): String? = DesktopStorageSupport.loadPayload("nuvio_episode_shuffle_p$profileId")
    actual fun save(profileId: Int, payload: String) = DesktopStorageSupport.savePayload("nuvio_episode_shuffle_p$profileId", payload)
}
