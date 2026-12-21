package com.nuvio.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.LocalNuvioBottomNavigationOverlayPadding
import com.nuvio.app.core.ui.LocalNuvioNavBarScrollState
import com.nuvio.app.core.ui.NuvioNavBarScrollState
import com.nuvio.app.core.ui.NuvioClassicNavigationBar
import com.nuvio.app.core.ui.FloatingNavigationBar
import com.nuvio.app.core.ui.FloatingNavigationItem
import com.nuvio.app.core.ui.PlatformBackHandler
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayNavBarAppearance
import com.nuvio.app.core.ui.glass.LocalNavPlayHazeState
import com.nuvio.app.core.ui.rememberNuvioNavBarScrollState
import com.nuvio.app.features.profiles.NuvioProfile
import com.nuvio.app.features.profiles.ProfileSwitcherTab
import com.nuvio.app.features.settings.NavBarStyle
import com.nuvio.app.features.settings.ThemeSettingsRepository
import com.nuvio.app.isDesktopPlatform
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.compose_nav_home
import nuvio.composeapp.generated.resources.compose_nav_library
import nuvio.composeapp.generated.resources.compose_nav_live
import nuvio.composeapp.generated.resources.compose_nav_profile
import nuvio.composeapp.generated.resources.compose_nav_search
import nuvio.composeapp.generated.resources.sidebar_search
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MainTabsDestination(
    selectedTab: AppScreenTab,
    initialHomeReady: Boolean,
    rootRouteActive: Boolean,
    useTabletFloatingTabBar: Boolean,
    useNativeNavigation: Boolean,
    useNativeTabBar: Boolean,
    liquidGlassNativeTabBarSupported: Boolean,
    liquidGlassNativeTabBarEnabled: Boolean,
    requests: AppTabRequests,
    state: AppTabState,
    actions: (isTabletLayout: Boolean) -> AppTabActions,
    onBack: () -> Unit,
    onTabSelected: (AppScreenTab) -> Unit,
    onProfileSelected: (NuvioProfile) -> Unit,
    onAddProfileRequested: () -> Unit,
) {
    PlatformBackHandler(enabled = rootRouteActive, onBack = onBack)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTabletLayout = useTabletFloatingTabBar || maxWidth >= 768.dp
        val tabActions = remember(actions, isTabletLayout) { actions(isTabletLayout) }
        val useNativeBottomTabs = if (useNativeNavigation) {
            useNativeTabBar
        } else {
            liquidGlassNativeTabBarSupported && liquidGlassNativeTabBarEnabled && initialHomeReady
        }
        val tabsRouteActive = rootRouteActive
        val navBarScrollState = rememberNuvioNavBarScrollState()
        androidx.compose.runtime.LaunchedEffect(selectedTab) {
            navBarScrollState.expand()
        }
        val navBarHazeState = rememberHazeState()
        val appearance = LocalAppearanceSettings.current
        val navBarStyleSetting by remember { ThemeSettingsRepository.navBarStyle }.collectAsStateWithLifecycle()
        val navBarGlowEnabled by ThemeSettingsRepository.navBarGlowEnabled.collectAsStateWithLifecycle()
        val effectiveNavBarStyle = when {
            appearance.navBarAppearance == NavPlayNavBarAppearance.CLASSIC_DOCK -> NavBarStyle.CLASSIC
            appearance.navBarAppearance == NavPlayNavBarAppearance.COMPACT_PILL || !appearance.showNavBarLabels -> NavBarStyle.COMPACT
            appearance.navBarAppearance == NavPlayNavBarAppearance.LIQUID_GLASS -> NavBarStyle.LIQUID
            else -> navBarStyleSetting
        }
        val density = LocalDensity.current
        val hideBottomNavForSearchIme = selectedTab == AppScreenTab.Search &&
            WindowInsets.ime.getBottom(density) > 0
        val homeLabel = stringResource(Res.string.compose_nav_home)
        val searchLabel = stringResource(Res.string.compose_nav_search)
        val libraryLabel = stringResource(Res.string.compose_nav_library)
        val liveLabel = stringResource(Res.string.compose_nav_live)
        val profileLabel = "My Space"
        val isNavTuneMode by com.nuvio.app.features.navtune.NavTuneModeController.isNavTuneMode.collectAsStateWithLifecycle()
        val navTuneTab by com.nuvio.app.features.navtune.NavTuneModeController.activeTab.collectAsStateWithLifecycle()
        val floatingNavigationItems = if (isNavTuneMode && selectedTab == AppScreenTab.Home) {
            listOf(
                FloatingNavigationItem(
                    selected = navTuneTab == com.nuvio.app.features.navtune.NavTuneNavTab.HOME,
                    onClick = { com.nuvio.app.features.navtune.NavTuneModeController.selectTab(com.nuvio.app.features.navtune.NavTuneNavTab.HOME) },
                    icon = Icons.Filled.Home,
                    label = homeLabel,
                ),
                FloatingNavigationItem(
                    selected = navTuneTab == com.nuvio.app.features.navtune.NavTuneNavTab.SEARCH,
                    onClick = { com.nuvio.app.features.navtune.NavTuneModeController.selectTab(com.nuvio.app.features.navtune.NavTuneNavTab.SEARCH) },
                    drawable = Res.drawable.sidebar_search,
                    label = searchLabel,
                ),
                FloatingNavigationItem(
                    selected = navTuneTab == com.nuvio.app.features.navtune.NavTuneNavTab.LIBRARY,
                    onClick = { com.nuvio.app.features.navtune.NavTuneModeController.selectTab(com.nuvio.app.features.navtune.NavTuneNavTab.LIBRARY) },
                    icon = Icons.Rounded.LibraryMusic,
                    label = libraryLabel,
                ),
                FloatingNavigationItem(
                    selected = navTuneTab == com.nuvio.app.features.navtune.NavTuneNavTab.DOWNLOADS,
                    onClick = { com.nuvio.app.features.navtune.NavTuneModeController.selectTab(com.nuvio.app.features.navtune.NavTuneNavTab.DOWNLOADS) },
                    icon = Icons.Rounded.Download,
                    label = "Downloads",
                ),
                FloatingNavigationItem(
                    selected = navTuneTab == com.nuvio.app.features.navtune.NavTuneNavTab.SETTINGS,
                    onClick = { com.nuvio.app.features.navtune.NavTuneModeController.selectTab(com.nuvio.app.features.navtune.NavTuneNavTab.SETTINGS) },
                    icon = Icons.Rounded.Settings,
                    label = "Settings",
                ),
            )
        } else {
            buildList {
                add(
                    FloatingNavigationItem(
                        selected = selectedTab == AppScreenTab.Home,
                        onClick = { onTabSelected(AppScreenTab.Home) },
                        icon = Icons.Filled.Home,
                        label = homeLabel,
                    ),
                )
                if (appearance.navBarShowSearchTab) {
                    add(
                        FloatingNavigationItem(
                            selected = selectedTab == AppScreenTab.Search,
                            onClick = { onTabSelected(AppScreenTab.Search) },
                            drawable = Res.drawable.sidebar_search,
                            label = searchLabel,
                        ),
                    )
                }
                if (!isDesktopPlatform && appearance.navBarShowLiveTab) {
                    add(
                        FloatingNavigationItem(
                            selected = selectedTab == AppScreenTab.Live,
                            onClick = { onTabSelected(AppScreenTab.Live) },
                            icon = Icons.Rounded.LiveTv,
                            label = liveLabel,
                        ),
                    )
                }
                if (appearance.navBarShowDownloadsTab) {
                    add(
                        FloatingNavigationItem(
                            selected = selectedTab == AppScreenTab.Downloads,
                            onClick = { onTabSelected(AppScreenTab.Downloads) },
                            icon = Icons.Rounded.Download,
                            label = "Downloads",
                        ),
                    )
                }
                add(
                    FloatingNavigationItem(
                        selected = selectedTab == AppScreenTab.Settings,
                        onClick = { onTabSelected(AppScreenTab.Settings) },
                        label = profileLabel,
                        content = { onClick ->
                            ProfileSwitcherTab(
                                selected = selectedTab == AppScreenTab.Settings,
                                onClick = onClick,
                                onProfileSelected = onProfileSelected,
                                onAddProfileRequested = onAddProfileRequested,
                                hazeState = navBarHazeState,
                                popupBelowAnchor = isTabletLayout,
                            )
                        },
                    ),
                )
            }
        }

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (initialHomeReady) 1f else 0f),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                // Keep Scaffold bottomBar empty so content draws behind the curved translucent bottom nav
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalNuvioBottomNavigationOverlayPadding provides if (useNativeBottomTabs) 49.dp else if (!isTabletLayout) 86.dp else 0.dp,
                    LocalNuvioNavBarScrollState provides navBarScrollState,
                    LocalNavPlayHazeState provides null,
                ) {
                    AppTabHost(
                        selectedTab = selectedTab,
                        requests = requests,
                        state = state,
                        actions = tabActions,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (isTabletLayout || effectiveNavBarStyle != NavBarStyle.CLASSIC) Modifier.hazeSource(state = navBarHazeState) else Modifier)
                            .then(
                                if (effectiveNavBarStyle == NavBarStyle.LIQUID || effectiveNavBarStyle == NavBarStyle.ADAPTIVE) {
                                    Modifier.nestedScroll(navBarScrollState.nestedScrollConnection)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(innerPadding),
                    )
                }

                if (isTabletLayout && !useNativeBottomTabs) {
                    val tabletNavBarScrollState = remember { NuvioNavBarScrollState().apply { collapse() } }
                    FloatingNavigationBar(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .widthIn(max = 520.dp),
                        scrollState = tabletNavBarScrollState,
                        hazeState = navBarHazeState,
                        contentPadding = PaddingValues(
                            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp,
                            bottom = 8.dp,
                        ),
                        compactSize = true,
                        items = floatingNavigationItems,
                        glowEnabled = navBarGlowEnabled,
                    )
                }

                if (!isTabletLayout && !useNativeBottomTabs) {
                    val navBarTop = appearance.navBarPosition == com.nuvio.app.core.ui.appearance.NavPlayNavBarPosition.TOP
                    if (!navBarTop && !hideBottomNavForSearchIme) {
                        com.nuvio.app.features.navtune.NavTuneMiniPlayer(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 88.dp,
                                ),
                        )
                    }
                    AnimatedVisibility(
                        visible = navBarTop || !hideBottomNavForSearchIme,
                        modifier = Modifier
                            .align(if (navBarTop) Alignment.TopCenter else Alignment.BottomCenter)
                            .then(if (navBarTop) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier),
                        enter = fadeIn(tween(180)) + slideInVertically(
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = 0.85f,
                            ),
                            initialOffsetY = { it / 2 },
                        ),
                        exit = fadeOut(tween(140)) + slideOutVertically(
                            animationSpec = tween(160),
                            targetOffsetY = { it / 2 },
                        ),
                    ) {
                        if (navBarTop) {
                            FloatingNavigationBar(
                                scrollState = navBarScrollState,
                                hazeState = navBarHazeState,
                                contentPadding = PaddingValues(top = 8.dp),
                                items = floatingNavigationItems,
                                glowEnabled = navBarGlowEnabled,
                            )
                        } else {
                            FloatingNavigationBar(
                                scrollState = navBarScrollState,
                                hazeState = navBarHazeState,
                                contentPadding = PaddingValues(
                                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 10.dp,
                                    top = 4.dp,
                                ),
                                compactSize = effectiveNavBarStyle == NavBarStyle.COMPACT || !appearance.showNavBarLabels,
                                items = floatingNavigationItems,
                                glowEnabled = appearance.liquidGlass.activeLensGlow > 0.01f && navBarGlowEnabled,
                            )
                        }
                    }
                }

                com.nuvio.app.features.navtune.NavTuneFullPlayerOverlay()
            }
        }
    }
}
