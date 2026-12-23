package com.nuvio.app.features.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import android.os.Handler
import android.os.Looper
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import com.nuvio.app.R
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString

internal const val PIP_ACTION_TOGGLE_PLAY_PAUSE = "com.nuvio.app.action.PIP_TOGGLE_PLAY_PAUSE"
internal const val PIP_ACTION_SEEK_BACKWARD = "com.nuvio.app.action.PIP_SEEK_BACKWARD"
internal const val PIP_ACTION_SEEK_FORWARD = "com.nuvio.app.action.PIP_SEEK_FORWARD"
private const val PIP_SEEK_DELTA_MS = 10_000L

internal object PlayerPictureInPictureManager {
    private data class SessionState(
        val isActive: Boolean = false,
        val isPlaying: Boolean = false,
        val videoSize: IntSize = IntSize.Zero,
    )

    private var sessionState = SessionState()
    private var lastAppliedSessionState: SessionState? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wasInPictureInPictureMode = false
    private var pendingPictureInPictureExitCheck: Runnable? = null
    private var pausePlaybackCallback: (() -> Unit)? = null
    private var togglePlaybackCallback: (() -> Unit)? = null
    private var seekByCallback: ((Long) -> Unit)? = null

    fun updateSession(
        activity: Activity,
        isActive: Boolean,
        isPlaying: Boolean,
        videoSize: IntSize,
    ) {
        ensureLabelsLoaded()
        sessionState = SessionState(
            isActive = isActive,
            isPlaying = isPlaying,
            videoSize = videoSize,
        )
        applyPictureInPictureParams(activity)
    }

    fun clearSession(activity: Activity) {
        sessionState = SessionState()
        lastAppliedSessionState = null
        wasInPictureInPictureMode = false
        pausePlaybackCallback = null
        togglePlaybackCallback = null
        seekByCallback = null
        clearPendingPictureInPictureExitCheck()
        applyPictureInPictureParams(activity, requireStarted = false)
    }

    fun registerPausePlaybackCallback(callback: (() -> Unit)?) {
        pausePlaybackCallback = callback
        if (callback == null) {
            clearPendingPictureInPictureExitCheck()
        }
    }

    fun registerTogglePlaybackCallback(callback: (() -> Unit)?) {
        togglePlaybackCallback = callback
    }

    fun registerSeekByCallback(callback: ((Long) -> Unit)?) {
        seekByCallback = callback
    }

    fun onUserLeaveHint(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return false
        }
        return enterIfEligible(activity)
    }

    fun onPictureInPictureModeChanged(
        activity: ComponentActivity,
        isInPictureInPictureMode: Boolean,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val wasInPictureInPicture = wasInPictureInPictureMode
        wasInPictureInPictureMode = isInPictureInPictureMode
        clearPendingPictureInPictureExitCheck()

        if (!wasInPictureInPicture || isInPictureInPictureMode) return

        val exitCheck = Runnable {
            val returnedToForeground = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            if (!returnedToForeground || activity.isFinishing || activity.isDestroyed) {
                pausePlaybackCallback?.invoke()
            }
        }
        pendingPictureInPictureExitCheck = exitCheck
        mainHandler.postDelayed(exitCheck, 250L)
    }

    fun toggleViaRemoteAction(context: Context) {
        val wasPlaying = sessionState.isPlaying
        togglePlaybackCallback?.invoke()
        sessionState = sessionState.copy(isPlaying = !wasPlaying)
        if (context is Activity) {
            applyPictureInPictureParams(context)
        }
    }

    fun seekByViaRemoteAction(deltaMs: Long) {
        seekByCallback?.invoke(deltaMs)
    }

    private fun applyPictureInPictureParams(activity: Activity, requireStarted: Boolean = true) {
        if (!activity.canUsePictureInPicture(requireStarted = requireStarted)) return
        if (sessionState == lastAppliedSessionState) return
        if (runCatching { activity.setPictureInPictureParams(buildParams(activity)) }.isSuccess) {
            lastAppliedSessionState = sessionState
        }
    }

    internal fun enterNow(activity: Activity): Boolean {
        if (!activity.canUsePictureInPicture()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode) return false
        return runCatching { activity.enterPictureInPictureMode(buildParams(activity)) }.getOrDefault(false)
    }

    private fun enterIfEligible(activity: Activity): Boolean {
        if (!activity.canUsePictureInPicture()) return false
        if (!sessionState.isActive || !sessionState.isPlaying) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode) return false
        return runCatching { activity.enterPictureInPictureMode(buildParams(activity)) }.getOrDefault(false)
    }

    private fun buildParams(activity: Activity): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        buildAspectRatio(sessionState.videoSize)?.let(builder::setAspectRatio)
        builder.setActions(buildActions(activity))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(sessionState.isActive && sessionState.isPlaying)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun buildAspectRatio(videoSize: IntSize): Rational? {
        if (videoSize.width <= 0 || videoSize.height <= 0) return null

        val width = videoSize.width.coerceAtLeast(1)
        val height = videoSize.height.coerceAtLeast(1)
        val ratio = width.toDouble() / height.toDouble()

        return when {
            ratio > MaxPictureInPictureAspectRatio ->
                Rational((MaxPictureInPictureAspectRatio * 100).roundToInt(), 100)
            ratio < MinPictureInPictureAspectRatio ->
                Rational(100, (MaxPictureInPictureAspectRatio * 100).roundToInt())
            else -> Rational(width, height)
        }
    }

    private fun buildActions(activity: Activity): List<RemoteAction> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()

        val isPlaying = sessionState.isPlaying
        val iconRes = if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play
        val title = if (isPlaying) pipPauseLabel else pipPlayLabel

        val flags = android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT

        val rewindIntent = Intent(PIP_ACTION_SEEK_BACKWARD).setPackage(activity.packageName)
        val rewindPendingIntent = android.app.PendingIntent.getBroadcast(activity, REQUEST_CODE_REWIND, rewindIntent, flags)
        val rewindIcon = Icon.createWithResource(activity, R.drawable.ic_pip_rewind_10)
        rewindIcon.setTint(android.graphics.Color.WHITE)

        val toggleIntent = Intent(PIP_ACTION_TOGGLE_PLAY_PAUSE).setPackage(activity.packageName)
        val pendingIntent = android.app.PendingIntent.getBroadcast(activity, REQUEST_CODE_TOGGLE, toggleIntent, flags)
        val icon = Icon.createWithResource(activity, iconRes)
        icon.setTint(android.graphics.Color.WHITE)

        val forwardIntent = Intent(PIP_ACTION_SEEK_FORWARD).setPackage(activity.packageName)
        val forwardPendingIntent = android.app.PendingIntent.getBroadcast(activity, REQUEST_CODE_FORWARD, forwardIntent, flags)
        val forwardIcon = Icon.createWithResource(activity, R.drawable.ic_pip_forward_10)
        forwardIcon.setTint(android.graphics.Color.WHITE)

        return listOf(
            RemoteAction(rewindIcon, "Rewind 10s", "Rewind 10 seconds", rewindPendingIntent),
            RemoteAction(icon, title, title, pendingIntent),
            RemoteAction(forwardIcon, "Forward 10s", "Forward 10 seconds", forwardPendingIntent),
        )
    }

    private fun clearPendingPictureInPictureExitCheck() {
        pendingPictureInPictureExitCheck?.let(mainHandler::removeCallbacks)
        pendingPictureInPictureExitCheck = null
    }

    private fun Activity.canUsePictureInPicture(requireStarted: Boolean = true): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        if (isFinishing || isDestroyed) return false
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return false
        if (requireStarted && this is ComponentActivity && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return false
        return true
    }

    private const val REQUEST_CODE_TOGGLE = 1
    private const val REQUEST_CODE_REWIND = 2
    private const val REQUEST_CODE_FORWARD = 3
    private const val MaxPictureInPictureAspectRatio = 2.39
    private const val MinPictureInPictureAspectRatio = 1.0 / MaxPictureInPictureAspectRatio

    private val labelScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val labelsLoadStarted = AtomicBoolean(false)

    @Volatile
    private var pipPlayLabel: String = "Play"

    @Volatile
    private var pipPauseLabel: String = "Pause"

    private fun ensureLabelsLoaded() {
        if (!labelsLoadStarted.compareAndSet(false, true)) return
        labelScope.launch {
            runCatching { getString(Res.string.action_play) }.getOrNull()?.let { pipPlayLabel = it }
            runCatching { getString(Res.string.compose_action_pause) }.getOrNull()?.let { pipPauseLabel = it }
        }
    }
}

internal class PipRemoteActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        when (intent?.action) {
            PIP_ACTION_TOGGLE_PLAY_PAUSE -> PlayerPictureInPictureManager.toggleViaRemoteAction(context)
            PIP_ACTION_SEEK_BACKWARD -> PlayerPictureInPictureManager.seekByViaRemoteAction(-PIP_SEEK_DELTA_MS)
            PIP_ACTION_SEEK_FORWARD -> PlayerPictureInPictureManager.seekByViaRemoteAction(PIP_SEEK_DELTA_MS)
        }
    }

    companion object {
        fun register(context: Context): PipRemoteActionReceiver {
            val filter = IntentFilter().apply {
                addAction(PIP_ACTION_TOGGLE_PLAY_PAUSE)
                addAction(PIP_ACTION_SEEK_BACKWARD)
                addAction(PIP_ACTION_SEEK_FORWARD)
            }
            val receiver = PipRemoteActionReceiver()
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
            return receiver
        }
    }
}
