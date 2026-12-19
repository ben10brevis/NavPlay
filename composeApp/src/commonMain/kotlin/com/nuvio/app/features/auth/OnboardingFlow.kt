package com.nuvio.app.features.auth
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import com.nuvio.app.core.ui.glass.LiquidGlassToggle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.DeviceLinkAuthRepository
import com.nuvio.app.core.auth.DeviceLinkAuthState
import com.nuvio.app.core.sync.ProfileSettingsSync
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.glass.GlassCard
import com.nuvio.app.core.ui.glass.GlassChip
import com.nuvio.app.core.ui.glass.GlassSurface
import com.nuvio.app.core.ui.glass.LiquidGlassSegmentedControl
import com.nuvio.app.core.ui.glass.liquidGlassInteractive
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.profiles.AvatarCatalogItem
import com.nuvio.app.features.profiles.AvatarPicker
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.NavPlayAvatarBadge
import com.nuvio.app.features.profiles.NavPlayDefaultAvatars
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.profiles.avatarImageUrl
import com.nuvio.app.features.settings.AppBrandWordmark
import com.nuvio.app.features.settings.NavBarStyle
import com.nuvio.app.features.settings.ThemeSettingsRepository
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_auth_continue_without_account
import nuvio.composeapp.generated.resources.compose_auth_store_locally
import nuvio.composeapp.generated.resources.compose_auth_tagline
import org.jetbrains.compose.resources.stringResource

private const val ONBOARDING_TOTAL_STEPS = 4

private val OnboardingAvatarColors = listOf(
    "#E50914",
    "#2563EB",
    "#7C3AED",
    "#059669",
    "#D97706",
    "#DB2777",
)

private val OnboardingNavBarStyles = listOf(
    NavBarStyle.LIQUID,
    NavBarStyle.ADAPTIVE,
    NavBarStyle.COMPACT,
    NavBarStyle.CLASSIC,
)

private val OnboardingLanguageChoices: List<Pair<String, String>> = listOf(
    AudioLanguageOption.DEVICE to "Device",
    "en" to "English",
    "hi" to "Hindi",
    "ta" to "Tamil",
    "te" to "Telugu",
    "ml" to "Malayalam",
    "es" to "Spanish",
    "fr" to "French",
    "de" to "German",
    "ja" to "Japanese",
    "ko" to "Korean",
)

@Composable
internal fun OnboardingFlow(
    deviceLinkAuthState: DeviceLinkAuthState,
    deviceLinkEnabled: Boolean,
    authError: String?,
    authNotice: String?,
    onStartDeviceLink: () -> Unit,
    onCancelDeviceLink: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val authState by AuthRepository.state.collectAsStateWithLifecycle()
    val profileState by ProfileRepository.state.collectAsStateWithLifecycle()
    val avatars by AvatarRepository.avatars.collectAsStateWithLifecycle()
    val amoledEnabled by ThemeSettingsRepository.amoledEnabled.collectAsStateWithLifecycle()
    val navBarStyle by ThemeSettingsRepository.navBarStyle.collectAsStateWithLifecycle()
    val playerSettings by PlayerSettingsRepository.uiState.collectAsStateWithLifecycle()

    var currentPage by rememberSaveable { mutableIntStateOf(0) }
    var previousPage by rememberSaveable { mutableIntStateOf(0) }
    var isSigningInWithGoogle by rememberSaveable { mutableStateOf(false) }
    var isFinishing by rememberSaveable { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    var profileName by rememberSaveable { mutableStateOf("Primary") }
    var profileColorHex by rememberSaveable { mutableStateOf(OnboardingAvatarColors.first()) }
    var selectedAvatarId by rememberSaveable {
        mutableStateOf<String?>(NavPlayDefaultAvatars.defaultPresetForProfileIndex(1).id)
    }
    var hasAutoAdvancedOnSignIn by rememberSaveable { mutableStateOf(false) }
    var hasSyncedProfileFromAccount by rememberSaveable { mutableStateOf(false) }

    val signedInEmail = (authState as? AuthState.Authenticated)
        ?.takeUnless { it.isAnonymous }
        ?.email

    val selectedAvatarItem = remember(selectedAvatarId, avatars) {
        selectedAvatarId?.let { id -> avatars.firstOrNull { it.id == id } }
    }

    LaunchedEffect(Unit) {
        AvatarRepository.fetchAvatars()
    }

    // Automatically advance from Step 1 to Step 2 when Google or TV Link sign-in succeeds,
    // and sync any existing profile picture & name from the account.
    LaunchedEffect(authState, profileState.profiles) {
        val authed = authState as? AuthState.Authenticated
        if (authed != null && !authed.isAnonymous) {
            ProfileRepository.ensureLoaded(authed.userId)
            val existingPrimary = profileState.profiles.firstOrNull { it.profileIndex == 1 }
                ?: profileState.profiles.firstOrNull()
            if (existingPrimary != null && !hasSyncedProfileFromAccount) {
                hasSyncedProfileFromAccount = true
                if (existingPrimary.name.isNotBlank()) {
                    profileName = existingPrimary.name
                }
                existingPrimary.avatarId?.let { selectedAvatarId = it }
                profileColorHex = existingPrimary.avatarColorHex
            }
            if (currentPage == 0 && !hasAutoAdvancedOnSignIn) {
                hasAutoAdvancedOnSignIn = true
                isSigningInWithGoogle = false
                val emailPrefix = authed.email?.substringBefore("@")?.trim()
                if (!emailPrefix.isNullOrBlank() && profileName == "Primary") {
                    profileName = emailPrefix
                }
                previousPage = currentPage
                currentPage = 1
            }
        }
    }

    fun navigateTo(page: Int) {
        val clamped = page.coerceIn(0, ONBOARDING_TOTAL_STEPS - 1)
        if (clamped != currentPage) {
            previousPage = currentPage
            currentPage = clamped
        }
    }

    fun finishOnboarding() {
        if (isFinishing) return
        isFinishing = true
        DeviceLinkAuthRepository.cancel()
        scope.launch {
            if (AuthRepository.state.value !is AuthState.Authenticated) {
                AuthRepository.signInAnonymously()
            }
            val currentAuth = AuthRepository.state.value as? AuthState.Authenticated
            if (currentAuth != null) {
                ProfileRepository.ensureLoaded(currentAuth.userId)
                val resolvedName = profileName.trim().ifBlank { "Primary" }
                val resolvedColor = selectedAvatarItem?.bgColor ?: profileColorHex
                val existingPrimary = ProfileRepository.state.value.profiles.firstOrNull { it.profileIndex == 1 }
                    ?: ProfileRepository.state.value.profiles.firstOrNull()
                if (existingPrimary == null) {
                    ProfileRepository.createProfile(
                        name = resolvedName,
                        avatarColorHex = resolvedColor,
                        avatarId = selectedAvatarId,
                    )
                } else if (existingPrimary.name != resolvedName || existingPrimary.avatarId != selectedAvatarId) {
                    ProfileRepository.updateProfile(
                        profileIndex = existingPrimary.profileIndex,
                        name = resolvedName,
                        avatarColorHex = resolvedColor,
                        avatarId = selectedAvatarId,
                        avatarUrl = existingPrimary.avatarUrl,
                        profileBackgroundId = existingPrimary.profileBackgroundId,
                        profileBackgroundUrl = existingPrimary.profileBackgroundUrl,
                        usesPrimaryAddons = existingPrimary.usesPrimaryAddons,
                    )
                }
                if (!currentAuth.isAnonymous) {
                    ProfileSettingsSync.pushCurrentProfileToRemote()
                }
            }
            AuthRepository.markFirstRunCompleted()
            isFinishing = false
            onComplete()
        }
    }

    PlatformBackHandler(enabled = currentPage > 0) {
        navigateTo(currentPage - 1)
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val progressFraction by animateFloatAsState(
        targetValue = (currentPage + 1).toFloat() / ONBOARDING_TOTAL_STEPS.toFloat(),
        animationSpec = tween(durationMillis = 320),
        label = "onboardingProgress",
    )
    val accentColor = MaterialTheme.nuvio.colors.accent

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = statusBarTop + 16.dp, bottom = navBarBottom + 16.dp)
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize(),
        ) {
            // Liquid Glass Progress Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accentColor, AuthTextPrimary),
                            ),
                        ),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Liquid Glass Top Bar: Back, Step Pill, Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (currentPage > 0) {
                    GlassSurface(
                        shape = CircleShape,
                        useBackdropBlur = true,
                        modifier = Modifier
                            .size(40.dp)
                            .liquidTouch{ navigateTo(currentPage - 1) },
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = AuthTextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(40.dp))
                }

                GlassSurface(
                    shape = CircleShape,
                    useBackdropBlur = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = "Step ${currentPage + 1} of $ONBOARDING_TOTAL_STEPS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }

                GlassSurface(
                    shape = CircleShape,
                    useBackdropBlur = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp),
                    modifier = Modifier.liquidTouch(enabled = !isFinishing) { finishOnboarding() },
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val movingForward = currentPage >= previousPage
            AnimatedContent(
                targetState = currentPage,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val dir = if (movingForward) 1 else -1
                    (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 4 * dir })
                        .togetherWith(
                            fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { -it / 5 * dir },
                        )
                },
                label = "onboardingStepContent",
            ) { page ->
                when (page) {
                    0 -> OnboardingWelcomeStep(
                        isSigningInWithGoogle = isSigningInWithGoogle,
                        errorMessage = localError ?: authError ?: authNotice,
                        deviceLinkAuthState = deviceLinkAuthState,
                        deviceLinkEnabled = deviceLinkEnabled,
                        onGoogleSignIn = {
                            if (isSigningInWithGoogle) return@OnboardingWelcomeStep
                            localError = null
                            AuthRepository.clearError()
                            AuthRepository.clearNotice()
                            DeviceLinkAuthRepository.cancel()
                            isSigningInWithGoogle = true
                            scope.launch {
                                AuthRepository.getGoogleSignInUrl()
                                    .onSuccess { url ->
                                        runCatching { uriHandler.openUri(url) }
                                            .onFailure { err ->
                                                localError = err.message ?: "Unable to open Google sign-in."
                                            }
                                    }
                                isSigningInWithGoogle = false
                            }
                        },
                        onStartDeviceLink = onStartDeviceLink,
                        onCancelDeviceLink = onCancelDeviceLink,
                        onContinueAsGuest = {
                            DeviceLinkAuthRepository.cancel()
                            if (AuthRepository.state.value !is AuthState.Authenticated) {
                                AuthRepository.signInAnonymously()
                            }
                            navigateTo(1)
                        },
                    )

                    1 -> OnboardingProfileStep(
                        profileName = profileName,
                        onProfileNameChange = { profileName = it },
                        avatars = avatars,
                        selectedAvatarItem = selectedAvatarItem,
                        selectedColorHex = profileColorHex,
                        onAvatarSelected = { avatar ->
                            selectedAvatarId = avatar.id
                            avatar.bgColor?.let { profileColorHex = it }
                        },
                        signedInEmail = signedInEmail,
                        onContinue = { navigateTo(2) },
                    )

                    2 -> OnboardingLookAndFeelStep(
                        amoledEnabled = amoledEnabled,
                        onToggleAmoled = { ThemeSettingsRepository.setAmoled(it) },
                        navBarStyle = navBarStyle,
                        onSelectNavBarStyle = { ThemeSettingsRepository.setNavBarStyle(it) },
                        onContinue = { navigateTo(3) },
                    )

                    else -> OnboardingPlaybackReadyStep(
                        signedInEmail = signedInEmail,
                        profileName = profileName.trim().ifBlank { "Primary" },
                        selectedAvatarItem = selectedAvatarItem,
                        selectedColorHex = profileColorHex,
                        amoledEnabled = amoledEnabled,
                        preferredLanguage = playerSettings.preferredAudioLanguage,
                        onSelectLanguage = { PlayerSettingsRepository.setPreferredAudioLanguage(it) },
                        preferredQuality = playerSettings.streamAutoPlayPreferredQuality,
                        onSelectQuality = { PlayerSettingsRepository.setStreamAutoPlayPreferredQuality(it) },
                        autoPlayEnabled = playerSettings.streamAutoPlayMode != com.nuvio.app.features.streams.StreamAutoPlayMode.MANUAL,
                        onToggleAutoPlay = { enabled ->
                            PlayerSettingsRepository.setStreamAutoPlayMode(
                                if (enabled) com.nuvio.app.features.streams.StreamAutoPlayMode.FIRST_STREAM
                                else com.nuvio.app.features.streams.StreamAutoPlayMode.MANUAL,
                            )
                        },
                        fallbackOnFailure = playerSettings.streamAutoPlayFallbackOnFailure,
                        onToggleFallbackOnFailure = { PlayerSettingsRepository.setStreamAutoPlayFallbackOnFailure(it) },
                        skipIntroEnabled = playerSettings.skipIntroEnabled,
                        onToggleSkipIntro = { PlayerSettingsRepository.setSkipIntroEnabled(it) },
                        holdToSpeedEnabled = playerSettings.holdToSpeedEnabled,
                        onToggleHoldToSpeed = { PlayerSettingsRepository.setHoldToSpeedEnabled(it) },
                        touchGesturesEnabled = playerSettings.touchGesturesEnabled,
                        onToggleTouchGestures = { PlayerSettingsRepository.setTouchGesturesEnabled(it) },
                        isFinishing = isFinishing,
                        onEnterApp = ::finishOnboarding,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep(
    isSigningInWithGoogle: Boolean,
    errorMessage: String?,
    deviceLinkAuthState: DeviceLinkAuthState,
    deviceLinkEnabled: Boolean,
    onGoogleSignIn: () -> Unit,
    onStartDeviceLink: () -> Unit,
    onCancelDeviceLink: () -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Spacer(modifier = Modifier.height(12.dp))
            AppBrandWordmark(
                contentDescription = null,
                modifier = Modifier.height(44.dp),
            )
            Spacer(modifier = Modifier.height(24.dp))

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                useBackdropBlur = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your cinema, synced everywhere.",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = AuthTextPrimary,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = stringResource(Res.string.compose_auth_tagline) +
                            ". Sign in with Google to sync your profile pictures, addons, plugins, and settings across every device.",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = AuthTextSecondary,
                            lineHeight = 22.sp,
                        ),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.error,
                    ),
                )
            }

            // Optical Sapphire Liquid Glass Google Sign-In Pill
            GlassSurface(
                shape = CircleShape,
                tintColor = Color(0xFF0E2544),
                tintAlpha = 0.64f,
                useBackdropBlur = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .liquidTouch(enabled = !isSigningInWithGoogle, onClick = onGoogleSignIn),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSigningInWithGoogle) {
                        NuvioLoadingIndicator(
                            modifier = Modifier.size(20.dp),
                            color = AuthTextPrimary,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.92f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "G",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = Color(0xFF4285F4),
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                )
                            }
                            Text(
                                text = "Continue with Google",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = AuthTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }

            if (deviceLinkEnabled) {
                DeviceLinkAuthSection(
                    state = deviceLinkAuthState,
                    enabled = !isSigningInWithGoogle,
                    height = 54.dp,
                    scale = 1f,
                    onStart = onStartDeviceLink,
                    onCancel = onCancelDeviceLink,
                )
            }

            GlassSurface(
                shape = CircleShape,
                tintColor = Color(0xFF071224),
                tintAlpha = 0.46f,
                useBackdropBlur = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .liquidTouch(enabled = !isSigningInWithGoogle, onClick = onContinueAsGuest),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.compose_auth_continue_without_account),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }

            Text(
                text = stringResource(Res.string.compose_auth_store_locally),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = AuthTextSecondary,
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun OnboardingProfileStep(
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    avatars: List<AvatarCatalogItem>,
    selectedAvatarItem: AvatarCatalogItem?,
    selectedColorHex: String,
    onAvatarSelected: (AvatarCatalogItem) -> Unit,
    signedInEmail: String?,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Set up your profile",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = if (signedInEmail != null) {
                        "Signed in as $signedInEmail. Your profile picture, addons, and settings sync automatically."
                    } else {
                        "Pick a profile picture and name. You can link a Google account later in Settings."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = AuthTextSecondary,
                    ),
                )
            }

            // Liquid Glass Profile Preview & Name Card
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                useBackdropBlur = true,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    OnboardingAvatarPreview(
                        avatarItem = selectedAvatarItem,
                        fallbackColorHex = selectedColorHex,
                        profileName = profileName,
                        sizeDp = 72,
                    )
                    OutlinedTextField(
                        value = profileName,
                        onValueChange = onProfileNameChange,
                        label = { Text("Profile name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = AuthTextPrimary,
                            unfocusedTextColor = AuthTextPrimary,
                            focusedBorderColor = AuthTextPrimary,
                            unfocusedBorderColor = AuthFieldBorder,
                            focusedLabelColor = AuthTextPrimary,
                            unfocusedLabelColor = AuthTextSecondary,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Synced Profile Pictures Picker inside Liquid Glass Card
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                useBackdropBlur = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Choose Profile Picture",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    AvatarPicker(
                        avatars = avatars,
                        selectedAvatarId = selectedAvatarItem?.id,
                        onAvatarSelected = onAvatarSelected,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AuthPrimaryButton(
            text = "Continue",
            isLoading = false,
            enabled = true,
            height = 54.dp,
            scale = 1f,
            onClick = onContinue,
        )
    }
}

@Composable
private fun OnboardingAvatarPreview(
    avatarItem: AvatarCatalogItem?,
    fallbackColorHex: String,
    profileName: String,
    sizeDp: Int,
) {
    val bgColor = remember(avatarItem, fallbackColorHex) {
        parseHexColorOrDefault(avatarItem?.bgColor ?: fallbackColorHex)
    }
    val builtInPreset = avatarItem?.let { NavPlayDefaultAvatars.findPreset(it.id) }
    val remoteUrl = avatarItem?.let { avatarImageUrl(it) }
    val accent = MaterialTheme.nuvio.colors.accent

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), accent)),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            builtInPreset != null -> NavPlayAvatarBadge(
                preset = builtInPreset,
                modifier = Modifier.fillMaxSize(),
            )
            !remoteUrl.isNullOrBlank() -> AsyncImage(
                model = remoteUrl,
                contentDescription = avatarItem?.displayName ?: profileName,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            else -> Text(
                text = profileName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingLookAndFeelStep(
    amoledEnabled: Boolean,
    onToggleAmoled: (Boolean) -> Unit,
    navBarStyle: NavBarStyle,
    onSelectNavBarStyle: (NavBarStyle) -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Look & feel",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = "Deep Sapphire Liquid Glass is active. Customize AMOLED black and navigation style.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = AuthTextSecondary,
                    ),
                )
            }

            OnboardingToggleCard(
                title = "AMOLED Pure Black",
                subtitle = "Use true #000000 backgrounds on OLED displays.",
                checked = amoledEnabled,
                onCheckedChange = onToggleAmoled,
            )

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                useBackdropBlur = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Navigation Bar Style",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    val labels = OnboardingNavBarStyles.map { stringResource(it.labelRes) }
                    val selectedIdx = OnboardingNavBarStyles.indexOf(navBarStyle).coerceAtLeast(0)
                    Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        LiquidGlassSegmentedControl(
                            options = labels,
                            selectedIndex = selectedIdx,
                            onSelect = { idx -> onSelectNavBarStyle(OnboardingNavBarStyles[idx]) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AuthPrimaryButton(
            text = "Continue",
            isLoading = false,
            enabled = true,
            height = 54.dp,
            scale = 1f,
            onClick = onContinue,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingPlaybackReadyStep(
    signedInEmail: String?,
    profileName: String,
    selectedAvatarItem: AvatarCatalogItem?,
    selectedColorHex: String,
    amoledEnabled: Boolean,
    preferredLanguage: String,
    onSelectLanguage: (String) -> Unit,
    preferredQuality: com.nuvio.app.features.streams.StreamAutoPlayQuality,
    onSelectQuality: (com.nuvio.app.features.streams.StreamAutoPlayQuality) -> Unit,
    autoPlayEnabled: Boolean,
    onToggleAutoPlay: (Boolean) -> Unit,
    fallbackOnFailure: Boolean,
    onToggleFallbackOnFailure: (Boolean) -> Unit,
    skipIntroEnabled: Boolean,
    onToggleSkipIntro: (Boolean) -> Unit,
    holdToSpeedEnabled: Boolean,
    onToggleHoldToSpeed: (Boolean) -> Unit,
    touchGesturesEnabled: Boolean,
    onToggleTouchGestures: (Boolean) -> Unit,
    isFinishing: Boolean,
    onEnterApp: () -> Unit,
) {
    val selectedLangLabel = OnboardingLanguageChoices
        .firstOrNull { it.first.equals(preferredLanguage, ignoreCase = true) }
        ?.second
        ?: preferredLanguage.uppercase()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Playback & ready",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = "Choose your default stream language, quality, and player defaults.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = AuthTextSecondary,
                    ),
                )
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                useBackdropBlur = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Default Stream Language",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OnboardingLanguageChoices.forEach { (code, label) ->
                            GlassChip(
                                label = label,
                                selected = preferredLanguage.equals(code, ignoreCase = true),
                                onClick = { onSelectLanguage(code) },
                            )
                        }
                    }
                }
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                useBackdropBlur = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Preferred Stream Quality",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        com.nuvio.app.features.streams.StreamAutoPlayQuality.entries.forEach { quality ->
                            GlassChip(
                                label = quality.label,
                                selected = preferredQuality == quality,
                                onClick = { onSelectQuality(quality) },
                            )
                        }
                    }
                }
            }

            OnboardingToggleCard(
                title = "Auto-Play Without Source Selection",
                subtitle = "Automatically start the best matching stream for movies and episodes.",
                checked = autoPlayEnabled,
                onCheckedChange = onToggleAutoPlay,
            )

            if (autoPlayEnabled) {
                OnboardingToggleCard(
                    title = "Auto-Switch Server on Failure",
                    subtitle = "Automatically try the next matching server if a source fails.",
                    checked = fallbackOnFailure,
                    onCheckedChange = onToggleFallbackOnFailure,
                )
            }

            OnboardingToggleCard(
                title = "Skip Intro Button",
                subtitle = "Show skip intro prompts when segments are detected.",
                checked = skipIntroEnabled,
                onCheckedChange = onToggleSkipIntro,
            )

            OnboardingToggleCard(
                title = "Hold to Speed (2x)",
                subtitle = "Press and hold on the player to temporarily speed up playback.",
                checked = holdToSpeedEnabled,
                onCheckedChange = onToggleHoldToSpeed,
            )

            OnboardingToggleCard(
                title = "Touch Gestures",
                subtitle = "Swipe vertically on the player for brightness and volume.",
                checked = touchGesturesEnabled,
                onCheckedChange = onToggleTouchGestures,
            )

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                useBackdropBlur = true,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    OnboardingAvatarPreview(
                        avatarItem = selectedAvatarItem,
                        fallbackColorHex = selectedColorHex,
                        profileName = profileName,
                        sizeDp = 50,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Setup Summary",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = AuthTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Text(
                            text = "$profileName • ${signedInEmail ?: "Guest (Local)"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuthTextSecondary,
                        )
                        Text(
                            text = "Sapphire Liquid Glass${if (amoledEnabled) " • AMOLED" else ""} • $selectedLangLabel • ${preferredQuality.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AuthTextSecondary,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AuthPrimaryButton(
            text = "Enter NavPlay",
            isLoading = isFinishing,
            enabled = !isFinishing,
            height = 54.dp,
            scale = 1f,
            onClick = onEnterApp,
        )
    }
}

@Composable
private fun OnboardingToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .liquidTouch{ onCheckedChange(!checked) },
        useBackdropBlur = true,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = AuthTextSecondary,
                    ),
                )
            }
            LiquidGlassToggle(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

private fun parseHexColorOrDefault(hex: String): Color {
    val clean = hex.trim().removePrefix("#")
    val value = clean.toLongOrNull(16) ?: return Color(0xFFE50914)
    return when (clean.length) {
        6 -> Color(0xFF000000L or value)
        8 -> Color(value)
        else -> Color(0xFFE50914)
    }
}
