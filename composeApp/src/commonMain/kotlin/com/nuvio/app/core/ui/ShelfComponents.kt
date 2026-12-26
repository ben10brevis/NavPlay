package com.nuvio.app.core.ui
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.appearance.NavPlayPosterRatio
import com.nuvio.app.core.ui.appearance.NavPlayPosterSize
import com.nuvio.app.core.ui.appearance.NavPlayRowDensity
import com.nuvio.app.core.ui.glass.LocalGlassStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlin.math.abs
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.home_view_all
import nuvio.composeapp.generated.resources.poster_logo_content_description
import org.jetbrains.compose.resources.stringResource

enum class NuvioPosterShape {
    Poster,
    Square,
    Landscape,
}

enum class NuvioViewAllPillSize {
    Default,
    Compact,
}

@Composable
fun <T> NuvioShelfSection(
    title: String,
    entries: List<T>,
    modifier: Modifier = Modifier,
    headerHorizontalPadding: Dp = 0.dp,
    rowContentPadding: PaddingValues = PaddingValues(0.dp),
    rowModifier: Modifier = Modifier,
    itemSpacing: Dp = 10.dp,
    onViewAllClick: (() -> Unit)? = null,
    viewAllPillSize: NuvioViewAllPillSize = NuvioViewAllPillSize.Default,
    key: ((T) -> Any)? = null,
    animatePlacement: Boolean = false,
    state: LazyListState = rememberLazyListState(),
    itemContent: @Composable (T) -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val appearance = LocalAppearanceSettings.current
    val densityAdjust = when (appearance.homeRowDensity) {
        NavPlayRowDensity.COMPACT -> (-4).dp
        NavPlayRowDensity.STANDARD -> 0.dp
        NavPlayRowDensity.SPACIOUS -> 4.dp
    }
    ScreenActivityEffect(state) { active ->
        if (!active) state.stopScroll()
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy((tokens.spacing.controlGap + NuvioTokens.Space.s2 + densityAdjust).coerceAtLeast(4.dp)),
    ) {
        if (title.isNotBlank()) {
            NuvioShelfSectionHeader(
                title = title,
                modifier = Modifier.padding(horizontal = headerHorizontalPadding),
                onViewAllClick = onViewAllClick,
                viewAllPillSize = viewAllPillSize,
            )
        }
        LazyRow(
            modifier = rowModifier.nuvioHorizontalScrollBleed(LocalVerticalBarPadding.current),
            state = state,
            contentPadding = rowContentPadding.withVerticalBar(),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            val useItemAnimation = animatePlacement || (appearance.homePosterTransitionsEnabled && appearance.animationsEnabled)
            val use3dDepth = appearance.home3dScrollDepthEnabled && appearance.animationsEnabled && appearance.home3dScrollIntensity > 0.01f
            val depthIntensity = appearance.home3dScrollIntensity.coerceIn(0f, 1.5f)
            fun Modifier.shelf3dDepth(itemIndex: Int): Modifier = if (!use3dDepth) {
                this
            } else {
                this.graphicsLayer {
                    val info = state.layoutInfo
                    val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == itemIndex }
                    if (itemInfo != null && info.viewportSize.width > 0) {
                        val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) * 0.5f
                        val itemCenter = itemInfo.offset + itemInfo.size * 0.5f
                        val normX = ((itemCenter - viewportCenter) / (info.viewportSize.width * 0.58f)).coerceIn(-1f, 1f)
                        rotationY = -normX * 18f * depthIntensity
                        val s = 1f - abs(normX) * 0.10f * depthIntensity
                        scaleX = s
                        scaleY = s
                        translationY = abs(normX) * 6.dp.toPx() * depthIntensity
                        cameraDistance = 10f * density
                    }
                }
            }
            if (key != null) {
                itemsIndexed(
                    items = entries.withDuplicateSafeLazyKeys(key),
                    key = { _, entry -> entry.lazyKey },
                ) { index, keyedEntry ->
                    val depthMod = Modifier.shelf3dDepth(index)
                    if (useItemAnimation) {
                        Box(
                            modifier = depthMod.animateItem(
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(180),
                                placementSpec = spring(stiffness = 340f, dampingRatio = 0.82f),
                            ),
                        ) {
                            itemContent(keyedEntry.value)
                        }
                    } else if (use3dDepth) {
                        Box(modifier = depthMod) {
                            itemContent(keyedEntry.value)
                        }
                    } else {
                        itemContent(keyedEntry.value)
                    }
                }
            } else {
                itemsIndexed(
                    items = entries.withDuplicateSafeLazyKeys { it.toString() },
                    key = { _, entry -> entry.lazyKey },
                ) { index, keyedEntry ->
                    val depthMod = Modifier.shelf3dDepth(index)
                    if (useItemAnimation) {
                        Box(
                            modifier = depthMod.animateItem(
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(180),
                                placementSpec = spring(stiffness = 340f, dampingRatio = 0.82f),
                            ),
                        ) {
                            itemContent(keyedEntry.value)
                        }
                    } else if (use3dDepth) {
                        Box(modifier = depthMod) {
                            itemContent(keyedEntry.value)
                        }
                    } else {
                        itemContent(keyedEntry.value)
                    }
                }
            }
        }
    }
}

@Composable
fun NuvioPosterCard(
    title: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
    fallbackImageUrl: String? = null,
    shape: NuvioPosterShape = NuvioPosterShape.Poster,
    detailLine: String? = null,
    showTitleBelow: Boolean = true,
    bottomLeftLogoUrl: String? = null,
    bottomLeftText: String? = null,
    imageContentScale: ContentScale = ContentScale.Crop,
    titleMaxLines: Int = 1,
    isWatched: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    topLeftBadge: String? = null,
    topRightBadge: String? = null,
    bottomSubtitle: String? = null,
    bottomOverlayTitle: String? = null,
) {
    val posterCardStyle = rememberPosterCardStyleUiState()
    val appearance = LocalAppearanceSettings.current
    val glassStyle = LocalGlassStyle.current
    val tokens = MaterialTheme.nuvio
    val scaledBaseWidthDp = when (appearance.posterSize) {
        NavPlayPosterSize.SMALL -> (posterCardStyle.widthDp * 0.85f).toInt().coerceAtLeast(88)
        NavPlayPosterSize.MEDIUM -> posterCardStyle.widthDp
        NavPlayPosterSize.LARGE -> (posterCardStyle.widthDp * 1.18f).toInt()
    }
    val cardWidth = shape.cardWidth(basePosterWidthDp = scaledBaseWidthDp)
    val effectiveRadiusDp = if (appearance.cardRadiusDp != 14) {
        appearance.cardRadiusDp
    } else {
        posterCardStyle.cornerRadiusDp
    }
    val cardShape = RoundedCornerShape(effectiveRadiusDp.dp)
    val effectiveAspectRatio = if (shape == NuvioPosterShape.Poster) {
        when (appearance.posterRatio) {
            NavPlayPosterRatio.RATIO_2_3 -> shape.aspectRatio
            NavPlayPosterRatio.RATIO_16_9 -> PosterLandscapeAspectRatio
            NavPlayPosterRatio.SQUARE -> 1f
        }
    } else {
        shape.aspectRatio
    }
    val catalogLogoOverlaySize = catalogLogoOverlaySize(
        basePosterWidthDp = scaledBaseWidthDp,
        shape = shape,
    )
    val shouldShowTitleBelow = showTitleBelow && !posterCardStyle.hideLabelsEnabled && appearance.showTitles

    val depthActive = appearance.posterDepthEffectEnabled
    val depthStrength = appearance.posterDepthStrength.coerceIn(0f, 1f)
    Column(
        modifier = modifier.width(cardWidth),
        verticalArrangement = Arrangement.spacedBy(NuvioTokens.Space.s6),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(effectiveAspectRatio)
                .then(
                    if (depthActive) {
                        Modifier.graphicsLayer {
                            shadowElevation = 14f + 24f * depthStrength
                            this.shape = cardShape
                            clip = false
                        }
                    } else {
                        Modifier
                    },
                )
                .clip(cardShape)
                .background(tokens.colors.surface)
                .then(
                    if (depthActive) {
                        Modifier.border(
                            BorderStroke(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.14f + 0.22f * depthStrength),
                                        Color.White.copy(alpha = 0.03f),
                                        Color.Black.copy(alpha = 0.25f * depthStrength),
                                    ),
                                ),
                            ),
                            cardShape,
                        )
                    } else if (glassStyle.enabled && !glassStyle.reduceTransparency) {
                        Modifier.border(BorderStroke(0.75.dp, glassStyle.borderGradient), cardShape)
                    } else {
                        Modifier
                    },
                )
                .nuvioCardDepth(
                    shape = cardShape,
                    surface = NuvioCardDepthSurface.Posters,
                )
                .posterCardClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    zoomImageUrl = imageUrl,
                    zoomCornerRadius = effectiveRadiusDp.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (imageUrl != null) {
                val platformContext = coil3.compose.LocalPlatformContext.current
                val fallback = fallbackImageUrl?.takeIf { it.isNotBlank() && it != imageUrl }
                val imageModel = remember(imageUrl, fallback, platformContext) {
                    if (fallback != null) {
                        coil3.request.ImageRequest.Builder(platformContext)
                            .data(imageUrl)
                            .size(420, 630)
                            .precision(coil3.size.Precision.INEXACT)
                            .memoryCacheKeyExtras(
                                mapOf(com.nuvio.app.core.poster.CustomPosterFallbackInterceptor.FALLBACK_URL_KEY to fallback)
                            )
                            .build()
                    } else {
                        coil3.request.ImageRequest.Builder(platformContext)
                            .data(imageUrl)
                            .size(420, 630)
                            .precision(coil3.size.Precision.INEXACT)
                            .build()
                    }
                }
                AsyncImage(
                    model = imageModel,
                    contentDescription = title,
                    modifier = Modifier.matchParentSize(),
                    contentScale = imageContentScale,
                )
            } else {
                Text(
                    text = title,
                    modifier = Modifier.padding(horizontal = NuvioTokens.Space.s14),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!topLeftBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x9E0A0C14))
                        .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = topLeftBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
            if (!topRightBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x9E0A0C14))
                        .border(0.75.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = topRightBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }

            if (!bottomOverlayTitle.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val gradient = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.52f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.88f),
                                ),
                            )
                            onDrawBehind { drawRect(gradient) }
                        },
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (!bottomSubtitle.isNullOrBlank()) {
                        Text(
                            text = bottomSubtitle,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = bottomOverlayTitle,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (!bottomLeftLogoUrl.isNullOrBlank() || !bottomLeftText.isNullOrBlank()) {
                // Gradient scrim for readability — matching NuvioTV Modern Home style
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val gradient = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.58f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.75f)
                                )
                            )
                            onDrawBehind { drawRect(gradient) }
                        }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = NuvioTokens.Space.s10, vertical = NuvioTokens.Space.s10),
                ) {
                    if (!bottomLeftLogoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = bottomLeftLogoUrl,
                            contentDescription = stringResource(Res.string.poster_logo_content_description, title),
                            modifier = Modifier
                                .width(catalogLogoOverlaySize.width)
                                .height(catalogLogoOverlaySize.height),
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                        )
                    } else {
                        Text(
                            text = bottomLeftText.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = catalogLogoOverlaySize.textMaxWidth),
                        )
                    }
                }
            }

            NuvioPosterWatchedOverlay(isWatched = isWatched)
        }
        if (shouldShowTitleBelow) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textPrimary,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Clip,
            )
            if (!detailLine.isNullOrBlank()) {
                Text(
                    text = detailLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Box(modifier = Modifier.height(NuvioTokens.Space.none))
            }
        } else {
            Box(modifier = Modifier.height(NuvioTokens.Space.none))
        }
    }
}

@Composable
private fun NuvioShelfSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onViewAllClick: (() -> Unit)? = null,
    viewAllPillSize: NuvioViewAllPillSize = NuvioViewAllPillSize.Default,
) {
    val tokens = MaterialTheme.nuvio
    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.controlGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val viewAllPlaceholderModifier = if (onViewAllClick == null) {
                Modifier
                    .alpha(0f)
                    .clearAndSetSemantics { }
            } else {
                Modifier
            }
            NuvioViewAllPill(
                onClick = onViewAllClick,
                size = viewAllPillSize,
                modifier = viewAllPlaceholderModifier,
            )
        }
    }
}

@Composable
private fun NuvioViewAllPill(
    onClick: (() -> Unit)?,
    size: NuvioViewAllPillSize,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val glassStyle = LocalGlassStyle.current
    val actionSize = if (size == NuvioViewAllPillSize.Compact) NuvioTokens.Space.s32 else NuvioTokens.Space.s40
    val iconSize = if (size == NuvioViewAllPillSize.Compact) NuvioTokens.Icon.sm else tokens.icons.md
    val viewAllText = stringResource(Res.string.home_view_all)
    val pillShape = RoundedCornerShape(NuvioTokens.Radius.xl)

    Box(
        modifier = modifier
            .size(actionSize)
            .clip(pillShape)
            .background(
                color = if (glassStyle.enabled) {
                    glassStyle.backgroundTint.copy(alpha = glassStyle.tintOpacity)
                } else {
                    tokens.colors.surface
                },
                shape = pillShape,
            )
            .then(
                if (glassStyle.enabled) {
                    Modifier.border(BorderStroke(0.75.dp, glassStyle.borderGradient), pillShape)
                } else {
                    Modifier
                },
            )
            .then(if (onClick != null) Modifier.liquidTouch(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = viewAllText,
            tint = tokens.colors.textMuted,
            modifier = Modifier.size(iconSize),
        )
    }
}

private val NuvioPosterShape.aspectRatio: Float
    get() = when (this) {
        NuvioPosterShape.Poster -> 0.675f
        NuvioPosterShape.Square -> 1f
        NuvioPosterShape.Landscape -> PosterLandscapeAspectRatio
    }

private data class CatalogLogoOverlaySize(
    val width: Dp,
    val height: Dp,
    val textMaxWidth: Dp,
)

private fun catalogLogoOverlaySize(
    basePosterWidthDp: Int,
    shape: NuvioPosterShape,
): CatalogLogoOverlaySize =
    if (shape == NuvioPosterShape.Landscape) {
        when {
            basePosterWidthDp <= 108 -> CatalogLogoOverlaySize(width = 92.dp, height = 24.dp, textMaxWidth = 120.dp)
            basePosterWidthDp <= 120 -> CatalogLogoOverlaySize(width = 104.dp, height = 28.dp, textMaxWidth = 132.dp)
            basePosterWidthDp <= 132 -> CatalogLogoOverlaySize(width = 116.dp, height = 30.dp, textMaxWidth = 144.dp)
            else -> CatalogLogoOverlaySize(width = 128.dp, height = 34.dp, textMaxWidth = 156.dp)
        }
    } else {
        when {
            basePosterWidthDp <= 108 -> CatalogLogoOverlaySize(width = 72.dp, height = 18.dp, textMaxWidth = 92.dp)
            basePosterWidthDp <= 120 -> CatalogLogoOverlaySize(width = 80.dp, height = 20.dp, textMaxWidth = 104.dp)
            basePosterWidthDp <= 132 -> CatalogLogoOverlaySize(width = 88.dp, height = 22.dp, textMaxWidth = 112.dp)
            else -> CatalogLogoOverlaySize(width = 96.dp, height = 24.dp, textMaxWidth = 124.dp)
        }
    }

private fun NuvioPosterShape.cardWidth(basePosterWidthDp: Int): Dp =
    when (this) {
        NuvioPosterShape.Poster -> basePosterWidthDp.dp
        NuvioPosterShape.Square -> basePosterWidthDp.dp
        NuvioPosterShape.Landscape -> landscapePosterWidth(basePosterWidthDp)
    }
