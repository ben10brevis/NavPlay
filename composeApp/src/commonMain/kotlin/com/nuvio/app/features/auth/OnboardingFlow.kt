package com.nuvio.app.features.auth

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.DeviceLinkAuthRepository
import com.nuvio.app.core.auth.DeviceLinkAuthState
import com.nuvio.app.core.sync.ProfileSettingsSync
import com.nuvio.app.core.ui.AppTheme
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.labelRes
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.features.settings.AppBrandWordmark
import com.nuvio.app.features.settings.NavBarStyle
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.features.streams.StreamAutoPlayMode
import com.nuvio.app.features.streams.StreamAutoPlayQuality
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

private val OnboardingThemes = listOf(
    AppTheme.WHITE,
    AppTheme.GOLD,
    AppTheme.OCEAN,
    AppTheme.VIOLET,
    AppTheme.CRIMSON,
    AppTheme.EMERALD,
    AppTheme.ARCTIC_BLUE,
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
    val selectedTheme by ThemeSettingsRepository.selectedTheme.collectAsStateWithLifecycle()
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
    var hasAutoAdvancedOnSignIn by rememberSaveable { mutableStateOf(false) }

    val signedInEmail = (authState as? AuthState.Authenticated)
        ?.takeUnless { it.isAnonymous }
        ?.email

    // Automatically advance from Step 1 to Step 2 when Google or TV Link sign-in succeeds
    LaunchedEffect(authState) {
        val authed = authState as? AuthState.Authenticated
        if (authed != null && !authed.isAnonymous && currentPage == 0 && !hasAutoAdvancedOnSignIn) {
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
                if (ProfileRepository.state.value.profiles.isEmpty()) {
                    ProfileRepository.createProfile(
                        name = profileName.trim().ifBlank { "Primary" },
                        avatarColorHex = profileColorHex,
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = statusBarTop + 16.dp, bottom = navBarBottom + 16.dp)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize(),
        ) {
            // Top Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(AuthTextPrimary),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Top Row: Back & Step Indicator & Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (currentPage > 0) {
                    Surface(
                        onClick = { navigateTo(currentPage - 1) },
                        shape = CircleShape,
                        color = AuthFieldBackground,
                        border = BorderStroke(1.dp, AuthFieldBorder),
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp),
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
                    Text(
                        text = "Step 1 of $ONBOARDING_TOTAL_STEPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuthTextSecondary,
                    )
                }

                if (currentPage > 0) {
                    Text(
                        text = "Step ${currentPage + 1} of $ONBOARDING_TOTAL_STEPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = AuthTextSecondary,
                    )
                }

                Surface(
                    onClick = ::finishOnboarding,
                    enabled = !isFinishing,
                    shape = CircleShape,
                    color = AuthFieldBackground,
                    border = BorderStroke(1.dp, AuthFieldBorder),
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = AuthTextPrimary,
                            fontWeight = FontWeight.Medium,
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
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
                        selectedColorHex = profileColorHex,
                        onSelectColorHex = { profileColorHex = it },
                        signedInEmail = signedInEmail,
                        onContinue = { navigateTo(2) },
                    )

                    2 -> OnboardingLookAndFeelStep(
                        selectedTheme = selectedTheme,
                        onSelectTheme = { ThemeSettingsRepository.setTheme(it) },
                        amoledEnabled = amoledEnabled,
                        onToggleAmoled = { ThemeSettingsRepository.setAmoled(it) },
                        navBarStyle = navBarStyle,
                        onSelectNavBarStyle = { ThemeSettingsRepository.setNavBarStyle(it) },
                        onContinue = { navigateTo(3) },
                    )

                    else -> OnboardingPlaybackReadyStep(
                        signedInEmail = signedInEmail,
                        profileName = profileName.trim().ifBlank { "Primary" },
                        selectedThemeName = stringResource(selectedTheme.labelRes),
                        amoledEnabled = amoledEnabled,
                        preferredLanguage = playerSettings.preferredAudioLanguage,
                        onSelectLanguage = { PlayerSettingsRepository.setPreferredAudioLanguage(it) },
                        preferredQuality = playerSettings.streamAutoPlayPreferredQuality,
                        onSelectQuality = { PlayerSettingsRepository.setStreamAutoPlayPreferredQuality(it) },
                        autoPlayEnabled = playerSettings.streamAutoPlayMode != StreamAutoPlayMode.MANUAL,
                        onToggleAutoPlay = { enabled ->
                            PlayerSettingsRepository.setStreamAutoPlayMode(
                                if (enabled) StreamAutoPlayMode.FIRST_STREAM else StreamAutoPlayMode.MANUAL,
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
            Spacer(modifier = Modifier.height(16.dp))
            AppBrandWordmark(
                contentDescription = null,
                modifier = Modifier.height(42.dp),
            )
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Your cinema, synced everywhere.",
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = AuthTextPrimary,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(Res.string.compose_auth_tagline) +
                    ". Sign in with Google to save your addons, plugins, and settings across devices.",
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = AuthTextSecondary,
                    lineHeight = 22.sp,
                ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp, bottom = 8.dp),
        ) {
            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.error,
                    ),
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            AuthPrimaryButton(
                text = "Continue with Google",
                isLoading = isSigningInWithGoogle,
                enabled = !isSigningInWithGoogle,
                height = 54.dp,
                scale = 1f,
                onClick = onGoogleSignIn,
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (deviceLinkEnabled) {
                DeviceLinkAuthSection(
                    state = deviceLinkAuthState,
                    enabled = !isSigningInWithGoogle,
                    height = 54.dp,
                    scale = 1f,
                    onStart = onStartDeviceLink,
                    onCancel = onCancelDeviceLink,
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            AuthSecondaryButton(
                text = stringResource(Res.string.compose_auth_continue_without_account),
                enabled = !isSigningInWithGoogle,
                height = 54.dp,
                scale = 1f,
                onClick = onContinueAsGuest,
            )

            Spacer(modifier = Modifier.height(12.dp))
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
    selectedColorHex: String,
    onSelectColorHex: (String) -> Unit,
    signedInEmail: String?,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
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
                        "Signed in as $signedInEmail. Your addons, plugins, and settings will sync automatically."
                    } else {
                        "Personalize your local profile. You can link a Google account later in Settings."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = AuthTextSecondary,
                    ),
                )
            }

            // Avatar Preview + Color Picker
            val selectedColor = remember(selectedColorHex) {
                parseHexColorOrDefault(selectedColorHex)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(selectedColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = profileName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OnboardingAvatarColors.forEach { hex ->
                        val color = parseHexColorOrDefault(hex)
                        val isSelected = hex.equals(selectedColorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, Color.White, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { onSelectColorHex(hex) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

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
                modifier = Modifier.fillMaxWidth(),
            )
        }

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
private fun OnboardingLookAndFeelStep(
    selectedTheme: AppTheme,
    onSelectTheme: (AppTheme) -> Unit,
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
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Look & feel",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = "Pick your accent theme, pure black AMOLED mode, and navigation bar style.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = AuthTextSecondary,
                    ),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Accent Theme",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OnboardingThemes.forEach { theme ->
                        OnboardingChoiceChip(
                            label = stringResource(theme.labelRes),
                            selected = selectedTheme == theme,
                            onClick = { onSelectTheme(theme) },
                        )
                    }
                }
            }

            OnboardingToggleCard(
                title = "AMOLED Pure Black",
                subtitle = "Use true #000000 backgrounds on OLED displays.",
                checked = amoledEnabled,
                onCheckedChange = onToggleAmoled,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Navigation Bar Style",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OnboardingNavBarStyles.forEach { style ->
                        OnboardingChoiceChip(
                            label = stringResource(style.labelRes),
                            selected = navBarStyle == style,
                            onClick = { onSelectNavBarStyle(style) },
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
    selectedThemeName: String,
    amoledEnabled: Boolean,
    preferredLanguage: String,
    onSelectLanguage: (String) -> Unit,
    preferredQuality: StreamAutoPlayQuality,
    onSelectQuality: (StreamAutoPlayQuality) -> Unit,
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        OnboardingChoiceChip(
                            label = label,
                            selected = preferredLanguage.equals(code, ignoreCase = true),
                            onClick = { onSelectLanguage(code) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    StreamAutoPlayQuality.entries.forEach { quality ->
                        OnboardingChoiceChip(
                            label = quality.label,
                            selected = preferredQuality == quality,
                            onClick = { onSelectQuality(quality) },
                        )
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AuthFieldBackground)
                    .border(1.dp, AuthFieldBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Setup Summary",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = AuthTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(
                    text = "Account: ${signedInEmail ?: "Guest (Local)"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuthTextSecondary,
                )
                Text(
                    text = "Profile: $profileName",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuthTextSecondary,
                )
                Text(
                    text = "Appearance: $selectedThemeName${if (amoledEnabled) " • AMOLED" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuthTextSecondary,
                )
                Text(
                    text = "Stream: $selectedLangLabel • ${preferredQuality.label}" +
                        if (autoPlayEnabled) " • Auto-Play" else " • Manual",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuthTextSecondary,
                )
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
private fun OnboardingChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) AuthTextPrimary else AuthFieldBackground,
        border = BorderStroke(1.dp, if (selected) AuthTextPrimary else AuthFieldBorder),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (selected) Color(0xFF111111) else AuthTextPrimary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AuthFieldBackground)
            .border(1.dp, AuthFieldBorder, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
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
