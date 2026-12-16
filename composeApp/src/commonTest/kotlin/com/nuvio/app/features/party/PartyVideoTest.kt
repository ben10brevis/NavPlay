package com.nuvio.app.features.party

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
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

    @Test
    fun overlayOffsetMovesAcrossEntireScreenBounds() {
        val stage = IntSize(1920, 1080)
        val tileW = 168f
        val tileH = 216f

        assertEquals(Offset(0f, 0f), clampPartyVideoOffset(Offset(-40f, -25f), stage, tileW, tileH))
        assertEquals(
            Offset(1920f - tileW, 1080f - tileH),
            clampPartyVideoOffset(Offset(2000f, 1200f), stage, tileW, tileH),
        )
        assertEquals(Offset(15f, 800f), clampPartyVideoOffset(Offset(15f, 800f), stage, tileW, tileH))
    }

    @Test
    fun overlayScaleClampsToMinAndStageBounds() {
        val smallStage = IntSize(600, 300)
        val baseW = 84f
        val baseH = 108f

        assertEquals(
            PARTY_VIDEO_MIN_SCALE,
            clampPartyVideoScale(0.2f, smallStage, baseW, baseH),
            0.0001f,
        )
        // Height-limited: 300 * 0.92 / 108 = 2.5555...
        val maxOnSmallStage = clampPartyVideoScale(5.0f, smallStage, baseW, baseH)
        assertTrue(maxOnSmallStage in 2.55f..2.56f)

        val largeStage = IntSize(2400, 1440)
        assertEquals(
            PARTY_VIDEO_MAX_SCALE,
            clampPartyVideoScale(5.0f, largeStage, baseW, baseH),
            0.0001f,
        )
    }

    @Test
    fun pinchOutAndPinchInResizeAroundCenterAndStayInScreenBounds() {
        val stage = IntSize(1600, 900)
        val baseW = 100f
        val baseH = 120f

        val (expandedScale, expandedOffset) = applyPartyVideoPinch(
            currentOffset = Offset(750f, 390f),
            currentScale = 1f,
            zoom = 1.5f,
            pan = Offset.Zero,
            stageSize = stage,
            baseWidthPx = baseW,
            baseHeightPx = baseH,
        )
        assertEquals(1.5f, expandedScale, 0.0001f)
        // Center stays fixed: (750 + 50 == 800, 390 + 60 == 450) -> new top-left (725, 360)
        assertEquals(Offset(725f, 360f), expandedOffset)

        val (shrunkScale, shrunkOffset) = applyPartyVideoPinch(
            currentOffset = expandedOffset,
            currentScale = expandedScale,
            zoom = 0.5f,
            pan = Offset.Zero,
            stageSize = stage,
            baseWidthPx = baseW,
            baseHeightPx = baseH,
        )
        assertEquals(0.75f, shrunkScale, 0.0001f)
        assertEquals(Offset(800f - (baseW * 0.75f) / 2f, 450f - (baseH * 0.75f) / 2f), shrunkOffset)

        // Expanding when flush against the bottom-right corner keeps the tile inside the screen
        val (cornerScale, cornerOffset) = applyPartyVideoPinch(
            currentOffset = Offset(1500f, 780f),
            currentScale = 1f,
            zoom = 2f,
            pan = Offset.Zero,
            stageSize = stage,
            baseWidthPx = baseW,
            baseHeightPx = baseH,
        )
        assertEquals(2f, cornerScale, 0.0001f)
        assertEquals(Offset(1600f - 200f, 900f - 240f), cornerOffset)
    }
}
