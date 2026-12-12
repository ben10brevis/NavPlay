package com.nuvio.tv.core.build

import com.nuvio.tv.BuildConfig

object AppFeaturePolicy {
    val pluginsEnabled: Boolean get() = BuildConfig.FEATURE_PLUGINS_ENABLED
    val inAppUpdatesEnabled: Boolean get() = BuildConfig.FEATURE_IN_APP_UPDATES_ENABLED
    val inAppTrailerPlaybackEnabled: Boolean get() = BuildConfig.FEATURE_IN_APP_TRAILERS_ENABLED
    val externalTrailerPlaybackEnabled: Boolean get() = BuildConfig.FEATURE_EXTERNAL_TRAILERS_ENABLED
    val youTubeTrailerPlaybackEnabled: Boolean get() = BuildConfig.FEATURE_IN_APP_TRAILERS_ENABLED || BuildConfig.FEATURE_EXTERNAL_TRAILERS_ENABLED
    val imdbRatingLogoEnabled: Boolean get() = true
    val supportNuvioEnabled: Boolean get() = false
}
