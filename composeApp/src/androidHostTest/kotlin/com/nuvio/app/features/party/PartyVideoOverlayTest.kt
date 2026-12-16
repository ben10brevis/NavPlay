package com.nuvio.app.features.party

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w900dp-h500dp")
class PartyVideoOverlayTest {
    @get:Rule
    val compose = createComposeRule()

    private fun testParty() = ActiveParty(
        id = "party-1",
        code = "123",
        memberId = "m-bala",
        hostMemberId = "m-bala",
        members = listOf(
            PartyMember(id = "m-bala", displayName = "Bala"),
            PartyMember(id = "m-riya", displayName = "Riya"),
        ),
        presence = emptyMap(),
        media = PartyMedia(type = "movie", metaId = "tt123", metaType = "movie", title = "Movie"),
        maxMembers = 3,
        connected = true,
    )

    @Test
    fun overlayCanBeDraggedToWholeScreenEdgesAndPinchedToResize() {
        lateinit var controller: PartyVideoCallOverlayController
        compose.setContent {
            NuvioTheme {
                controller = rememberPartyVideoCallOverlayController()
                Box(
                    modifier = Modifier
                        .size(800.dp, 400.dp)
                        .testTag("stage")
                        .partyVideoStagePinchGestures(controller),
                ) {
                    PartyVideoCallOverlayContent(
                        party = testParty(),
                        voiceState = PartyVoiceUiState(supported = true, micEnabled = true),
                        videoState = PartyVideoUiState(
                            supported = true,
                            camEnabled = true,
                            remoteCamActiveMemberIds = setOf("m-riya"),
                        ),
                        controlsVisible = false,
                        horizontalSafePadding = 48.dp,
                        overlayController = controller,
                        onToggleMic = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        compose.waitForIdle()
        compose.onNodeWithText("Riya").assertIsDisplayed()

        val initialBounds = assertNotNull(controller.tileBoundsInStage)
        val initialWidth = initialBounds.width
        val initialHeight = initialBounds.height

        // Drag to far top-left (even across what used to be horizontalSafePadding = 48.dp)
        compose.onNodeWithTag("stage").performTouchInput {
            swipe(start = initialBounds.center, end = Offset(10f, 10f), durationMillis = 200L)
        }
        compose.waitForIdle()
        val topLeftBounds = assertNotNull(controller.tileBoundsInStage)
        assertTrue(
            topLeftBounds.left <= 5f,
            "Expected tile to move to far left edge (<= 5px), was ${topLeftBounds.left}",
        )
        assertTrue(
            topLeftBounds.top <= 5f,
            "Expected tile to move to far top edge (<= 5px), was ${topLeftBounds.top}",
        )

        // Drag to far bottom-right
        compose.onNodeWithTag("stage").performTouchInput {
            swipe(
                start = topLeftBounds.center,
                end = Offset(width.toFloat(), height.toFloat()),
                durationMillis = 200L,
            )
        }
        compose.waitForIdle()
        val bottomRightBounds = assertNotNull(controller.tileBoundsInStage)
        assertTrue(
            bottomRightBounds.right >= 795f,
            "Expected tile to reach far right edge (>= 795px), was ${bottomRightBounds.right}",
        )
        assertTrue(
            bottomRightBounds.bottom >= 395f,
            "Expected tile to reach far bottom edge (>= 395px), was ${bottomRightBounds.bottom}",
        )

        // Move to center before pinching so both fingers have space to spread and squeeze
        compose.onNodeWithTag("stage").performTouchInput {
            swipe(start = bottomRightBounds.center, end = center, durationMillis = 200L)
        }
        compose.waitForIdle()
        val centeredBounds = assertNotNull(controller.tileBoundsInStage)

        // Pinch out -> increase size
        compose.onNodeWithTag("stage").performTouchInput {
            val c = centeredBounds.center
            pinch(
                start0 = c + Offset(-15f, -15f),
                end0 = c + Offset(-90f, -90f),
                start1 = c + Offset(15f, 15f),
                end1 = c + Offset(90f, 90f),
                durationMillis = 250L,
            )
        }
        compose.waitForIdle()
        val grownBounds = assertNotNull(controller.tileBoundsInStage)
        assertTrue(
            grownBounds.width > initialWidth * 1.25f && grownBounds.height > initialHeight * 1.25f,
            "Expected pinch-out to grow tile from ${initialWidth}x${initialHeight}, got ${grownBounds.width}x${grownBounds.height}",
        )

        // Pinch in -> decrease size
        compose.onNodeWithTag("stage").performTouchInput {
            val c = grownBounds.center
            pinch(
                start0 = c + Offset(-80f, -80f),
                end0 = c + Offset(-15f, -15f),
                start1 = c + Offset(80f, 80f),
                end1 = c + Offset(15f, 15f),
                durationMillis = 250L,
            )
        }
        compose.waitForIdle()
        val shrunkBounds = assertNotNull(controller.tileBoundsInStage)
        assertTrue(
            shrunkBounds.width < grownBounds.width * 0.8f && shrunkBounds.height < grownBounds.height * 0.8f,
            "Expected pinch-in to shrink tile from ${grownBounds.width}x${grownBounds.height}, got ${shrunkBounds.width}x${shrunkBounds.height}",
        )
    }
}
