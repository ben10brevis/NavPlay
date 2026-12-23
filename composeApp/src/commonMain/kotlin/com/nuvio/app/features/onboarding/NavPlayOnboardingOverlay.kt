package com.nuvio.app.features.onboarding
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.features.profiles.NavPlayAvatarBadge
import com.nuvio.app.features.profiles.NavPlayDefaultAvatars
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val KEY_ONBOARDING_COMPLETED = "navplay_onboarding_done"

object NavPlayOnboardingController {
    private val _visible = MutableStateFlow(!AuthStorage.loadFlag(KEY_ONBOARDING_COMPLETED))
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun showGuide() {
        _visible.value = true
    }

    fun dismiss() {
        AuthStorage.saveFlag(KEY_ONBOARDING_COMPLETED, true)
        _visible.value = false
    }
}

private data class OnboardingStepSpec(
    val title: String,
    val description: String,
    val targetLabel: String,
    val targetIcon: ImageVector,
    val actionLabel: String,
    val previewPills: List<String>,
    val accentStart: Color,
    val accentEnd: Color,
)

private val onboardingStepSpecs = listOf(
    OnboardingStepSpec(
        title = "Profiles & Unique Avatars",
        description = "Create up to 6 profiles with unique built-in avatars, PIN locks, and separate watch history.",
        targetLabel = "Look at the Profile icon in the navigation bar -> Tap or long-press anytime",
        targetIcon = Icons.Rounded.Person,
        actionLabel = "Open Profiles",
        previewPills = listOf("6 Profiles", "20 Avatars", "PIN Lock"),
        accentStart = Color(0xFF2B7FFF),
        accentEnd = Color(0xFF38BDF8),
    ),
    OnboardingStepSpec(
        title = "Home & Pan-Indian Discovery",
        description = "We switched you to the Home tab! Browse Pan-Indian, Telugu (Orig + Dubbed), South Indian, Anime & Hollywood posters.",
        targetLabel = "Home Tab -> Settings -> Look -> Layout -> Home Content & Region",
        targetIcon = Icons.Rounded.Home,
        actionLabel = "Change Region",
        previewPills = listOf("Pan-Indian", "Telugu + Dubbed", "South Indian"),
        accentStart = Color(0xFF38BDF8),
        accentEnd = Color(0xFF6366F1),
    ),
    OnboardingStepSpec(
        title = "How to Add Addons",
        description = "Addons power all catalogs and streams. Paste a Stremio addon manifest URL (like https://catalog.nuvio.tv/manifest.json) to unlock content.",
        targetLabel = "Settings -> Services -> Addons -> Paste Manifest URL",
        targetIcon = Icons.Rounded.Extension,
        actionLabel = "Open Addons",
        previewPills = listOf("catalog.nuvio.tv", "Stremio Compatible", "Reorder"),
        accentStart = Color(0xFF6B5BFF),
        accentEnd = Color(0xFF2B7FFF),
    ),
    OnboardingStepSpec(
        title = "Fast Downloads & External Apps",
        description = "We switched you to the Downloads tab! Tap the Download icon on any stream card for 4x Multi-Connection In-App Download or auto-redirect to FDM / 1DM / ADM.",
        targetLabel = "Downloads Tab in the navigation bar, or Settings -> Watch -> Downloads & Storage",
        targetIcon = Icons.Rounded.Download,
        actionLabel = "Open Downloads",
        previewPills = listOf("4x Turbo", "FDM / 1DM", "Downloads/NavPlay"),
        accentStart = Color(0xFF2B7FFF),
        accentEnd = Color(0xFF6B5BFF),
    ),
    OnboardingStepSpec(
        title = "Cinema Player & Glass Studio",
        description = "MPVKit, ExoPlayer, and libass ASS/SSA subtitles with audio/subtitle sync. Customize Liquid Glass blur, AMOLED Black & accents.",
        targetLabel = "Settings -> Look -> Appearance & Settings -> Watch -> Playback",
        targetIcon = Icons.Rounded.Palette,
        actionLabel = "Open Appearance",
        previewPills = listOf("MPVKit + libass", "AMOLED Black", "Liquid Glass"),
        accentStart = Color(0xFF38BDF8),
        accentEnd = Color(0xFF6B5BFF),
    ),
)

@Composable
fun NavPlayOnboardingOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onFocusStep: (Int) -> Unit = {},
    onStepAction: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    PlatformBackHandler(enabled = true, onBack = onDismiss)
    var stepIndex by remember { mutableIntStateOf(0) }
    val step = onboardingStepSpecs[stepIndex]
    val total = onboardingStepSpecs.size

    LaunchedEffect(stepIndex) {
        onFocusStep(stepIndex)
    }

    val cardShape = RoundedCornerShape(24.dp)
    val accentBrush = Brush.linearGradient(listOf(step.accentStart, step.accentEnd))

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .liquidTouch(onClick = {})
            .padding(horizontal = 18.dp, vertical = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(bottom = 68.dp)
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF101116).copy(alpha = 0.98f),
                            Color(0xFF08090D).copy(alpha = 0.99f),
                        ),
                    ),
                )
                .border(BorderStroke(1.25.dp, accentBrush), cardShape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentBrush)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "${stepIndex + 1} / $total",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Skip",
                        color = Color(0xFFCBD5E1),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            AnimatedContent(
                targetState = stepIndex,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboardingStepContent",
            ) { idx ->
                val current = onboardingStepSpecs[idx]
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            current.accentStart.copy(alpha = 0.28f),
                                            current.accentEnd.copy(alpha = 0.28f),
                                        ),
                                    ),
                                )
                                .border(
                                    1.dp,
                                    Brush.linearGradient(listOf(current.accentStart, current.accentEnd)),
                                    RoundedCornerShape(14.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = current.targetIcon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (idx == 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NavPlayDefaultAvatars.presets.take(5).forEach { preset ->
                                        NavPlayAvatarBadge(
                                            preset = preset,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = current.description,
                        color = Color(0xFFD6DCE8),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 20.sp,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        current.previewPills.forEach { pill ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.09f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = pill,
                                    color = Color(0xFFF1F5F9),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(current.accentStart.copy(alpha = 0.16f))
                            .border(1.dp, current.accentStart.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = current.targetIcon,
                            contentDescription = null,
                            tint = current.accentEnd,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = current.targetLabel,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(total) { index ->
                    val active = index == stepIndex
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(width = if (active) 22.dp else 7.dp, height = 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) step.accentEnd
                                else Color.White.copy(alpha = 0.25f),
                            ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (stepIndex > 0) {
                    OutlinedButton(
                        onClick = { stepIndex -= 1 },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    ) {
                        Text("Back", fontWeight = FontWeight.Medium)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onStepAction(stepIndex)
                    },
                    border = BorderStroke(1.dp, step.accentEnd.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = step.accentEnd),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(step.actionLabel, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }

                Button(
                    onClick = {
                        if (stepIndex < total - 1) {
                            stepIndex += 1
                        } else {
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = step.accentStart,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (stepIndex < total - 1) "Next" else "Done",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
