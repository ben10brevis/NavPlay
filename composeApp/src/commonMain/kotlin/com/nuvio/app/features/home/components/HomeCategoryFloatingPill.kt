package com.nuvio.app.features.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.ott.NavPlayOttColors

enum class HomeQuickFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SERIES("Series"),
}

/**
 * JioHotstar-inspired floating category switcher pill sitting cleanly above the curved bottom nav bar.
 */
@Composable
internal fun HomeCategoryFloatingPill(
    activeFilter: HomeQuickFilter,
    showLiveShortcut: Boolean,
    onFilterSelected: (HomeQuickFilter) -> Unit,
    onLiveClick: () -> Unit,
    onOpenBrowseSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillBgBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xE8161A2C),
                Color(0xE81F1A36),
                Color(0xE8151C2E),
            ),
        )
    }
    val rimBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.16f),
                NavPlayOttColors.BrandBlue.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.16f),
            ),
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimatedContent(
            targetState = activeFilter,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "homeFloatingFilterPill",
        ) { filter ->
            if (filter == HomeQuickFilter.ALL) {
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(pillBgBrush)
                        .border(BorderStroke(0.9.dp, rimBrush), CircleShape)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillSegmentLabel(
                        text = "Movies",
                        onClick = { onFilterSelected(HomeQuickFilter.MOVIES) },
                    )
                    PillDivider()
                    PillSegmentLabel(
                        text = "Series",
                        onClick = { onFilterSelected(HomeQuickFilter.SERIES) },
                    )
                    if (showLiveShortcut) {
                        PillDivider()
                        PillSegmentLabel(
                            text = "Live",
                            onClick = onLiveClick,
                        )
                    }
                    PillDivider()
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = onOpenBrowseSheet,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Browse categories",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(pillBgBrush)
                            .border(BorderStroke(1.dp, NavPlayOttColors.BrandCyan.copy(alpha = 0.65f)), CircleShape)
                            .clickable(onClick = onOpenBrowseSheet)
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = filter.label,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(pillBgBrush)
                            .border(BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f)), CircleShape)
                            .clickable(
                                role = Role.Button,
                                onClick = { onFilterSelected(HomeQuickFilter.ALL) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear filter",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Detached circular Browse/Explore shortcut matching the right orb in the reference recording
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xE8172548),
                            Color(0xE82A1E4D),
                        ),
                    ),
                )
                .border(BorderStroke(0.9.dp, rimBrush), CircleShape)
                .clickable(
                    role = Role.Button,
                    onClick = onOpenBrowseSheet,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Explore,
                contentDescription = "Browse hub",
                tint = NavPlayOttColors.BrandCyan,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun PillSegmentLabel(
    text: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1,
        )
    }
}

@Composable
private fun PillDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(14.dp)
            .background(Color.White.copy(alpha = 0.16f)),
    )
}
