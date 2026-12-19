package com.nuvio.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import com.nuvio.app.core.ui.appearance.AnimationTokens
import com.nuvio.app.core.ui.appearance.AppearanceSettings
import com.nuvio.app.core.ui.appearance.LocalAnimationTokens
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayFontChoice
import com.nuvio.app.core.ui.appearance.NavPlayFontWeight
import com.nuvio.app.core.ui.appearance.NavPlayThemeMode
import com.nuvio.app.core.ui.appearance.PlatformAppearanceSupport
import com.nuvio.app.core.ui.appearance.rememberAnimationTokens
import com.nuvio.app.core.ui.glass.LiquidGlassBackground
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import com.nuvio.app.core.ui.glass.LocalNavPlayHazeState
import com.nuvio.app.core.ui.glass.rememberNavPlayGlassStyle
import com.nuvio.app.isDesktopPlatform
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.jetbrains_sans_bold
import nuvio.composeapp.generated.resources.jetbrains_sans_regular
import nuvio.composeapp.generated.resources.jetbrains_sans_semibold
import org.jetbrains.compose.resources.Font

val LocalAppTheme = staticCompositionLocalOf { AppTheme.WHITE }
val LocalThemePalette = staticCompositionLocalOf { ThemeColors.White }

val MaterialTheme.themePalette: ThemeColorPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalThemePalette.current

val MaterialTheme.appTheme: AppTheme
    @Composable
    @ReadOnlyComposable
    get() = LocalAppTheme.current

private fun contentColorFor(background: Color): Color =
    if (background.luminance() > 0.5f) Color(0xFF111111) else Color(0xFFF5F7F8)

private fun buildColorScheme(
    palette: ThemeColorPalette,
    isDark: Boolean,
    amoled: Boolean,
    dynamicScheme: ColorScheme?,
): ColorScheme {
    val base = if (isDark) {
        darkColorScheme(
            primary = palette.secondary,
            onPrimary = palette.onSecondary,
            primaryContainer = palette.focusBackground,
            onPrimaryContainer = contentColorFor(palette.focusBackground),
            secondary = palette.secondaryVariant,
            onSecondary = palette.onSecondaryVariant,
            background = if (amoled) Color.Black else palette.background,
            onBackground = Color(0xFFF5F7F8),
            surface = palette.backgroundElevated,
            onSurface = Color(0xFFF5F7F8),
            surfaceVariant = palette.backgroundCard,
            onSurfaceVariant = Color(0xFF9EA6B2),
            outline = Color(0xFF282C38),
            error = Color(0xFFE36A8A),
            onError = Color(0xFFFCE5EC),
        )
    } else {
        lightColorScheme(
            primary = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentBlue,
            onPrimary = Color.White,
            primaryContainer = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentViolet.copy(alpha = 0.14f),
            onPrimaryContainer = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightOnSurface,
            secondary = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.AccentCyan,
            onSecondary = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightOnSurface,
            background = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightBackground,
            onBackground = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightOnSurface,
            surface = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightSurface,
            onSurface = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightOnSurface,
            surfaceVariant = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightSurfaceVariant,
            onSurfaceVariant = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightOnSurfaceVariant,
            outline = com.nuvio.app.core.ui.glass.LiquidTokens.Colors.LavenderLightOutline,
            error = Color(0xFFDC2626),
            onError = Color.White,
        )
    }
    return if (dynamicScheme != null) {
        base.copy(
            primary = dynamicScheme.primary,
            onPrimary = dynamicScheme.onPrimary,
            primaryContainer = dynamicScheme.primaryContainer,
            onPrimaryContainer = dynamicScheme.onPrimaryContainer,
            secondary = dynamicScheme.secondary,
            onSecondary = dynamicScheme.onSecondary,
        )
    } else {
        base
    }
}

private fun NavPlayFontWeight.adjust(defaultWeight: FontWeight): FontWeight = when (this) {
    NavPlayFontWeight.LIGHT -> when (defaultWeight) {
        FontWeight.Bold -> FontWeight.SemiBold
        FontWeight.SemiBold -> FontWeight.Medium
        else -> FontWeight.Light
    }
    NavPlayFontWeight.REGULAR -> defaultWeight
    NavPlayFontWeight.MEDIUM -> when (defaultWeight) {
        FontWeight.Normal -> FontWeight.Medium
        else -> defaultWeight
    }
    NavPlayFontWeight.BOLD -> when (defaultWeight) {
        FontWeight.Normal -> FontWeight.SemiBold
        FontWeight.SemiBold -> FontWeight.Bold
        else -> FontWeight.Bold
    }
}

private val JetBrainsSans: FontFamily
    @Composable
    get() = FontFamily(
        Font(Res.font.jetbrains_sans_bold, FontWeight.Bold, FontStyle.Normal),
        Font(Res.font.jetbrains_sans_semibold, FontWeight.SemiBold, FontStyle.Normal),
        Font(Res.font.jetbrains_sans_regular, FontWeight.Normal, FontStyle.Normal),
    )

private val NuvioTypography: Typography
    @Composable
    get() = Typography(
        displayLarge = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.pageDisplay,
            lineHeight = NuvioTokens.LineHeight.pageDisplay,
            fontWeight = FontWeight.Bold,
            letterSpacing = NuvioTokens.LetterSpacing.pageDisplay,
        ),
        headlineLarge = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.headline,
            lineHeight = NuvioTokens.LineHeight.headline,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = NuvioTokens.LetterSpacing.headline,
        ),
        titleLarge = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.titleSm,
            lineHeight = NuvioTokens.LineHeight.materialTitleLarge,
            fontWeight = FontWeight.SemiBold,
        ),
        titleMedium = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyLg,
            lineHeight = NuvioTokens.LineHeight.bodyMd,
            fontWeight = FontWeight.SemiBold,
        ),
        bodyLarge = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyApp,
            lineHeight = NuvioTokens.LineHeight.bodyApp,
            fontWeight = FontWeight.Normal,
        ),
        bodyMedium = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyMd,
            lineHeight = NuvioTokens.LineHeight.bodyMd,
            fontWeight = FontWeight.Normal,
        ),
        labelLarge = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyMd,
            lineHeight = NuvioTokens.LineHeight.bodySm,
            fontWeight = FontWeight.SemiBold,
        ),
        labelMedium = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.labelSm,
            lineHeight = NuvioTokens.LineHeight.labelXs,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = NuvioTokens.LetterSpacing.label,
        ),
    )

private val NuvioTypeTokens: NuvioTypeScale
    @Composable
    get() = NuvioTypeScale(
        labelXs = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.labelXs,
            lineHeight = NuvioTokens.LineHeight.labelXs,
            fontWeight = FontWeight.SemiBold,
        ),
        labelSm = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.labelSm,
            lineHeight = NuvioTokens.LineHeight.labelSm,
            fontWeight = FontWeight.SemiBold,
        ),
        bodySm = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodySm,
            lineHeight = NuvioTokens.LineHeight.bodySm,
            fontWeight = FontWeight.Normal,
        ),
        bodyMd = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyMd,
            lineHeight = NuvioTokens.LineHeight.bodyMd,
            fontWeight = FontWeight.Normal,
        ),
        bodyLg = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.bodyLg,
            lineHeight = NuvioTokens.LineHeight.bodyLg,
            fontWeight = FontWeight.Normal,
        ),
        titleSm = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.titleSm,
            lineHeight = NuvioTokens.LineHeight.titleSm,
            fontWeight = FontWeight.SemiBold,
        ),
        titleMd = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.titleMd,
            lineHeight = NuvioTokens.LineHeight.titleMd,
            fontWeight = FontWeight.SemiBold,
        ),
        titleLg = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.titleLg,
            lineHeight = NuvioTokens.LineHeight.titleLg,
            fontWeight = FontWeight.SemiBold,
        ),
        displaySm = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.displaySm,
            lineHeight = NuvioTokens.LineHeight.displaySm,
            fontWeight = FontWeight.Bold,
        ),
        displayMd = TextStyle(
            fontFamily = JetBrainsSans,
            fontSize = NuvioTokens.Type.displayMd,
            lineHeight = NuvioTokens.LineHeight.displayMd,
            fontWeight = FontWeight.Bold,
        ),
    )

@Composable
private fun rememberNavPlayFontFamily(choice: NavPlayFontChoice): FontFamily =
    when (choice) {
        NavPlayFontChoice.JETBRAINS_SANS -> JetBrainsSans
        NavPlayFontChoice.SYSTEM_SANS -> FontFamily.SansSerif
        NavPlayFontChoice.SYSTEM_SERIF -> FontFamily.Serif
        NavPlayFontChoice.MONOSPACE -> FontFamily.Monospace
    }

private fun navPlayTypography(
    fontFamily: FontFamily,
    weightPref: NavPlayFontWeight,
): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.pageDisplay,
        lineHeight = NuvioTokens.LineHeight.pageDisplay,
        fontWeight = weightPref.adjust(FontWeight.Bold),
        letterSpacing = NuvioTokens.LetterSpacing.pageDisplay,
    ),
    headlineLarge = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.headline,
        lineHeight = NuvioTokens.LineHeight.headline,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
        letterSpacing = NuvioTokens.LetterSpacing.headline,
    ),
    titleLarge = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.titleSm,
        lineHeight = NuvioTokens.LineHeight.materialTitleLarge,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    titleMedium = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.bodyLg,
        lineHeight = NuvioTokens.LineHeight.bodyMd,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    bodyLarge = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.bodyApp,
        lineHeight = NuvioTokens.LineHeight.bodyApp,
        fontWeight = weightPref.adjust(FontWeight.Normal),
    ),
    bodyMedium = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.bodyMd,
        lineHeight = NuvioTokens.LineHeight.bodyMd,
        fontWeight = weightPref.adjust(FontWeight.Normal),
    ),
    labelLarge = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.bodyMd,
        lineHeight = NuvioTokens.LineHeight.bodySm,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    labelMedium = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.labelSm,
        lineHeight = NuvioTokens.LineHeight.labelXs,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
        letterSpacing = NuvioTokens.LetterSpacing.label,
    ),
)

private fun navPlayTypeTokens(
    fontFamily: FontFamily,
    weightPref: NavPlayFontWeight,
): NuvioTypeScale = NuvioTypeScale(
    labelXs = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.labelXs,
        lineHeight = NuvioTokens.LineHeight.labelXs,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    labelSm = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.labelSm,
        lineHeight = NuvioTokens.LineHeight.labelSm,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    bodySm = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.bodySm,
        lineHeight = NuvioTokens.LineHeight.bodySm,
        fontWeight = weightPref.adjust(FontWeight.Normal),
    ),
    bodyMd = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.bodyMd,
        lineHeight = NuvioTokens.LineHeight.bodyMd,
        fontWeight = weightPref.adjust(FontWeight.Normal),
    ),
    bodyLg = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.bodyLg,
        lineHeight = NuvioTokens.LineHeight.bodyLg,
        fontWeight = weightPref.adjust(FontWeight.Normal),
    ),
    titleSm = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.titleSm,
        lineHeight = NuvioTokens.LineHeight.titleSm,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    titleMd = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.titleMd,
        lineHeight = NuvioTokens.LineHeight.titleMd,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    titleLg = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.titleLg,
        lineHeight = NuvioTokens.LineHeight.titleLg,
        fontWeight = weightPref.adjust(FontWeight.SemiBold),
    ),
    displaySm = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.displaySm,
        lineHeight = NuvioTokens.LineHeight.displaySm,
        fontWeight = weightPref.adjust(FontWeight.Bold),
    ),
    displayMd = TextStyle(
        fontFamily = fontFamily,
        fontSize = NuvioTokens.Type.displayMd,
        lineHeight = NuvioTokens.LineHeight.displayMd,
        fontWeight = weightPref.adjust(FontWeight.Bold),
    ),
)

private val NuvioRippleConfiguration = RippleConfiguration(
    color = Color.Black,
)

@Composable
fun NuvioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appTheme: AppTheme = AppTheme.WHITE,
    amoled: Boolean = false,
    customThemeColors: CustomThemeColors = CustomThemeColors.Default,
    appearance: AppearanceSettings = AppearanceSettings.Default,
    content: @Composable () -> Unit,
) {
    val ottExperience = com.nuvio.app.core.ui.ott.NavPlayOttExperience.NAVPLAY
    val ottTokens = com.nuvio.app.core.ui.ott.OttThemeTokens.NavPlay
    val isDark = when (appearance.themeMode) {
        NavPlayThemeMode.SYSTEM -> darkTheme
        NavPlayThemeMode.LIGHT -> false
        NavPlayThemeMode.DARK, NavPlayThemeMode.AMOLED_BLACK -> true
    }
    val useAmoled = amoled || (isDark && appearance.themeMode == NavPlayThemeMode.AMOLED_BLACK)
    val dynamicScheme = if (appearance.useDynamicColor && PlatformAppearanceSupport.supportsDynamicColor) {
        PlatformAppearanceSupport.dynamicColorScheme(isDark)
    } else {
        null
    }

    val palette = remember(appTheme, customThemeColors, appearance, isDark, dynamicScheme) {
        val primary = when {
            dynamicScheme != null -> dynamicScheme.primary
            appearance.accentPreset == com.nuvio.app.core.ui.appearance.NavPlayAccentPreset.ICY_BLUE &&
                !appearance.allowAccentOverrideInOtt -> com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandBlue
            else -> appearance.resolvedPrimaryAccentColor()
        }
        val secondary = when {
            dynamicScheme != null -> dynamicScheme.secondary
            appearance.accentPreset == com.nuvio.app.core.ui.appearance.NavPlayAccentPreset.ICY_BLUE &&
                !appearance.allowAccentOverrideInOtt -> com.nuvio.app.core.ui.ott.NavPlayOttColors.BrandViolet
            else -> appearance.resolvedSecondaryAccentColor()
        }
        val customBgColor = appearance.resolvedCustomBackgroundColor()
        val bg = when {
            customBgColor != null -> customBgColor
            !isDark -> Color(0xFFF2F4FB)
            useAmoled -> Color.Black
            else -> com.nuvio.app.core.ui.ott.NavPlayOttColors.Background
        }
        val elevated = if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.BackgroundSecondary else Color(0xFFFFFFFF)
        val card = if (isDark) com.nuvio.app.core.ui.ott.NavPlayOttColors.Card else Color(0xFFEAF0FA)
        ThemeColorPalette(
            secondary = primary,
            secondaryVariant = secondary,
            accentGradient = listOf(primary, secondary),
            nativeAccentHex = appearance.customAccentHex,
            onSecondary = contentColorFor(primary),
            onSecondaryVariant = contentColorFor(secondary),
            focusRing = secondary,
            focusBackground = primary.copy(alpha = 0.22f),
            background = bg,
            backgroundElevated = elevated,
            backgroundCard = card,
        )
    }
    val colorScheme = remember(palette, isDark, useAmoled, dynamicScheme) {
        buildColorScheme(palette, isDark = isDark, amoled = useAmoled, dynamicScheme = dynamicScheme)
    }
    val paletteCustomBg = palette.background
    val hasCustomBgImage = appearance.customBackgroundImageUrl.isNotBlank()
    val customBgColorActive = appearance.resolvedCustomBackgroundColor() != null
    val tokens = remember(palette, useAmoled, colorScheme, isDark, paletteCustomBg, customBgColorActive) {
        val baseTokens = defaultNuvioThemeTokens(
            palette,
            amoled = useAmoled && !customBgColorActive,
            colorScheme = colorScheme,
        )
        val withCustomBg = if (customBgColorActive && isDark) {
            baseTokens.copy(
                colors = baseTokens.colors.copy(
                    background = paletteCustomBg,
                    nativeChrome = paletteCustomBg,
                ),
            )
        } else {
            baseTokens
        }
        if (isDark) {
            withCustomBg
        } else {
            withCustomBg.copy(
                colors = baseTokens.colors.copy(
                    background = Color(0xFFF2F4FB),
                    surface = Color(0xFFFFFFFF),
                    surfaceElevated = Color(0xFFFFFFFF),
                    surfaceCard = Color(0xFFF9FBFF),
                    surfaceSheet = Color(0xFFFCFDFE),
                    surfaceDialog = Color(0xFFFCFDFE),
                    surfacePopover = Color(0xFFF7F9FD),
                    nativeChrome = Color(0xFFF2F4FB),
                    textPrimary = Color(0xFF0B1220),
                    textSecondary = Color(0xFF334155),
                    textMuted = Color(0xFF64748B),
                    textDisabled = Color(0xFF94A3B8),
                    textInverse = Color(0xFFF8FAFC),
                    borderSubtle = Color(0xFFCBD5E1).copy(alpha = 0.55f),
                    borderDefault = Color(0xFFCBD5E1).copy(alpha = 0.85f),
                    borderStrong = Color(0xFF94A3B8),
                    overlayHover = Color.Black.copy(alpha = 0.05f),
                    overlayPressed = Color.Black.copy(alpha = 0.09f),
                    overlaySelected = Color.Black.copy(alpha = 0.12f),
                    shimmer = Color.Black.copy(alpha = 0.08f),
                    skeleton = Color.Black.copy(alpha = 0.05f),
                ),
            )
        }
    }

    val fontFamily = rememberNavPlayFontFamily(appearance.fontChoice)
    val typography = remember(fontFamily, appearance.fontWeightPreference) {
        navPlayTypography(fontFamily, appearance.fontWeightPreference)
    }
    val typeScale = remember(fontFamily, appearance.fontWeightPreference) {
        navPlayTypeTokens(fontFamily, appearance.fontWeightPreference)
    }
    val animationTokens = rememberAnimationTokens(
        if (appearance.liquidGlass.smoothAnimationsEnabled) appearance
        else appearance.copy(animationsEnabled = false),
    )
    val glassStyle = rememberNavPlayGlassStyle(appearance = appearance, isDark = isDark)

    val density = LocalDensity.current
    val scaledDensity = remember(density.density, appearance.textScale, appearance.uiDensityScale) {
        Density(
            density = density.density * appearance.uiDensityScale,
            fontScale = appearance.textScale,
        )
    }
    val glassBackdropActive = appearance.glassEnabled && !appearance.reduceTransparency
    val rootHazeState = remember(glassBackdropActive) {
        if (!isDesktopPlatform && glassBackdropActive) HazeState(initialBlurEnabled = true) else null
    }
    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalNuvioThemeTokens provides tokens,
        LocalNuvioTypeScale provides typeScale,
        LocalRippleConfiguration provides null,
        androidx.compose.foundation.text.selection.LocalTextSelectionColors provides com.nuvio.app.core.ui.glass.LiquidTextSelectionColors,
        LocalAppTheme provides appTheme,
        LocalThemePalette provides palette,
        LocalAppearanceSettings provides appearance,
        LocalAnimationTokens provides animationTokens,
        LocalGlassStyle provides glassStyle,
        LocalNavPlayHazeState provides (rootHazeState ?: LocalNavPlayHazeState.current),
        com.nuvio.app.core.ui.ott.LocalOttExperience provides ottExperience,
        com.nuvio.app.core.ui.ott.LocalOttThemeTokens provides ottTokens,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
        ) {
            if ((glassBackdropActive || hasCustomBgImage) && rootHazeState != null) {
                Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(palette.background),
                ) {
                    Box(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .hazeSource(rootHazeState),
                    ) {
                        if (!useAmoled) {
                            Box(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxSize()
                                    .background(com.nuvio.app.core.ui.ott.NavPlayOttColors.Background),
                            )
                        } else {
                            Box(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxSize()
                                    .background(Color.Black),
                            )
                        }
                        if (hasCustomBgImage) {
                            AsyncImage(
                                model = appearance.customBackgroundImageUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxSize()
                                    .background(
                                        palette.background.copy(
                                            alpha = (1f - appearance.customBackgroundImageOpacity).coerceIn(0.15f, 0.90f),
                                        ),
                                    ),
                            )
                        }
                    }
                    SkeletonAnimationProvider(content = content)
                }
            } else if (hasCustomBgImage) {
                Box(
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxSize()
                        .background(palette.background),
                ) {
                    AsyncImage(
                        model = appearance.customBackgroundImageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxSize()
                            .background(
                                palette.background.copy(
                                    alpha = (1f - appearance.customBackgroundImageOpacity).coerceIn(0.15f, 0.90f),
                                ),
                            ),
                    )
                    SkeletonAnimationProvider(content = content)
                }
            } else {
                SkeletonAnimationProvider(content = content)
            }
        }
    }
}
