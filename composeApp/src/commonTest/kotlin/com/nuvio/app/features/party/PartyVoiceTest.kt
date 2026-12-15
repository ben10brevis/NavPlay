package com.nuvio.app.features.party

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartyVoiceTest {
    @Test
    fun adpcmRoundTripPreservesShapeAndCompresses4To1() {
        val frame = ShortArray(PartyVoiceCodec.FRAME_SAMPLES) { idx ->
            (sin(2.0 * PI * 440.0 * idx / PartyVoiceCodec.SAMPLE_RATE) * 12_000.0).toInt().toShort()
        }
        val encodedBytes = PartyVoiceCodec.encodeAdpcm(frame)
        assertTrue(encodedBytes.size <= 4 + PartyVoiceCodec.FRAME_SAMPLES / 2)

        val packet = PartyVoiceCodec.encodePacket(frame)
        val decoded = PartyVoiceCodec.decodePacket(packet, PartyVoiceCodec.FRAME_SAMPLES)
        assertNotNull(decoded)
        assertEquals(PartyVoiceCodec.FRAME_SAMPLES, decoded.size)

        var totalAbsError = 0L
        for (i in frame.indices) {
            totalAbsError += abs(frame[i] - decoded[i])
        }
        val mae = totalAbsError / frame.size
        assertTrue(mae < 900, "Expected low ADPCM MAE, got $mae")
    }

    @Test
    fun vadRejectsSilenceAndDetectsSpeech() {
        val silence = ShortArray(PartyVoiceCodec.FRAME_SAMPLES) { 20 }
        val speech = ShortArray(PartyVoiceCodec.FRAME_SAMPLES) { 2_400 }

        assertFalse(PartyVoiceCodec.isSpeech(silence))
        assertTrue(PartyVoiceCodec.isSpeech(speech))
    }

    @Test
    fun mixerMixesMultipleSpeakersAndCapsJitterQueue() {
        val mixer = PartyVoiceMixer(frameSamples = 4, maxJitterFrames = 2)
        mixer.enqueue("alice", shortArrayOf(1000, 1000, -1000, 30_000))
        mixer.enqueue("bob", shortArrayOf(500, -500, -1000, 10_000))

        val mixed = mixer.nextMixedFrame()
        assertNotNull(mixed)
        assertEquals(1500, mixed[0].toInt())
        assertEquals(500, mixed[1].toInt())
        assertEquals(-2000, mixed[2].toInt())
        assertEquals(Short.MAX_VALUE.toInt(), mixed[3].toInt())

        assertNull(mixer.nextMixedFrame())

        // Overflowing jitter queue drops oldest frame rather than growing latency.
        mixer.enqueue("alice", shortArrayOf(1, 1, 1, 1))
        mixer.enqueue("alice", shortArrayOf(2, 2, 2, 2))
        mixer.enqueue("alice", shortArrayOf(3, 3, 3, 3))
        assertEquals(2, mixer.nextMixedFrame()?.get(0)?.toInt())
        assertEquals(3, mixer.nextMixedFrame()?.get(0)?.toInt())
        assertNull(mixer.nextMixedFrame())
    }
}
