package com.nuvio.app.features.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.ott.NavPlayOttExperience
import com.nuvio.app.core.ui.ott.OttThemeTokens

@Composable
internal fun OttHomeTopHeaderBar(
    tokens: OttThemeTokens,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    floatingOverHero: Boolean = false,
    scrolled: Boolean = false,
) {
    val isPrime = tokens.experience == NavPlayOttExperience.PRIME_VIDEO
    val isHotstar = tokens.experience == NavPlayOttExperience.HOTSTAR
    val isLiquidGlass = tokens.experience == NavPlayOttExperience.LIQUID_GLASS
    val categories = remember(isHotstar) {
        listOf(
            "ALL" to "Home",
            "MOVIES" to "Movies",
            "SERIES" to "TV Shows",
        )
    }
    val barModifier = if (floatingOverHero) {
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = if (scrolled) {
                        listOf(
                            tokens.surfaceNav.copy(alpha = 0.88f),
                            tokens.surfaceNav.copy(alpha = 0.68f),
                            Color.Transparent,
                        )
                    } else {
                        listOf(
                            Color.Black.copy(alpha = 0.48f),
                            Color.Black.copy(alpha = 0.20f),
                            Color.Transparent,
                        )
                    },
                ),
            )
    } else {
        Modifier
            .fillMaxWidth()
            .background(tokens.surfaceNav.copy(alpha = when {
                isLiquidGlass -> 0.52f
                isHotstar -> 0.96f
                else -> 0.92f
            }))
    }

    Row(
        modifier = barModifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = when (tokens.experience) {
                NavPlayOttExperience.NETFLIX -> "NETFLIX"
                NavPlayOttExperience.PRIME_VIDEO -> "prime video"
                NavPlayOttExperience.HOTSTAR -> "JioHotstar"
                NavPlayOttExperience.NAVPLAY, NavPlayOttExperience.LIQUID_GLASS -> "NAVPLAY"
            },
            style = if (isHotstar || isLiquidGlass) {
                TextStyle(
                    brush = Brush.horizontalGradient(
                        if (isLiquidGlass) {
                            listOf(Color(0xFF60A5FA), Color(0xFF38BDF8), Color(0xFFA78BFA))
                        } else {
                            listOf(Color(0xFF1492FF), Color(0xFF0860C4), Color(0xFFEB0066))
                        },
                    ),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp,
                )
            } else {
                TextStyle(
                    color = tokens.accent,
                    fontSize = if (isPrime) 17.sp else 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = if (isPrime) 0.4.sp else 1.1.sp,
                )
            },
        )

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            categories.forEach { (key, label) ->
                val selected = selectedCategory == key
                val pillModifier = if (isHotstar) {
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .then(
                            if (selected) {
                                Modifier.background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF1492FF), Color(0xFF0860C4)),
                                    ),
                                )
                            } else {
                                Modifier.background(Color(0xFF1F2028))
                            },
                        )
                } else {
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (selected) tokens.accent.copy(alpha = 0.22f)
                            else Color.Transparent,
                        )
                        .border(
                            width = if (selected) 1.dp else 0.5.dp,
                            color = if (selected) tokens.accent else tokens.borderSubtle,
                            shape = RoundedCornerShape(999.dp),
                        )
                }
                Box(
                    modifier = pillModifier
                        .weight(1f)
                        .clickable { onSelectCategory(key) }
                        .padding(horizontal = 5.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val overDarkBackdrop = floatingOverHero && !scrolled
                    Text(
                        text = label,
                        maxLines = 1,
                        color = when {
                            overDarkBackdrop && selected -> Color.White
                            overDarkBackdrop -> Color.White.copy(alpha = 0.82f)
                            selected -> tokens.textPrimary
                            else -> tokens.textSecondary
                        },
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
internal fun HotstarCategoryBanner(
    selectedCategory: String,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    tokens: OttThemeTokens,
) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = if (selectedCategory == "MOVIES") "Movies" else "TV Shows",
            style = androidx.compose.material3.MaterialTheme.typography.headlineLarge,
            color = tokens.textPrimary,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = if (selectedCategory == "MOVIES") {
                "Thousands of movies. Unlimited entertainment."
            } else {
                "Binge-worthy series from around the world."
            },
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = tokens.textMuted,
        )
    }
}
