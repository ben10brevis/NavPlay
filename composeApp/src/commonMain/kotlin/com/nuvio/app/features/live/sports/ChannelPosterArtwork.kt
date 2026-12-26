package com.nuvio.app.features.live.sports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TV_LOGOS_INDIA_BASE =
    "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/india/"

/**
 * Resolves a real online channel logo PNG URL corresponding to the channel's name/ID
 * when the remote feed does not supply one.
 */
internal fun resolveOnlineChannelLogoUrl(channelId: String, channelName: String): String? {
    val lower = channelName.lowercase()
    val idUpper = channelId.uppercase()
    val isHd = lower.contains("hd") || idUpper.endsWith("HD")

    val filename = when {
        lower.contains("sony") -> when {
            lower.contains("1") || idUpper == "STEN1" ->
                if (isHd) "sony-ten-1-hd-in.png" else "sony-ten-1-in.png"
            lower.contains("2") || idUpper == "STEN2" ->
                if (isHd) "sony-ten-2-hd-in.png" else "sony-ten-2-in.png"
            lower.contains("3") || idUpper == "STEN3" ->
                if (isHd) "sony-ten-3-hd-in.png" else "sony-ten-3-in.png"
            lower.contains("4") || idUpper.startsWith("STEN") && (idUpper.endsWith("T") || idUpper.endsWith("TU") || idUpper.endsWith("K")) ->
                if (isHd) "sony-ten-4-hd-in.png" else "sony-ten-4-in.png"
            lower.contains("5") || idUpper == "STEN5" ->
                if (isHd) "sony-ten-5-hd-in.png" else "sony-ten-5-in.png"
            else -> "sony-ten-1-hd-in.png"
        }

        lower.contains("star sports") || lower.contains("starsports") -> when {
            lower.contains("select 1") || idUpper.startsWith("ST1") -> "star-sports-select-1-in.png"
            lower.contains("select 2") || idUpper.startsWith("ST2") -> "star-sports-select-2-in.png"
            lower.contains("khel") || idUpper == "SSK" -> "star-sports-first-in.png"
            lower.contains("3") || idUpper == "SS3" -> "star-sports-3-in.png"
            lower.contains("2") || idUpper.contains("2") -> "star-sports-2-in.png"
            lower.contains("hindi") || idUpper.startsWith("H1") -> "star-sports-1-hindi-in.png"
            lower.contains("tamil") || idUpper.startsWith("TL1") -> "star-sports-1-tamil-in.png"
            lower.contains("telugu") || idUpper.startsWith("TU1") -> "star-sports-1-telugu-in.png"
            lower.contains("kannada") || idUpper.startsWith("KA1") -> "star-sports-1-kannada-in.png"
            else -> "star-sports-1-in.png"
        }

        else -> {
            val slug = channelName
                .lowercase()
                .replace("&", "and")
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
            if (slug.isBlank()) return null
            "$slug-in.png"
        }
    }
    return "$TV_LOGOS_INDIA_BASE$filename"
}

internal data class ChannelBrandVisual(
    val brandTop: String,
    val brandSub: String,
    val channelNumber: String?,
    val isSelect: Boolean,
    val isKhel: Boolean,
    val gradientColors: List<Color>,
    val accentColor: Color,
)

internal fun resolveChannelBrandVisual(channel: SportsChannel): ChannelBrandVisual {
    val lower = channel.name.lowercase()
    val numberMatch = Regex("\\b([1-5])\\b").find(channel.name)?.groupValues?.getOrNull(1)
    val isSelect = lower.contains("select")
    val isKhel = lower.contains("khel")

    return when (channel.networkGroup) {
        SportsNetworkGroup.SONY_SPORTS -> {
            val (colors, accent) = when (numberMatch) {
                "1" -> listOf(Color(0xFF0A1B4D), Color(0xFF1D4ED8), Color(0xFF0EA5E9)) to Color(0xFF38BDF8)
                "2" -> listOf(Color(0xFF062C30), Color(0xFF0F766E), Color(0xFF06B6D4)) to Color(0xFF2DD4BF)
                "3" -> listOf(Color(0xFF3B0A23), Color(0xFFBE123C), Color(0xFFF43F5E)) to Color(0xFFFB7185)
                "4" -> listOf(Color(0xFF261147), Color(0xFF6D28D9), Color(0xFFA855F7)) to Color(0xFFC084FC)
                "5" -> listOf(Color(0xFF3B1806), Color(0xFFC2410C), Color(0xFFF59E0B)) to Color(0xFFFBBF24)
                else -> listOf(Color(0xFF0B1942), Color(0xFF2563EB), Color(0xFF4F46E5)) to Color(0xFF60A5FA)
            }
            ChannelBrandVisual(
                brandTop = "SONY",
                brandSub = "SPORTS",
                channelNumber = numberMatch,
                isSelect = false,
                isKhel = false,
                gradientColors = colors,
                accentColor = accent,
            )
        }

        SportsNetworkGroup.STAR_SPORTS -> {
            val (colors, accent) = when {
                isSelect && numberMatch == "1" ->
                    listOf(Color(0xFF14110A), Color(0xFF92400E), Color(0xFFF59E0B)) to Color(0xFFFCD34D)
                isSelect ->
                    listOf(Color(0xFF16131D), Color(0xFF78350F), Color(0xFFD97706)) to Color(0xFFFBBF24)
                isKhel ->
                    listOf(Color(0xFF052E24), Color(0xFF047857), Color(0xFF10B981)) to Color(0xFF34D399)
                numberMatch == "1" ->
                    listOf(Color(0xFF0B163A), Color(0xFF1E40AF), Color(0xFFE11D48)) to Color(0xFF60A5FA)
                numberMatch == "2" ->
                    listOf(Color(0xFF0F172A), Color(0xFF3730A3), Color(0xFF0284C7)) to Color(0xFF38BDF8)
                numberMatch == "3" ->
                    listOf(Color(0xFF1E1038), Color(0xFF7C3AED), Color(0xFFDB2777)) to Color(0xFFF472B6)
                else ->
                    listOf(Color(0xFF0D1B3E), Color(0xFF2563EB), Color(0xFF6B5BFF)) to Color(0xFF38BDF8)
            }
            ChannelBrandVisual(
                brandTop = "STAR",
                brandSub = when {
                    isSelect -> "SELECT"
                    isKhel -> "KHEL"
                    else -> "SPORTS"
                },
                channelNumber = numberMatch,
                isSelect = isSelect,
                isKhel = isKhel,
                gradientColors = colors,
                accentColor = accent,
            )
        }

        SportsNetworkGroup.OTHER -> {
            ChannelBrandVisual(
                brandTop = channel.initials,
                brandSub = "LIVE",
                channelNumber = numberMatch,
                isSelect = false,
                isKhel = false,
                gradientColors = listOf(Color(0xFF111827), Color(0xFF312E81), Color(0xFF0284C7)),
                accentColor = NavPlayOttColors.BrandCyan,
            )
        }
    }
}

/**
 * Poster-style channel logo & branding artwork corresponding to each channel's name,
 * network, number, language, and quality. Uses [SportsChannel.logoUrl] (or resolved
 * online logo URL) with automatic fallback to crisp vector/typography branding.
 */
@Composable
internal fun ChannelPosterArtwork(
    channel: SportsChannel,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    compact: Boolean = false,
) {
    val visual = remember(channel.id, channel.name, channel.networkGroup) {
        resolveChannelBrandVisual(channel)
    }
    val primaryLogoUrl = remember(channel.id, channel.name, channel.logoUrl) {
        channel.logoUrl ?: resolveOnlineChannelLogoUrl(channel.id, channel.name)
    }
    val fallbackOnlineUrl = remember(channel.id, channel.name, primaryLogoUrl) {
        resolveOnlineChannelLogoUrl(channel.id, channel.name)?.takeIf { it != primaryLogoUrl }
    }
    var primaryFailed by remember(primaryLogoUrl) { mutableStateOf(false) }
    var fallbackFailed by remember(fallbackOnlineUrl) { mutableStateOf(false) }
    val effectiveLogoUrl = when {
        !primaryLogoUrl.isNullOrBlank() && !primaryFailed -> primaryLogoUrl
        !fallbackOnlineUrl.isNullOrBlank() && !fallbackFailed -> fallbackOnlineUrl
        else -> null
    }
    val imageFailed = effectiveLogoUrl == null

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(visual.gradientColors))
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(cornerRadius)),
    ) {
        // Geometric broadcast / stadium light backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawLine(
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                ),
                start = Offset(0f, h * 0.15f),
                end = Offset(w * 0.85f, 0f),
                strokeWidth = h * 0.18f,
            )

            val ringCenter = Offset(w * 0.82f, h * 0.72f)
            drawCircle(
                color = visual.accentColor.copy(alpha = 0.14f),
                radius = h * 0.55f,
                center = ringCenter,
                style = Stroke(width = 1.5f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = h * 0.36f,
                center = ringCenter,
                style = Stroke(width = 1.2f),
            )

            if (channel.networkGroup == SportsNetworkGroup.STAR_SPORTS) {
                val starCenter = Offset(w * 0.82f, h * 0.62f)
                val outerR = h * 0.24f
                val innerR = outerR * 0.42f
                val starPath = Path().apply {
                    for (i in 0 until 10) {
                        val angle = -PI / 2.0 + i * (PI / 5.0)
                        val r = if (i % 2 == 0) outerR else innerR
                        val x = starCenter.x + (r * cos(angle)).toFloat()
                        val y = starCenter.y + (r * sin(angle)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(starPath, color = visual.accentColor.copy(alpha = 0.22f))
            }
        }

        if (!effectiveLogoUrl.isNullOrBlank() && !imageFailed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (compact) 8.dp else 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = effectiveLogoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    onError = {
                        if (!primaryFailed && effectiveLogoUrl == primaryLogoUrl) {
                            primaryFailed = true
                        } else {
                            fallbackFailed = true
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            // Fallback vector/typography branding when offline or no remote logo matches
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (compact) 8.dp else 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy((-2).dp)) {
                        Text(
                            text = visual.brandTop,
                            color = Color.White,
                            fontSize = if (compact) 10.sp else 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                        )
                        Text(
                            text = visual.brandSub,
                            color = visual.accentColor,
                            fontSize = if (compact) 8.sp else 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.9.sp,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    if (!compact && !channel.language.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = channel.language.uppercase(),
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(1.dp))
                    }

                    visual.channelNumber?.let { num ->
                        Text(
                            text = num,
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = if (compact) 18.sp else 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-1).sp,
                        )
                    }
                }
            }
        }
    }
}
