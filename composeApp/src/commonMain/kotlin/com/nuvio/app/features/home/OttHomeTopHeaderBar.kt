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
import androidx.compose.ui.graphics.Color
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
) {
    val isPrime = tokens.experience == NavPlayOttExperience.PRIME_VIDEO
    val isHotstar = tokens.experience == NavPlayOttExperience.HOTSTAR
    val categories = remember(isHotstar) {
        listOf(
            "ALL" to "Home",
            "MOVIES" to "Movies",
            "SERIES" to if (isHotstar) "TV" else "TV Shows",
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.surfaceNav.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (isPrime) "navplay" else "NAVPLAY",
            color = tokens.accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = if (isPrime) 0.4.sp else 1.1.sp,
        )

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            categories.forEach { (key, label) ->
                val selected = selectedCategory == key
                Box(
                    modifier = Modifier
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
                        .clickable { onSelectCategory(key) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = label,
                        color = if (selected) tokens.textPrimary else tokens.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}
