package com.nuvio.app

import coil3.ComponentRegistry
import com.music.bitchord.BitChordNavBridge
import com.nuvio.app.features.navtune.BitChordHostBridge
import com.nuvio.app.features.navtune.NavTuneFeatureFlag

class NavPlayApplication : NuvioApplication() {

    override fun onCreate() {
        super.onCreate()
        NavTuneFeatureFlag.enabled = true
        BitChordHostBridge.launcher = { ctx -> BitChordNavBridge.launch(ctx) }
        BitChordHostBridge.pauseMusicHandler = { ctx -> BitChordNavBridge.pauseIfPlaying(ctx) }
        Thread(
            {
                runCatching { BitChordNavBridge.prewarm(applicationContext) }
            },
            "navtune-prewarm",
        ).apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
            start()
        }
    }

    override fun ComponentRegistry.Builder.registerExtraComponents() {
        BitChordNavBridge.registerCoilComponents(this)
    }
}
