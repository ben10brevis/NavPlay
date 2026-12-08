package com.nuvio.app.features.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

@Immutable
data class NavPlayAvatarPreset(
    val id: String,
    val displayName: String,
    val primaryHex: String,
    val secondaryHex: String,
    val icon: ImageVector,
) {
    val primaryColor: Color get() = parseHexColor(primaryHex)
    val secondaryColor: Color get() = parseHexColor(secondaryHex)

    fun toCatalogItem(sortOrder: Int): AvatarCatalogItem = AvatarCatalogItem(
        id = id,
        displayName = displayName,
        storagePath = "",
        category = "navplay",
        sortOrder = sortOrder,
        isActive = true,
        bgColor = primaryHex,
    )
}

object NavPlayDefaultAvatars {
    const val ID_PREFIX = "navplay:"

    val presets: List<NavPlayAvatarPreset> = listOf(
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}aurora",
            displayName = "Aurora",
            primaryHex = "#9D4EDD",
            secondaryHex = "#38BDF8",
            icon = Icons.Rounded.AutoAwesome,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}nova",
            displayName = "Nova",
            primaryHex = "#38BDF8",
            secondaryHex = "#6366F1",
            icon = Icons.Rounded.Bolt,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}cyber",
            displayName = "Cyber",
            primaryHex = "#6366F1",
            secondaryHex = "#00D4FF",
            icon = Icons.Rounded.Memory,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}director",
            displayName = "Director",
            primaryHex = "#F43F5E",
            secondaryHex = "#9D4EDD",
            icon = Icons.Rounded.Movie,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}cosmos",
            displayName = "Cosmos",
            primaryHex = "#0EA5E9",
            secondaryHex = "#22D3EE",
            icon = Icons.Rounded.Public,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}crimson",
            displayName = "Crimson",
            primaryHex = "#EF4444",
            secondaryHex = "#F97316",
            icon = Icons.Rounded.LocalFireDepartment,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}emerald",
            displayName = "Emerald",
            primaryHex = "#10B981",
            secondaryHex = "#14B8A6",
            icon = Icons.Rounded.Eco,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}gold",
            displayName = "Cinema Gold",
            primaryHex = "#F59E0B",
            secondaryHex = "#FBBF24",
            icon = Icons.Rounded.Star,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}nebula",
            displayName = "Nebula",
            primaryHex = "#EC4899",
            secondaryHex = "#8B5CF6",
            icon = Icons.Rounded.RocketLaunch,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}prism",
            displayName = "Prism",
            primaryHex = "#8B5CF6",
            secondaryHex = "#06B6D4",
            icon = Icons.Rounded.Diamond,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}obsidian",
            displayName = "Obsidian",
            primaryHex = "#334155",
            secondaryHex = "#6366F1",
            icon = Icons.Rounded.NightlightRound,
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}zenith",
            displayName = "Zenith",
            primaryHex = "#14B8A6",
            secondaryHex = "#3B82F6",
            icon = Icons.Rounded.Explore,
        ),
    )

    private val presetsById: Map<String, NavPlayAvatarPreset> = presets.associateBy { it.id }

    val catalog: List<AvatarCatalogItem> = presets.mapIndexed { index, preset ->
        preset.toCatalogItem(sortOrder = index)
    }

    fun isBuiltInAvatarId(avatarId: String?): Boolean =
        avatarId != null && presetsById.containsKey(avatarId)

    fun findPreset(avatarId: String?): NavPlayAvatarPreset? =
        avatarId?.let { presetsById[it] }

    fun defaultPresetForProfileIndex(profileIndex: Int): NavPlayAvatarPreset {
        val safeIndex = (profileIndex - 1).coerceAtLeast(0)
        return presets[safeIndex % presets.size]
    }
}

@Composable
fun NavPlayAvatarBadge(
    preset: NavPlayAvatarPreset,
    modifier: Modifier = Modifier,
    iconFraction: Float = 0.50f,
) {
    val primary = preset.primaryColor
    val secondary = preset.secondaryColor
    BoxWithConstraints(
        modifier = modifier
            .clip(CircleShape)
            .drawWithCache {
                val bgBrush = Brush.linearGradient(
                    colors = listOf(primary, secondary),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                )
                val sheenBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.28f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.52f,
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawRect(brush = sheenBrush)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val iconSize = (minOf(maxWidth, maxHeight) * iconFraction).coerceAtLeast(12.dp)
        Icon(
            imageVector = preset.icon,
            contentDescription = preset.displayName,
            tint = Color.White,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun ProfileAvatarContent(
    profile: NuvioProfile,
    avatars: List<AvatarCatalogItem>,
    modifier: Modifier = Modifier,
    customUrlOverride: String? = null,
    selectedAvatarIdOverride: String? = null,
) {
    val effectiveAvatarId = selectedAvatarIdOverride ?: profile.avatarId
    val customUrl = remember(customUrlOverride, profile.avatarUrl) {
        normalizedAvatarUrl(customUrlOverride ?: profile.avatarUrl)
    }
    val avatarItem = remember(effectiveAvatarId, avatars) {
        effectiveAvatarId?.let { id -> avatars.find { it.id == id } }
    }
    val remoteUrl = remember(customUrl, avatarItem) {
        customUrl ?: avatarItem?.let(::avatarImageUrl)
    }
    val builtInPreset = remember(effectiveAvatarId, profile.profileIndex) {
        NavPlayDefaultAvatars.findPreset(effectiveAvatarId)
            ?: NavPlayDefaultAvatars.defaultPresetForProfileIndex(profile.profileIndex)
    }

    if (remoteUrl != null) {
        AsyncImage(
            model = remoteUrl,
            contentDescription = avatarItem?.displayName ?: profile.name,
            modifier = modifier.fillMaxSize().clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        NavPlayAvatarBadge(
            preset = builtInPreset,
            modifier = modifier.fillMaxSize(),
        )
    }
}
