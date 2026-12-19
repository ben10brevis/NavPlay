package com.nuvio.app.features.profiles
import com.nuvio.app.core.ui.glass.liquidTouch

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.core.ui.ott.OttFilterChip

/**
 * JioHotstar-inspired circular avatar picker featuring a spotlight horizontal carousel
 * with a crisp white selection ring plus category filter pills and a clean grid below.
 */
@Composable
internal fun AvatarPicker(
    avatars: List<AvatarCatalogItem>,
    selectedAvatarId: String?,
    onAvatarSelected: (AvatarCatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (avatars.isEmpty()) return

    val categories = remember(avatars) {
        val cats = avatars.mapNotNull { item ->
            NavPlayDefaultAvatars.findPreset(item.id)?.category?.takeIf(String::isNotBlank)
        }.distinct()
        if (cats.size > 1) listOf("All") + cats else emptyList()
    }
    var selectedCategory by remember { mutableStateOf("All") }
    val filteredAvatars = remember(avatars, selectedCategory) {
        if (selectedCategory == "All") avatars
        else avatars.filter { item ->
            NavPlayDefaultAvatars.findPreset(item.id)?.category.equals(selectedCategory, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Spotlight horizontal circular avatar carousel matching reference Create Profile screen
        LazyRow(
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(avatars, key = { "carousel_${it.id}" }) { avatar ->
                val isSelected = avatar.id == selectedAvatarId
                val sizeDp by animateDpAsState(
                    targetValue = if (isSelected) 76.dp else 56.dp,
                    animationSpec = spring(stiffness = 400f, dampingRatio = 0.78f),
                    label = "avatarCarouselSize",
                )
                val alphaVal by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0.58f,
                    label = "avatarCarouselAlpha",
                )
                Box(
                    modifier = Modifier
                        .size(sizeDp)
                        .graphicsLayer { alpha = alphaVal }
                        .clip(CircleShape)
                        .background(avatar.bgColor?.let(::parseHexColor) ?: NavPlayOttColors.Elevated)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.16f),
                            shape = CircleShape,
                        )
                        .liquidTouch{ onAvatarSelected(avatar) },
                    contentAlignment = Alignment.Center,
                ) {
                    val builtInPreset = NavPlayDefaultAvatars.findPreset(avatar.id)
                    if (builtInPreset != null) {
                        NavPlayAvatarBadge(
                            preset = builtInPreset,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        AsyncImage(
                            model = avatarImageUrl(avatar),
                            contentDescription = avatar.displayName,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
        }

        if (categories.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    OttFilterChip(
                        label = cat,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                    )
                }
            }
        }

        val spacing = 10.dp
        val minAvatarSize = 58.dp
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = ((maxWidth + spacing) / (minAvatarSize + spacing)).toInt().coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                filteredAvatars.chunked(columns).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        row.forEach { avatar ->
                            AvatarChoiceItem(
                                avatar = avatar,
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                isSelected = avatar.id == selectedAvatarId,
                                onClick = { onAvatarSelected(avatar) },
                            )
                        }
                        repeat(columns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarChoiceItem(
    avatar: AvatarCatalogItem,
    modifier: Modifier,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                avatar.bgColor?.let(::parseHexColor)
                    ?: MaterialTheme.colorScheme.surfaceVariant,
            )
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) Color.White else NavPlayOttColors.BorderSubtle,
                shape = CircleShape,
            )
            .liquidTouch(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val builtInPreset = NavPlayDefaultAvatars.findPreset(avatar.id)
        if (builtInPreset != null) {
            NavPlayAvatarBadge(
                preset = builtInPreset,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = avatarImageUrl(avatar),
                contentDescription = avatar.displayName,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
