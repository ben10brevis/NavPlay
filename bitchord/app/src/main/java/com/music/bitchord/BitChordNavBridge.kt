package com.music.bitchord

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.ComponentRegistry
import com.music.bitchord.data.YouTubeThumbnailFallback
import com.music.bitchord.data.smb.SmbCoverFetcher
import com.music.bitchord.data.webdav.WebDavCoilAuth
import com.music.bitchord.playback.PlaybackService

object BitChordNavBridge {
    fun prewarm(context: Context) {
        BitChordRuntime.ensureInitialized(context)
        NavTuneMigrationBridge.migrateIfNeeded(context)
    }

    fun launch(context: Context): Boolean {
        prewarm(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(intent)
        return true
    }

    fun pauseIfPlaying(context: Context) {
        runCatching {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            future.addListener(
                {
                    runCatching {
                        val controller = future.get()
                        if (controller.isPlaying) {
                            controller.pause()
                        }
                        controller.release()
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        }
    }

    fun registerCoilComponents(builder: ComponentRegistry.Builder) {
        builder.add(WebDavCoilAuth())
        builder.add(YouTubeThumbnailFallback())
        builder.add(SmbCoverFetcher.Factory())
    }
}
