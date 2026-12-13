package com.nuvio.app.features.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberPlayerActionBridge(): PlayerActionBridge {
    val context = LocalContext.current
    val activity = remember(context) { context.findBridgeActivity() }
    val supportsPip = remember(activity) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity != null &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    return remember(context, activity, supportsPip) {
        object : PlayerActionBridge {
            override val canEnterPip: Boolean = supportsPip

            override fun enterPip(): Boolean {
                val act = activity ?: return false
                return PlayerPictureInPictureManager.enterNow(act)
            }

            override val canShare: Boolean = true

            override fun shareMedia(title: String, episodeLabel: String?) {
                val shareText = buildString {
                    append(title.trim())
                    if (!episodeLabel.isNullOrBlank()) {
                        append(" — ")
                        append(episodeLabel.trim())
                    }
                }
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                val chooser = Intent.createChooser(sendIntent, title).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(chooser) }
            }
        }
    }
}

private tailrec fun Context.findBridgeActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findBridgeActivity()
        else -> null
    }
