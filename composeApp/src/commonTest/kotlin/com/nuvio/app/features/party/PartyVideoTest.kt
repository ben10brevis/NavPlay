package com.nuvio.app.features.party

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartyVideoTest {
    @Test
    fun framePayloadRoundTripsBytesAndMetadata() {
        val sampleJpeg = ByteArray(128) { idx -> (idx * 3).toByte() }
        val payload = PartyVideoCodec.encodeFramePayload(
            memberId = "m-user1",
            seq = 42L,
            jpegBytes = sampleJpeg,
        )

        val decoded = PartyVideoCodec.decodePayload(payload)
        val frame = assertIs<PartyVideoPacket.Frame>(decoded)
        assertEquals("m-user1", frame.memberId)
        assertEquals(42L, frame.seq)
        assertContentEquals(sampleJpeg, frame.jpegBytes)
    }

    @Test
    fun cameraOffPayloadDecodesToCameraOffPacket() {
        val payload = PartyVideoCodec.encodeCameraOffPayload(
            memberId = "m-maya",
            seq = 9L,
        )

        val decoded = PartyVideoCodec.decodePayload(payload)
        val off = assertIs<PartyVideoPacket.CameraOff>(decoded)
        assertEquals("m-maya", off.memberId)
        assertEquals(9L, off.seq)
    }

    @Test
    fun decodeRejectsOversizedOrInvalidPayloads() {
        val oversized = ByteArray(PartyVideoCodec.MAX_PACKET_BYTES + 1) { 1 }
        val oversizedPayload = PartyVideoCodec.encodeFramePayload("m-user1", 1L, oversized)
        assertNull(PartyVideoCodec.decodePayload(oversizedPayload))

        val missingMember = buildJsonObject {
            put("s", 1L)
            put("on", true)
            put("v", "AQID")
        }
        assertNull(PartyVideoCodec.decodePayload(missingMember))

        val blankVideo = buildJsonObject {
            put("m", "m-user1")
            put("s", 2L)
            put("on", true)
            put("v", "")
        }
        assertNull(PartyVideoCodec.decodePayload(blankVideo))
    }

    @Test
    fun defaultVideoStateHidesSelfPreviewAndEnablesCinemaAutoFade() {
        val initial = PartyVideoUiState(supported = true)
        assertFalse(initial.showSelfOnScreen)
        assertTrue(initial.cinemaAutoFade)
        assertFalse(initial.camEnabled)
    }
}
