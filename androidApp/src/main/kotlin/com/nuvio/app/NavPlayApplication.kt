package com.nuvio.app

import coil3.ComponentRegistry
import com.music.bitchord.BitChordNavBridge
import com.nuvio.app.features.navtune.BitChordHostBridge

class NavPlayApplication : NuvioApplication() {

    override fun onCreate() {
        super.onCreate()
        BitChordHostBridge.launcher = { ctx -> BitChordNavBridge.launch(ctx) }
        BitChordHostBridge.pauseMusicHandler = { ctx -> BitChordNavBridge.pauseIfPlaying(ctx) }
    }

    override fun ComponentRegistry.Builder.registerExtraComponents() {
        BitChordNavBridge.registerCoilComponents(this)
    }
}
