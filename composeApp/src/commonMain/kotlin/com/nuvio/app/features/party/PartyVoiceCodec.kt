package com.nuvio.app.features.party

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.sqrt

/**
 * Ultra-low-latency wideband speech codec (16 kHz mono, 40 ms frames = 640 samples)
 * using 4-bit IMA-ADPCM (~4:1 compression, ~164 bytes/packet, ~32 kbps) with
 * lightweight RMS voice-activity gating so silent frames aren't sent over Realtime.
 */
@OptIn(ExperimentalEncodingApi::class)
internal object PartyVoiceCodec {
    const val SAMPLE_RATE = 16_000
    const val FRAME_MS = 40
    const val FRAME_SAMPLES = (SAMPLE_RATE * FRAME_MS) / 1000 // 640 samples
    const val VOICE_ACTIVITY_RMS_THRESHOLD = 180
    const val VOICE_HANGOVER_FRAMES = 7 // ~280 ms hold after speech stops

    private val INDEX_TABLE = intArrayOf(
        -1, -1, -1, -1, 2, 4, 6, 8,
        -1, -1, -1, -1, 2, 4, 6, 8,
    )

    private val STEP_TABLE = intArrayOf(
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17,
        19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
        50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
        130, 143, 157, 173, 190, 209, 230, 253, 279, 307,
        337, 371, 408, 449, 494, 544, 598, 658, 724, 796,
        876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066,
        2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358,
        5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
        15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767,
    )

    fun rmsEnergy(samples: ShortArray): Int {
        if (samples.isEmpty()) return 0
        var sumSq = 0.0
        for (s in samples) {
            val v = s.toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / samples.size).toInt()
    }

    fun isSpeech(samples: ShortArray, threshold: Int = VOICE_ACTIVITY_RMS_THRESHOLD): Boolean =
        rmsEnergy(samples) >= threshold

    fun encodeAdpcm(samples: ShortArray): ByteArray {
        if (samples.isEmpty()) return ByteArray(0)
        val n = samples.size
        val payloadLen = (n - 1 + 1) / 2
        val out = ByteArray(4 + payloadLen)
        var predictor = samples[0].toInt()
        var stepIndex = 0

        out[0] = (predictor and 0xFF).toByte()
        out[1] = ((predictor ushr 8) and 0xFF).toByte()
        out[2] = stepIndex.toByte()
        out[3] = 0

        var outIdx = 4
        var highNibble = false
        var packed = 0
        for (i in 1 until n) {
            val step = STEP_TABLE[stepIndex]
            var diff = samples[i].toInt() - predictor
            var nibble = 0
            if (diff < 0) {
                nibble = 8
                diff = -diff
            }
            var vpDiff = step shr 3
            if (diff >= step) {
                nibble = nibble or 4
                diff -= step
                vpDiff += step
            }
            val stepHalf = step shr 1
            if (diff >= stepHalf) {
                nibble = nibble or 2
                diff -= stepHalf
                vpDiff += stepHalf
            }
            val stepQuarter = step shr 2
            if (diff >= stepQuarter) {
                nibble = nibble or 1
                vpDiff += stepQuarter
            }
            if ((nibble and 8) != 0) predictor -= vpDiff else predictor += vpDiff
            predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, STEP_TABLE.lastIndex)

            if (!highNibble) {
                packed = nibble and 0x0F
                highNibble = true
            } else {
                out[outIdx++] = (packed or ((nibble and 0x0F) shl 4)).toByte()
                highNibble = false
            }
        }
        if (highNibble && outIdx < out.size) {
            out[outIdx] = packed.toByte()
        }
        return out
    }

    fun decodeAdpcm(encoded: ByteArray, targetSamples: Int = FRAME_SAMPLES): ShortArray {
        if (encoded.size < 4 || targetSamples <= 0) return ShortArray(0)
        val lowByte = encoded[0].toInt() and 0xFF
        val highByte = encoded[1].toInt() and 0xFF
        var predictor = ((highByte shl 8) or lowByte).toShort().toInt()
        var stepIndex = (encoded[2].toInt() and 0xFF).coerceIn(0, STEP_TABLE.lastIndex)

        val maxDecoded = 1 + (encoded.size - 4) * 2
        val count = targetSamples.coerceAtMost(maxDecoded)
        val out = ShortArray(count)
        out[0] = predictor.toShort()

        var outPos = 1
        var byteIdx = 4
        var lowNibbleNext = true
        while (outPos < count && byteIdx < encoded.size) {
            val byteVal = encoded[byteIdx].toInt() and 0xFF
            val nibble = if (lowNibbleNext) {
                lowNibbleNext = false
                byteVal and 0x0F
            } else {
                lowNibbleNext = true
                byteIdx++
                (byteVal ushr 4) and 0x0F
            }

            val step = STEP_TABLE[stepIndex]
            var vpDiff = step shr 3
            if ((nibble and 4) != 0) vpDiff += step
            if ((nibble and 2) != 0) vpDiff += step shr 1
            if ((nibble and 1) != 0) vpDiff += step shr 2
            if ((nibble and 8) != 0) predictor -= vpDiff else predictor += vpDiff
            predictor = predictor.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, STEP_TABLE.lastIndex)

            out[outPos++] = predictor.toShort()
        }
        return out
    }

    fun encodePacket(samples: ShortArray): String =
        Base64.encode(encodeAdpcm(samples))

    fun decodePacket(encoded: String, targetSamples: Int = FRAME_SAMPLES): ShortArray? =
        runCatching {
            decodeAdpcm(Base64.decode(encoded), targetSamples)
        }.getOrNull()
}
