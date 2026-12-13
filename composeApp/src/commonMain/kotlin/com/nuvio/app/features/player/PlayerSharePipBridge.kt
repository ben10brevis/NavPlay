package com.nuvio.app.features.player

import androidx.compose.runtime.Composable

internal interface PlayerActionBridge {
    val canEnterPip: Boolean
    fun enterPip(): Boolean
    val canShare: Boolean
    fun shareMedia(title: String, episodeLabel: String?)
}

@Composable
internal expect fun rememberPlayerActionBridge(): PlayerActionBridge
