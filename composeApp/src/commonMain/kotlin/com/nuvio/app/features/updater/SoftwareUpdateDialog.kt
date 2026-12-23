package com.nuvio.app.features.updater

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.glass.GlassSurface
import kotlin.math.abs

private val DialogCardShape = RoundedCornerShape(28.dp)
private val PreviewCardShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(999.dp)
private val HairlineColor = Color.White.copy(alpha = 0.12f)
private val TextWhite96 = Color.White.copy(alpha = 0.96f)
private val TextWhite72 = Color.White.copy(alpha = 0.72f)
private val TextWhite54 = Color.White.copy(alpha = 0.54f)
private val TextWhite42 = Color.White.copy(alpha = 0.42f)

@Composable
internal fun SoftwareUpdateDialog(
    state: AppUpdaterUiState,
    update: AppUpdate,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onRemindLater: () -> Unit,
    onSkipVersion: () -> Unit,
) {
    val parsedChangelog = remember(update.notes) { UpdateChangelogParser.parse(update.notes) }
    val sizeText = remember(update.assetSizeBytes) {
        update.assetSizeBytes?.takeIf { it > 0L }?.let(::formatFileSize)
    }
    val canDismiss = !state.isDownloading && !update.isForced

    Dialog(
        onDismissRequest = { if (canDismiss) onRemindLater() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.68f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (canDismiss) onRemindLater() },
                )
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            val isWide = maxWidth >= 600.dp
            val maxCardHeight = (maxHeight * 0.84f).coerceAtLeast(300.dp)

            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.95f, animationSpec = tween(220)),
                exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150)),
            ) {
                GlassSurface(
                    shape = DialogCardShape,
                    tintColor = Color(0xFF101216),
                    tintAlpha = 0.92f,
                    useBackdropBlur = true,
                    modifier = Modifier
                        .widthIn(max = if (isWide) 520.dp else 400.dp)
                        .fillMaxWidth()
                        .heightIn(max = maxCardHeight)
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    Color.White.copy(alpha = 0.08f),
                                ),
                            ),
                            shape = DialogCardShape,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF101216).copy(alpha = 0.92f)),
                    ) {
                        // Header
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Software Update",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.2).sp,
                                ),
                                color = TextWhite96,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            val versionLabel = update.tag.removePrefix("v").ifBlank { update.title }
                            val subtitleText = buildString {
                                append("NavPlay ")
                                append(versionLabel)
                                append(" is available to download.")
                                if (sizeText != null) {
                                    append(" · ")
                                    append(sizeText)
                                }
                            }
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = TextWhite72,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

                        // Scrollable Changelog
                        ChangelogBody(
                            parsedChangelog = parsedChangelog,
                            modifier = Modifier.weight(1f, fill = false),
                        )

                        HorizontalDivider(thickness = 0.5.dp, color = HairlineColor)

                        // Bottom Action Dock
                        UpdateActionDock(
                            state = state,
                            isForced = update.isForced,
                            onDownload = onDownload,
                            onInstall = onInstall,
                            onRemindLater = onRemindLater,
                            onSkipVersion = onSkipVersion,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogBody(
    parsedChangelog: ParsedChangelog,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (parsedChangelog.photos.isNotEmpty()) {
            ReleasePhotoShowcase(
                photos = parsedChangelog.photos,
                modifier = Modifier.padding(bottom = 14.dp),
            )
        }

        parsedChangelog.nodes.forEach { node ->
            when (node) {
                is ChangelogNode.Header -> {
                    Text(
                        text = node.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = TextWhite96,
                        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp),
                    )
                }

                is ChangelogNode.FeatureBullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextWhite72,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        val annotated = buildAnnotatedString {
                            if (!node.title.isNullOrBlank()) {
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextWhite96,
                                    ),
                                ) {
                                    append(node.title)
                                    append(": ")
                                }
                            }
                            appendInlineMarkdown(
                                text = node.description,
                                defaultColor = TextWhite72,
                            )
                        }
                        Text(
                            text = annotated,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            ),
                        )
                    }
                }

                is ChangelogNode.Paragraph -> {
                    Text(
                        text = buildAnnotatedString {
                            appendInlineMarkdown(
                                text = node.text,
                                defaultColor = TextWhite72,
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        ),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(
    text: String,
    defaultColor: Color,
) {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    var lastIndex = 0
    for (match in tokenRegex.findAll(text)) {
        if (match.range.first > lastIndex) {
            withStyle(SpanStyle(color = defaultColor)) {
                append(text.substring(lastIndex, match.range.first))
            }
        }
        val token = match.value
        if (token.startsWith("**") && token.endsWith("**") && token.length > 4) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = TextWhite96)) {
                append(token.substring(2, token.length - 2))
            }
        } else if (token.startsWith("`") && token.endsWith("`") && token.length > 2) {
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    color = TextWhite96,
                    background = Color.White.copy(alpha = 0.09f),
                ),
            ) {
                append(token.substring(1, token.length - 1))
            }
        } else {
            withStyle(SpanStyle(color = defaultColor)) {
                append(token)
            }
        }
        lastIndex = match.range.last + 1
    }
    if (lastIndex < text.length) {
        withStyle(SpanStyle(color = defaultColor)) {
            append(text.substring(lastIndex))
        }
    }
}

@Composable
private fun ReleasePhotoShowcase(
    photos: List<String>,
    modifier: Modifier = Modifier,
) {
    if (photos.isEmpty()) return

    if (photos.size == 1) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(PreviewCardShape)
                .border(0.5.dp, HairlineColor, PreviewCardShape),
        ) {
            AsyncImage(
                model = photos.first(),
                contentDescription = "Release preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    } else {
        val pagerState = rememberPagerState(pageCount = { photos.size })
        val density = LocalDensity.current
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp)
                        .clip(PreviewCardShape)
                        .border(0.5.dp, HairlineColor, PreviewCardShape),
                ) {
                    AsyncImage(
                        model = photos[page],
                        contentDescription = "Release preview ${page + 1}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val gapPx = with(density) { 8.dp.toPx() }
            val dotHeightPx = with(density) { 4.dp.toPx() }
            val activeWidthPx = with(density) { 20.dp.toPx() }
            val inactiveWidthPx = with(density) { 4.dp.toPx() }
            val cornerRadius = CornerRadius(dotHeightPx / 2f, dotHeightPx / 2f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
            ) {
                val count = photos.size
                val continuousPage = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (count - 1).toFloat())
                var totalWidthPx = (count - 1) * gapPx
                val widths = FloatArray(count)
                val alphas = FloatArray(count)
                for (i in 0 until count) {
                    val sel = (1f - abs(i - continuousPage)).coerceIn(0f, 1f)
                    widths[i] = inactiveWidthPx + (activeWidthPx - inactiveWidthPx) * sel
                    alphas[i] = 0.28f + (1f - 0.28f) * sel
                    totalWidthPx += widths[i]
                }
                var startX = (size.width - totalWidthPx) / 2f
                for (i in 0 until count) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = alphas[i]),
                        topLeft = Offset(startX, 0f),
                        size = Size(widths[i], dotHeightPx),
                        cornerRadius = cornerRadius,
                    )
                    startX += widths[i] + gapPx
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateActionDock(
    state: AppUpdaterUiState,
    isForced: Boolean,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onRemindLater: () -> Unit,
    onSkipVersion: () -> Unit,
) {
    val isDownloading = state.isDownloading
    val isReadyToInstall = state.downloadedApkPath != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.03f))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isDownloading) {
            val progress = state.downloadProgress
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pctText = progress?.let { "${(it * 100).toInt().coerceIn(0, 100)}%" } ?: "..."
                Text(
                    text = "Downloading update: $pctText",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = TextWhite72,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(PillShape),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.14f),
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(PillShape),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.14f),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            )
        }

        val primaryLabel = when {
            isDownloading -> "Downloading update"
            isReadyToInstall -> "Install Update"
            state.errorMessage != null -> "Retry Download"
            else -> "Download Now"
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(PillShape)
                .background(if (isDownloading) Color.White.copy(alpha = 0.50f) else Color.White)
                .clickable(
                    enabled = !isDownloading,
                    onClick = {
                        if (isReadyToInstall) onInstall() else onDownload()
                    },
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (isDownloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color(0xFF101216),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = Color(0xFF101216),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!isForced && !isDownloading) {
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Center,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onRemindLater)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Remind Me Later",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = TextWhite72,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextWhite42,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSkipVersion)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Skip Version",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = TextWhite54,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
