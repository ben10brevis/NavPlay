package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.appearance.LocalAppearanceSettings
import com.nuvio.app.core.ui.glass.GlassMaterialMode
import com.nuvio.app.core.ui.glass.LocalNavPlayHazeState
import com.nuvio.app.core.ui.glass.TrueLiquidGlassSurface
import com.nuvio.app.core.ui.glass.liquidGlassInteractive
import com.nuvio.app.core.ui.glass.liquidTouch
import com.nuvio.app.features.details.MetaPerson
import com.nuvio.app.features.details.PersonDetail
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.tmdb.TmdbMetadataService
import dev.chrisbanes.haze.HazeState

private val ImdbGold = Color(0xFFF5C518)

@Composable
fun CastImdbQuickSheet(
    person: MetaPerson,
    hazeState: HazeState? = LocalNavPlayHazeState.current,
    onDismiss: () -> Unit,
    onOpenFullProfile: ((MetaPerson) -> Unit)? = null,
    onOpenCredit: ((MetaPreview) -> Unit)? = null,
) {
    val appearance = LocalAppearanceSettings.current
    val useGlass = appearance.glassEnabled && !appearance.reduceTransparency

    var detail by remember(person.tmdbId, person.name) { mutableStateOf<PersonDetail?>(null) }
    var isLoading by remember(person.tmdbId, person.name) { mutableStateOf(person.tmdbId != null && person.tmdbId > 0) }

    LaunchedEffect(person.tmdbId) {
        val id = person.tmdbId?.takeIf { it > 0 } ?: run {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        detail = runCatching { TmdbMetadataService.fetchPersonDetail(personId = id) }.getOrNull()
        isLoading = false
    }

    val knownForCredits = remember(detail) {
        val d = detail ?: return@remember emptyList()
        (d.movieCredits + d.tvCredits).distinctBy { "${it.type}:${it.id}" }.take(12)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .liquidTouch(onClick = onDismiss)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val cardShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .clip(cardShape)
                    .then(
                        if (!useGlass) {
                            Modifier
                                .background(Color(0xFF14161D), cardShape)
                                .border(1.dp, Color.White.copy(alpha = 0.16f), cardShape)
                        } else {
                            Modifier
                        },
                    )
                    .liquidTouch(onClick = {}),
            ) {
                if (useGlass) {
                    TrueLiquidGlassSurface(
                        modifier = Modifier.matchParentSize(),
                        shape = cardShape,
                        hazeState = hazeState,
                        tintAlpha = 0.52f,
                        glowStrength = 1.0f,
                        cornerRadius = 28.dp,
                        material = GlassMaterialMode.CLEAR,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Header row: Avatar + Name + Role + IMDb badge + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f), CircleShape)
                                .border(1.25.dp, Color.White.copy(alpha = 0.36f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            val photo = detail?.profilePhoto ?: person.photo
                            if (!photo.isNullOrBlank()) {
                                AsyncImage(
                                    model = photo,
                                    contentDescription = person.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ImdbGold)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "IMDb",
                                        color = Color(0xFF0A0A0A),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                detail?.knownFor?.let { dept ->
                                    Text(
                                        text = dept,
                                        color = Color.White.copy(alpha = 0.72f),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Text(
                                text = detail?.name ?: person.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )

                            if (!person.role.isNullOrBlank()) {
                                Text(
                                    text = "as ${person.role}",
                                    color = ImdbGold.copy(alpha = 0.92f),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                .liquidTouch(onClick = onDismiss, role = Role.Button),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    // Birth / Place metadata pills
                    val metaParts = buildList {
                        detail?.birthday?.let { add("Born $it") }
                        detail?.placeOfBirth?.let { add(it) }
                    }
                    if (metaParts.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            metaParts.forEach { part ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f), CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = part,
                                        color = Color.White.copy(alpha = 0.88f),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Full Filmography CTA
                    if (onOpenFullProfile != null && person.tmdbId != null && person.tmdbId > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassInteractive(maxOffsetDp = 3f, pressScale = 0.96f, maxTiltDegrees = 1.5f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .liquidTouch(
                                    onClick = {
                                        onDismiss()
                                        onOpenFullProfile(person)
                                    },
                                    role = Role.Button,
                                )
                                .padding(vertical = 11.dp, horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Full Filmography",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                            )
                        }
                    }

                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NuvioLoadingIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else {
                        val bio = detail?.biography?.takeIf { it.isNotBlank() }
                        if (bio != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Biography",
                                    color = Color.White.copy(alpha = 0.95f),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    text = bio,
                                    color = Color.White.copy(alpha = 0.78f),
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (knownForCredits.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Known For",
                                    color = Color.White.copy(alpha = 0.95f),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(end = 4.dp),
                                ) {
                                    items(knownForCredits, key = { "${it.type}:${it.id}" }) { credit ->
                                        Column(
                                            modifier = Modifier
                                                .width(96.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color.White.copy(alpha = 0.08f))
                                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                                .liquidTouch(
                                                    onClick = {
                                                        onDismiss()
                                                        onOpenCredit?.invoke(credit)
                                                    },
                                                )
                                                .padding(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(126.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Color.White.copy(alpha = 0.06f)),
                                            ) {
                                                if (!credit.poster.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = credit.poster,
                                                        contentDescription = credit.name,
                                                        modifier = Modifier.fillMaxSize(),
                                                        contentScale = ContentScale.Crop,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = credit.name,
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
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
