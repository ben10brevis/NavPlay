package com.nuvio.app.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.appearance.AppearanceSettingsRepository
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.glass.GlassCard
import com.nuvio.app.core.ui.ott.NavPlayOttExperience
import com.nuvio.app.core.ui.ott.OttThemeTokens
import com.nuvio.app.features.home.HomeRepository
import com.nuvio.app.features.home.MetaPreview

internal fun LazyListScope.themesSettingsContent(
    isTablet: Boolean,
) {
    item(key = "themes_experience_selector") {
        ThemesExperienceBody(isTablet = isTablet)
    }
}

@Composable
private fun ThemesExperienceBody(
    isTablet: Boolean,
) {
    val appearance = LocalAppearanceSettings.current
    val activeExperience = appearance.ottExperience
    val homeUiState by HomeRepository.uiState.collectAsStateWithLifecycle()
    val sampleItems = remember(homeUiState) {
        (homeUiState.heroItems + homeUiState.sections.flatMap { it.items })
            .asSequence()
            .filter { !it.poster.isNullOrBlank() }
            .distinctBy { it.id }
            .take(8)
            .toList()
    }
    var previewExperience by rememberSaveable { mutableStateOf<NavPlayOttExperience?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (isTablet) 24.dp else 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Choose Your Experience",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "One platform. Four streaming experiences.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        NavPlayOttExperience.entries.forEach { experience ->
            val isSelected = experience == activeExperience
            OttThemeOptionCard(
                experience = experience,
                isSelected = isSelected,
                sampleItems = sampleItems,
                onPreview = { previewExperience = experience },
                onApply = {
                    AppearanceSettingsRepository.update { it.copy(ottExperience = experience) }
                    NuvioToastController.show("${experience.displayName} theme applied")
                },
            )
        }
    }

    previewExperience?.let { target ->
        OttThemePreviewDialog(
            experience = target,
            isCurrentlyActive = target == activeExperience,
            sampleItems = sampleItems,
            onApply = {
                AppearanceSettingsRepository.update { it.copy(ottExperience = target) }
                NuvioToastController.show("${target.displayName} theme applied")
                previewExperience = null
            },
            onDismiss = { previewExperience = null },
        )
    }
}

@Composable
private fun OttThemeOptionCard(
    experience: NavPlayOttExperience,
    isSelected: Boolean,
    sampleItems: List<MetaPreview>,
    onPreview: () -> Unit,
    onApply: () -> Unit,
) {
    val tokens = remember(experience) { OttThemeTokens.forExperience(experience) }
    val cardShape = RoundedCornerShape(18.dp)
    val borderBrush = if (isSelected) {
        Brush.linearGradient(listOf(tokens.accent, tokens.accentSecondary))
    } else {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)))
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(if (isSelected) 1.5.dp else 0.75.dp, borderBrush, cardShape),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Miniature UI Preview Strip
            OttMiniatureUiMockup(
                tokens = tokens,
                sampleItems = sampleItems,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onPreview),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = experience.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(tokens.accent.copy(alpha = 0.20f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Active",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Active",
                                        fontSize = 11.sp,
                                        color = tokens.accent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = experience.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = experience.tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accent,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview", fontWeight = FontWeight.Medium)
                }

                Button(
                    onClick = onApply,
                    enabled = !isSelected,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accent,
                        contentColor = tokens.onAccent,
                        disabledContainerColor = tokens.accent.copy(alpha = 0.28f),
                        disabledContentColor = Color.White.copy(alpha = 0.85f),
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Applied", fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("Apply Theme", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun OttMiniatureUiMockup(
    tokens: OttThemeTokens,
    sampleItems: List<MetaPreview>,
    modifier: Modifier = Modifier,
) {
    val heroItem = sampleItems.firstOrNull()
    Box(
        modifier = modifier
            .background(tokens.background)
            .border(0.75.dp, tokens.borderSubtle, RoundedCornerShape(12.dp)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top OTT Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.surfaceNav)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (tokens.experience == NavPlayOttExperience.PRIME_VIDEO) "navplay" else "NAVPLAY",
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                    )
                    if (tokens.showTopCategoryBar) {
                        listOf("Home", "Movies", "Series").forEachIndexed { idx, label ->
                            Text(
                                text = label,
                                color = if (idx == 0) tokens.textPrimary else tokens.textMuted,
                                fontSize = 9.sp,
                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }

            // Hero + Poster Row
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Miniature Hero Card
                Box(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(tokens.cardCornerRadius))
                        .background(
                            Brush.linearGradient(
                                listOf(tokens.surfaceCard, tokens.accent.copy(alpha = 0.35f)),
                            ),
                        ),
                ) {
                    val heroImage = heroItem?.banner ?: heroItem?.landscapePoster ?: heroItem?.poster
                    if (!heroImage.isNullOrBlank()) {
                        AsyncImage(
                            model = heroImage,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, tokens.heroGradientBottom.copy(alpha = 0.88f)),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = heroItem?.name ?: "Featured Cinema",
                            color = tokens.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(tokens.buttonCornerRadius))
                                .background(
                                    if (tokens.experience == NavPlayOttExperience.NETFLIX) Color.White else tokens.accent,
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "Play",
                                color = if (tokens.experience == NavPlayOttExperience.NETFLIX) Color.Black else tokens.onAccent,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Miniature Poster Strip
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = if (tokens.preferLandscapeFeatured) "Featured" else "Trending Now",
                        color = tokens.textPrimary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        val cards = if (sampleItems.size > 1) sampleItems.drop(1).take(2) else emptyList()
                        for (i in 0 until 2) {
                            val item = cards.getOrNull(i)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(tokens.cardCornerRadius))
                                    .background(tokens.surfaceCard)
                                    .border(0.5.dp, tokens.borderSubtle, RoundedCornerShape(tokens.cardCornerRadius)),
                            ) {
                                if (!item?.poster.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item?.poster,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OttThemePreviewDialog(
    experience: NavPlayOttExperience,
    isCurrentlyActive: Boolean,
    sampleItems: List<MetaPreview>,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = remember(experience) { OttThemeTokens.forExperience(experience) }
    val hero = sampleItems.firstOrNull()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.background),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Preview Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.surfaceNav)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.textPrimary,
                            )
                        }
                        Column {
                            Text(
                                text = "Preview: ${experience.displayName}",
                                color = tokens.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Isolated preview — active theme unchanged",
                                color = tokens.textMuted,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    Button(
                        onClick = onApply,
                        enabled = !isCurrentlyActive,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.accent,
                            contentColor = tokens.onAccent,
                        ),
                    ) {
                        Text(if (isCurrentlyActive) "Active" else "Apply Theme", fontWeight = FontWeight.Bold)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // Simulated OTT Header
                    if (tokens.showTopCategoryBar) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (experience == NavPlayOttExperience.PRIME_VIDEO) "navplay" else "NAVPLAY",
                                    color = tokens.accent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                )
                                listOf("Home", "Movies", "TV Shows", "My List").forEachIndexed { i, tab ->
                                    Text(
                                        text = tab,
                                        color = if (i == 0) tokens.textPrimary else tokens.textMuted,
                                        fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }

                    // Simulated Hero Banner
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(230.dp)
                                .clip(RoundedCornerShape(tokens.cardCornerRadius))
                                .background(tokens.surfaceCard),
                        ) {
                            val heroImg = hero?.banner ?: hero?.landscapePoster ?: hero?.poster
                            if (!heroImg.isNullOrBlank()) {
                                AsyncImage(
                                    model = heroImg,
                                    contentDescription = hero?.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                tokens.heroGradientBottom.copy(alpha = 0.92f),
                                            ),
                                        ),
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = hero?.name ?: "NavPlay Featured Cinema",
                                    color = tokens.textPrimary,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = hero?.description?.take(90) ?: experience.tagline,
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {},
                                        shape = RoundedCornerShape(tokens.buttonCornerRadius),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (experience == NavPlayOttExperience.NETFLIX || experience == NavPlayOttExperience.HOTSTAR) Color.White else tokens.accent,
                                            contentColor = if (experience == NavPlayOttExperience.NETFLIX || experience == NavPlayOttExperience.HOTSTAR) Color.Black else tokens.onAccent,
                                        ),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (experience == NavPlayOttExperience.PRIME_VIDEO || experience == NavPlayOttExperience.HOTSTAR) "Play Now" else "Play",
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {},
                                        shape = RoundedCornerShape(tokens.buttonCornerRadius),
                                        border = BorderStroke(1.dp, tokens.borderSubtle),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.textPrimary),
                                    ) {
                                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("My List", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    // Simulated Content Rows
                    val rowTitles = when (experience) {
                        NavPlayOttExperience.NETFLIX -> listOf("Trending Now", "Popular on NavPlay", "Telugu Movies")
                        NavPlayOttExperience.PRIME_VIDEO -> listOf("Featured Movies", "Recommended for You", "Telugu Cinema")
                        NavPlayOttExperience.HOTSTAR -> listOf("Latest Releases", "Popular Movies", "Telugu Movies")
                        NavPlayOttExperience.LIQUID_GLASS -> listOf("Trending in Glass", "Continue Watching", "Recommended")
                        NavPlayOttExperience.NAVPLAY -> listOf("Pan-Indian Hits", "Continue Watching", "Trending Now")
                    }
                    items(rowTitles) { rowTitle ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = rowTitle,
                                color = tokens.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val list = if (sampleItems.isNotEmpty()) sampleItems else List(5) { null }
                                items(list) { item ->
                                    val isLandscape = tokens.preferLandscapeFeatured && rowTitle == rowTitles.first()
                                    Box(
                                        modifier = Modifier
                                            .width(if (isLandscape) 190.dp else 110.dp)
                                            .aspectRatio(if (isLandscape) 16f / 9f else 2f / 3f)
                                            .clip(RoundedCornerShape(tokens.cardCornerRadius))
                                            .background(tokens.surfaceCard)
                                            .border(0.75.dp, tokens.borderSubtle, RoundedCornerShape(tokens.cardCornerRadius)),
                                    ) {
                                        val img = if (isLandscape) (item?.banner ?: item?.landscapePoster ?: item?.poster) else item?.poster
                                        if (!img.isNullOrBlank()) {
                                            AsyncImage(
                                                model = img,
                                                contentDescription = item?.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
