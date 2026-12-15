package com.nuvio.app.features.party

import co.touchlab.kermit.Logger
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread

internal actual object PartyVoicePlatform {
    private val log = Logger.withTag("PartyVoiceDesktop")
    private val pcmFormat = AudioFormat(
        PartyVoiceCodec.SAMPLE_RATE.toFloat(),
        16,
        1,
        true,
        false,
    )

    @Volatile
    private var capturing = false
    private var captureThread: Thread? = null

    @Volatile
    private var playing = false
    private var playbackThread: Thread? = null

    actual val supported: Boolean
        get() = AudioSystem.isLineSupported(DataLine.Info(SourceDataLine::class.java, pcmFormat))

    actual fun hasPermission(): Boolean = true

    actual fun requestPermission(onResult: (Boolean) -> Unit) {
        onResult(true)
    }

    actual fun startCapture(onFrame: (ShortArray) -> Unit): Boolean {
        if (capturing) return true
        val info = DataLine.Info(TargetDataLine::class.java, pcmFormat)
        if (!AudioSystem.isLineSupported(info)) return false
        val line = try {
            (AudioSystem.getLine(info) as TargetDataLine).apply {
                open(pcmFormat, PartyVoiceCodec.FRAME_SAMPLES * 2 * 3)
                start()
            }
        } catch (error: Throwable) {
            log.w(error) { "Desktop mic capture unavailable" }
            return false
        }
        capturing = true
        captureThread = thread(name = "navplay-desktop-mic", isDaemon = true) {
            val bytes = ByteArray(PartyVoiceCodec.FRAME_SAMPLES * 2)
            val samples = ShortArray(PartyVoiceCodec.FRAME_SAMPLES)
            try {
                while (capturing) {
                    var offset = 0
                    while (capturing && offset < bytes.size) {
                        val read = line.read(bytes, offset, bytes.size - offset)
                        if (read > 0) offset += read else break
                    }
                    if (capturing && offset == bytes.size) {
                        for (i in samples.indices) {
                            val lo = bytes[i * 2].toInt() and 0xFF
                            val hi = bytes[i * 2 + 1].toInt()
                            samples[i] = ((hi shl 8) or lo).toShort()
                        }
                        onFrame(samples.copyOf())
                    }
                }
            } catch (error: Throwable) {
                log.w(error) { "Desktop mic loop ended" }
            } finally {
                runCatching { line.stop() }
                runCatching { line.close() }
            }
        }
        return true
    }

    actual fun stopCapture() {
        capturing = false
        val t = captureThread
        captureThread = null
        if (t != null && t !== Thread.currentThread()) {
            runCatching { t.join(250) }
        }
    }

    actual fun startPlayback(nextMixedFrame: () -> ShortArray?): Boolean {
        if (playing) return true
        val info = DataLine.Info(SourceDataLine::class.java, pcmFormat)
        if (!AudioSystem.isLineSupported(info)) return false
        val line = try {
            (AudioSystem.getLine(info) as SourceDataLine).apply {
                open(pcmFormat, PartyVoiceCodec.FRAME_SAMPLES * 2 * 3)
                start()
            }
        } catch (error: Throwable) {
            log.w(error) { "Desktop voice output unavailable" }
            return false
        }
        playing = true
        playbackThread = thread(name = "navplay-desktop-voice-out", isDaemon = true) {
            val outBytes = ByteArray(PartyVoiceCodec.FRAME_SAMPLES * 2)
            try {
                while (playing) {
                    val frame = nextMixedFrame()
                    if (frame != null) {
                        for (i in frame.indices) {
                            val v = frame[i].toInt()
                            outBytes[i * 2] = (v and 0xFF).toByte()
                            outBytes[i * 2 + 1] = ((v ushr 8) and 0xFF).toByte()
                        }
                        line.write(outBytes, 0, outBytes.size)
                    } else {
                        Thread.sleep(16)
                    }
                }
            } catch (_: InterruptedException) {
            } catch (error: Throwable) {
                log.w(error) { "Desktop voice playback ended" }
            } finally {
                runCatching { line.drain() }
                runCatching { line.stop() }
                runCatching { line.close() }
            }
        }
        return true
    }

    actual fun stopPlayback() {
        playing = false
        val t = playbackThread
        playbackThread = null
        if (t != null && t !== Thread.currentThread()) {
            t.interrupt()
            runCatching { t.join(250) }
        }
    }
}
