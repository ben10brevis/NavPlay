package com.nuvio.app.features.party

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.core.content.ContextCompat
import co.touchlab.kermit.Logger
import kotlin.concurrent.thread

internal actual object PartyVoicePlatform {
    private val log = Logger.withTag("PartyVoiceAndroid")
    private var appContext: Context? = null
    private var permissionRequester: (() -> Unit)? = null
    private var pendingCallback: ((Boolean) -> Unit)? = null

    private val lock = Any()

    @Volatile
    private var capturing = false
    private var captureThread: Thread? = null
    private var activeRecord: AudioRecord? = null

    @Volatile
    private var playing = false
    private var playbackThread: Thread? = null

    actual val supported: Boolean = true

    fun initialize(
        context: Context,
        requestPermission: () -> Unit,
    ) {
        appContext = context.applicationContext
        permissionRequester = requestPermission
    }

    fun clearPermissionRequester() {
        permissionRequester = null
        pendingCallback = null
    }

    fun onPermissionResult(granted: Boolean) {
        val cb = pendingCallback
        pendingCallback = null
        cb?.invoke(granted)
    }

    actual fun hasPermission(): Boolean {
        val ctx = appContext ?: return false
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        if (hasPermission()) {
            onResult(true)
            return
        }
        val requester = permissionRequester
        if (requester == null) {
            onResult(false)
            return
        }
        pendingCallback = onResult
        if (Looper.myLooper() == Looper.getMainLooper()) {
            requester()
        } else {
            Handler(Looper.getMainLooper()).post { requester() }
        }
    }

    @SuppressLint("MissingPermission")
    actual fun startCapture(onFrame: (ShortArray) -> Unit): Boolean {
        if (!hasPermission()) return false
        if (capturing) return true

        val minBytes = AudioRecord.getMinBufferSize(
            PartyVoiceCodec.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBytes <= 0) return false
        val frameBytes = PartyVoiceCodec.FRAME_SAMPLES * 2
        val bufferBytes = maxOf(minBytes, frameBytes * 3)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                PartyVoiceCodec.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        } catch (error: Throwable) {
            log.w(error) { "Failed to construct AudioRecord" }
            return false
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return false
        }

        val sessionId = record.audioSessionId
        val aec = if (AcousticEchoCanceler.isAvailable()) {
            runCatching { AcousticEchoCanceler.create(sessionId)?.apply { enabled = true } }.getOrNull()
        } else null
        val ns = if (NoiseSuppressor.isAvailable()) {
            runCatching { NoiseSuppressor.create(sessionId)?.apply { enabled = true } }.getOrNull()
        } else null
        val agc = if (AutomaticGainControl.isAvailable()) {
            runCatching { AutomaticGainControl.create(sessionId)?.apply { enabled = true } }.getOrNull()
        } else null

        synchronized(lock) {
            if (capturing) {
                runCatching { record.release() }
                runCatching { aec?.release() }
                runCatching { ns?.release() }
                runCatching { agc?.release() }
                return true
            }
            capturing = true
            activeRecord = record
            captureThread = thread(name = "navplay-party-mic", isDaemon = true) {
                runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
                try {
                    record.startRecording()
                    val frame = ShortArray(PartyVoiceCodec.FRAME_SAMPLES)
                    while (capturing) {
                        var offset = 0
                        while (capturing && offset < frame.size) {
                            val read = record.read(frame, offset, frame.size - offset)
                            if (read > 0) {
                                offset += read
                            } else if (read < 0) {
                                break
                            }
                        }
                        if (capturing && offset == frame.size) {
                            onFrame(frame.copyOf())
                        }
                    }
                } catch (error: Throwable) {
                    log.w(error) { "Voice capture loop stopped" }
                } finally {
                    runCatching { record.stop() }
                    runCatching { aec?.release() }
                    runCatching { ns?.release() }
                    runCatching { agc?.release() }
                    runCatching { record.release() }
                    synchronized(lock) {
                        if (activeRecord === record) {
                            activeRecord = null
                        }
                    }
                }
            }
        }
        return true
    }

    actual fun stopCapture() {
        val recordToStop: AudioRecord?
        val threadToJoin: Thread?
        synchronized(lock) {
            capturing = false
            threadToJoin = captureThread
            captureThread = null
            recordToStop = activeRecord
        }
        runCatching { recordToStop?.stop() }
        if (threadToJoin != null && threadToJoin !== Thread.currentThread()) {
            runCatching { threadToJoin.join(500) }
        }
    }

    actual fun startPlayback(nextMixedFrame: () -> ShortArray?): Boolean {
        if (playing) return true
        val minBytes = AudioTrack.getMinBufferSize(
            PartyVoiceCodec.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBytes <= 0) return false
        val frameBytes = PartyVoiceCodec.FRAME_SAMPLES * 2
        val bufferBytes = maxOf(minBytes, frameBytes * 3)

        val track = try {
            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(PartyVoiceCodec.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            builder.build()
        } catch (error: Throwable) {
            log.w(error) { "Failed to construct AudioTrack" }
            return false
        }
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return false
        }

        synchronized(lock) {
            if (playing) {
                runCatching { track.release() }
                return true
            }
            playing = true
            playbackThread = thread(name = "navplay-party-voice-out", isDaemon = true) {
                runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
                var trackStarted = false
                var idleTicks = 0
                try {
                    while (playing) {
                        val frame = nextMixedFrame()
                        if (frame != null) {
                            if (!trackStarted) {
                                track.play()
                                trackStarted = true
                            }
                            idleTicks = 0
                            track.write(frame, 0, frame.size, AudioTrack.WRITE_BLOCKING)
                        } else {
                            idleTicks += 1
                            if (trackStarted && idleTicks >= 15) {
                                runCatching { track.pause() }
                                runCatching { track.flush() }
                                trackStarted = false
                            }
                            Thread.sleep(16)
                        }
                    }
                } catch (_: InterruptedException) {
                } catch (error: Throwable) {
                    log.w(error) { "Voice playback loop stopped" }
                } finally {
                    runCatching { track.pause() }
                    runCatching { track.flush() }
                    runCatching { track.release() }
                }
            }
        }
        return true
    }

    actual fun stopPlayback() {
        val t: Thread?
        synchronized(lock) {
            playing = false
            t = playbackThread
            playbackThread = null
        }
        t?.interrupt()
    }
}
