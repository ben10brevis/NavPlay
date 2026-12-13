package com.nuvio.app.features.profiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Immutable
data class NavPlayAvatarPreset(
    val id: String,
    val displayName: String,
    val primaryHex: String,
    val secondaryHex: String,
    val drawableRes: DrawableResource,
    val category: String = "navplay",
) {
    val primaryColor: Color get() = parseHexColor(primaryHex)
    val secondaryColor: Color get() = parseHexColor(secondaryHex)

    fun toCatalogItem(sortOrder: Int): AvatarCatalogItem = AvatarCatalogItem(
        id = id,
        displayName = displayName,
        storagePath = "",
        category = category,
        sortOrder = sortOrder,
        isActive = true,
        bgColor = primaryHex,
    )
}

object NavPlayDefaultAvatars {
    const val ID_PREFIX = "navplay:"

    val presets: List<NavPlayAvatarPreset> = listOf(
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}simba",
            displayName = "Simba",
            primaryHex = "#D97706",
            secondaryHex = "#F59E0B",
            drawableRes = Res.drawable.avatar_simba,
            category = "Disney",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}mal",
            displayName = "Mal",
            primaryHex = "#9333EA",
            secondaryHex = "#A855F7",
            drawableRes = Res.drawable.avatar_mal,
            category = "Disney",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}olaf",
            displayName = "Olaf",
            primaryHex = "#38BDF8",
            secondaryHex = "#E0F2FE",
            drawableRes = Res.drawable.avatar_olaf,
            category = "Disney",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}jack",
            displayName = "Jack Skellington",
            primaryHex = "#475569",
            secondaryHex = "#94A3B8",
            drawableRes = Res.drawable.avatar_jack,
            category = "Disney",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}mickey",
            displayName = "Mickey Mouse",
            primaryHex = "#DC2626",
            secondaryHex = "#F59E0B",
            drawableRes = Res.drawable.avatar_mickey,
            category = "Disney",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}ironman",
            displayName = "Iron Man",
            primaryHex = "#B91C1C",
            secondaryHex = "#F59E0B",
            drawableRes = Res.drawable.avatar_ironman,
            category = "Marvel",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}hulk",
            displayName = "Hulk",
            primaryHex = "#15803D",
            secondaryHex = "#4ADE80",
            drawableRes = Res.drawable.avatar_hulk,
            category = "Marvel",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}spiderman",
            displayName = "Spider-Man",
            primaryHex = "#DC2626",
            secondaryHex = "#2563EB",
            drawableRes = Res.drawable.avatar_spiderman,
            category = "Marvel",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}blackpanther",
            displayName = "Black Panther",
            primaryHex = "#6D28D9",
            secondaryHex = "#312E81",
            drawableRes = Res.drawable.avatar_blackpanther,
            category = "Marvel",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}mandalorian",
            displayName = "Mandalorian",
            primaryHex = "#64748B",
            secondaryHex = "#94A3B8",
            drawableRes = Res.drawable.avatar_mandalorian,
            category = "Star Wars",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}darth_vader",
            displayName = "Darth Vader",
            primaryHex = "#1E293B",
            secondaryHex = "#475569",
            drawableRes = Res.drawable.avatar_darth_vader,
            category = "Star Wars",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}neytiri",
            displayName = "Neytiri",
            primaryHex = "#0284C7",
            secondaryHex = "#22D3EE",
            drawableRes = Res.drawable.avatar_neytiri,
            category = "Featured",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}kylo_ren",
            displayName = "Kylo Ren",
            primaryHex = "#334155",
            secondaryHex = "#EF4444",
            drawableRes = Res.drawable.avatar_kylo_ren,
            category = "Star Wars",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}bb8",
            displayName = "BB-8",
            primaryHex = "#EA580C",
            secondaryHex = "#FDBA74",
            drawableRes = Res.drawable.avatar_bb8,
            category = "Star Wars",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}pawan_kalyan",
            displayName = "Pawan Kalyan",
            primaryHex = "#0D9488",
            secondaryHex = "#DC2626",
            drawableRes = Res.drawable.avatar_pawan_kalyan,
            category = "Icons",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}mahesh_babu",
            displayName = "Mahesh Babu",
            primaryHex = "#334155",
            secondaryHex = "#38BDF8",
            drawableRes = Res.drawable.avatar_mahesh_babu,
            category = "Icons",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}jr_ntr",
            displayName = "Jr NTR",
            primaryHex = "#0369A1",
            secondaryHex = "#60A5FA",
            drawableRes = Res.drawable.avatar_jr_ntr,
            category = "Icons",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}ram_charan",
            displayName = "Ram Charan",
            primaryHex = "#2563EB",
            secondaryHex = "#60A5FA",
            drawableRes = Res.drawable.avatar_ram_charan,
            category = "Icons",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}prabhas",
            displayName = "Prabhas",
            primaryHex = "#1E293B",
            secondaryHex = "#64748B",
            drawableRes = Res.drawable.avatar_prabhas,
            category = "Icons",
        ),
        NavPlayAvatarPreset(
            id = "${ID_PREFIX}allu_arjun",
            displayName = "Allu Arjun",
            primaryHex = "#16A34A",
            secondaryHex = "#F59E0B",
            drawableRes = Res.drawable.avatar_allu_arjun,
            category = "Icons",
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
    Image(
        painter = painterResource(preset.drawableRes),
        contentDescription = preset.displayName,
        modifier = modifier.clip(CircleShape),
        contentScale = ContentScale.Crop,
    )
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
