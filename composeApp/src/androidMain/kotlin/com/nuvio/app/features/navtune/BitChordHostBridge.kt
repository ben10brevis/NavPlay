package com.nuvio.app.features.navtune

import android.content.Context

object BitChordHostBridge {
    @Volatile
    var launcher: ((Context) -> Boolean)? = null

    @Volatile
    var pauseMusicHandler: ((Context) -> Unit)? = null
}
