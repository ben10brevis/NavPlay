package com.nuvio.app

import com.nuvio.app.features.navtune.NavTuneFeatureFlag

class NavPlayApplication : NuvioApplication() {

    override fun onCreate() {
        super.onCreate()
        NavTuneFeatureFlag.enabled = false
    }
}
