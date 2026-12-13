package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal actual fun rememberPlayerActionBridge(): PlayerActionBridge = remember {
    object : PlayerActionBridge {
        override val canEnterPip: Boolean = false
        override fun enterPip(): Boolean = false
        override val canShare: Boolean = false
        override fun shareMedia(title: String, episodeLabel: String?) = Unit
    }
}
