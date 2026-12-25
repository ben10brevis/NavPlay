package com.nuvio.app.features.streams

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.nuvio

internal val StreamLanguageFilterOptions = listOf(
    "All",
    "Telugu",
    "Hindi",
    "Tamil",
    "Malayalam",
    "Kannada",
    "English",
    "Bengali",
    "Japanese",
    "Korean",
    "Spanish",
    "French",
    "German",
    "Multi",
)

internal val StreamQualityFilterOptions = listOf(
    "All",
    "4K",
    "1440p",
    "1080p",
    "720p",
    "480p",
)

internal enum class StreamLanguageMatchRank {
    NONE,
    MULTI_AUDIO,
    EXACT_LANGUAGE,
}

internal object StreamSearchAndLanguageMatcher {
    private val multiAudioRegex = Regex(
        """(?:^|[^a-z0-9])(multi[\s._-]?audio|multi[\s._-]?lang|multi|dual[\s._-]?audio|dual)(?:$|[^a-z0-9])""",
        RegexOption.IGNORE_CASE,
    )

    private val languagePatterns: Map<String, Regex> = mapOf(
        "telugu" to Regex("""(?:^|[^a-z0-9])(telugu|tel|te)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "hindi" to Regex("""(?:^|[^a-z0-9])(hindi|hin|hi)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "tamil" to Regex("""(?:^|[^a-z0-9])(tamil|tam|ta)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "malayalam" to Regex("""(?:^|[^a-z0-9])(malayalam|mal|ml)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "kannada" to Regex("""(?:^|[^a-z0-9])(kannada|kan|kn)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "english" to Regex("""(?:^|[^a-z0-9])(english|eng|en)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "bengali" to Regex("""(?:^|[^a-z0-9])(bengali|bangla|ben|bn)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "japanese" to Regex("""(?:^|[^a-z0-9])(japanese|jap|jpn|ja)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "korean" to Regex("""(?:^|[^a-z0-9])(korean|kor|ko)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "spanish" to Regex("""(?:^|[^a-z0-9])(spanish|spa|esp|latino|lat|es)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "french" to Regex("""(?:^|[^a-z0-9])(french|fra|fre|vostfr|fr)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
        "german" to Regex("""(?:^|[^a-z0-9])(german|ger|deu|de)(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE),
    )

    private val sizeRegex = Regex("""(\d+(?:\.\d+)?)\s*(TB|GB|MB|KB)\b""", RegexOption.IGNORE_CASE)
    private val quality4kRegex = Regex("""\b4k\b|\buhd\b""")
    private val quality2kRegex = Regex("""\b2k\b""")
    private val qualityFhdRegex = Regex("""\bfhd\b""")
    private val qualityHdRegex = Regex("""\bhd\b""")
    private val qualitySdRegex = Regex("""\bsd\b""")
    private val whitespaceRegex = Regex("""\s+""")

    fun searchableText(stream: StreamItem): String = buildString {
        stream.name?.let { append(it).append(' ') }
        stream.title?.let { append(it).append(' ') }
        stream.description?.let { append(it).append(' ') }
        stream.sourceName?.let { append(it).append(' ') }
        append(stream.addonName).append(' ')
        stream.streamType?.let { append(it).append(' ') }
        stream.behaviorHints.filename?.let { append(it).append(' ') }
        stream.behaviorHints.bingeGroup?.let { append(it).append(' ') }
        stream.badges.forEach { badge ->
            append(badge.name).append(' ')
        }
        stream.externalSubtitles.forEach { sub ->
            append(sub.language).append(' ')
            sub.name?.let { append(it).append(' ') }
        }
    }

    fun qualityBucket(stream: StreamItem): String? =
        qualityBucketFromLowerText(searchableText(stream).lowercase())

    private fun qualityBucketFromLowerText(text: String): String? = when {
        text.contains("2160") || quality4kRegex.containsMatchIn(text) -> "4K"
        text.contains("1440") || quality2kRegex.containsMatchIn(text) -> "1440p"
        text.contains("1080") || qualityFhdRegex.containsMatchIn(text) -> "1080p"
        text.contains("720") || qualityHdRegex.containsMatchIn(text) -> "720p"
        text.contains("480") || text.contains("576") || text.contains("360") || qualitySdRegex.containsMatchIn(text) -> "480p"
        else -> null
    }

    private fun qualityRankFromBucket(bucket: String?): Int = when (bucket) {
        "4K" -> 5
        "1440p" -> 4
        "1080p" -> 3
        "720p" -> 2
        "480p" -> 1
        else -> 0
    }

    fun qualityRank(stream: StreamItem): Int = qualityRankFromBucket(qualityBucket(stream))

    fun streamSizeBytes(stream: StreamItem): Long {
        stream.behaviorHints.videoSize?.takeIf { it > 0L }?.let { return it }
        return streamSizeBytesFromText(searchableText(stream))
    }

    private fun streamSizeBytesFromText(text: String): Long {
        val match = sizeRegex.find(text) ?: return 0L
        val value = match.groupValues[1].toDoubleOrNull() ?: return 0L
        val multiplier = when (match.groupValues[2].uppercase()) {
            "TB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            "GB" -> 1024.0 * 1024.0 * 1024.0
            "MB" -> 1024.0 * 1024.0
            "KB" -> 1024.0
            else -> 1.0
        }
        return (value * multiplier).toLong()
    }

    fun matchesSearch(stream: StreamItem, query: String): Boolean {
        val trimmed = query.trim().lowercase()
        if (trimmed.isBlank()) return true
        val haystack = searchableText(stream).lowercase()
        val tokens = trimmed.split(whitespaceRegex).filter { it.isNotBlank() }
        return tokens.all { token -> haystack.contains(token) }
    }

    fun matchesQuality(stream: StreamItem, selectedQuality: String?): Boolean {
        val q = selectedQuality?.trim()?.takeIf { it.isNotBlank() && !it.equals("All", ignoreCase = true) }
            ?: return true
        return qualityBucket(stream).equals(q, ignoreCase = true)
    }

    private fun languageMatchRankFromText(haystack: String, lang: String): StreamLanguageMatchRank {
        if (lang == "multi") {
            return if (multiAudioRegex.containsMatchIn(haystack)) {
                StreamLanguageMatchRank.EXACT_LANGUAGE
            } else {
                StreamLanguageMatchRank.NONE
            }
        }

        val regex = languagePatterns[lang]
            ?: Regex("""(?:^|[^a-z0-9])${Regex.escape(lang)}(?:$|[^a-z0-9])""", RegexOption.IGNORE_CASE)
        if (regex.containsMatchIn(haystack)) {
            return StreamLanguageMatchRank.EXACT_LANGUAGE
        }
        if (multiAudioRegex.containsMatchIn(haystack)) {
            return StreamLanguageMatchRank.MULTI_AUDIO
        }
        return StreamLanguageMatchRank.NONE
    }

    fun languageMatchRank(stream: StreamItem, selectedLanguage: String?): StreamLanguageMatchRank {
        val lang = selectedLanguage?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }
            ?: return StreamLanguageMatchRank.EXACT_LANGUAGE
        return languageMatchRankFromText(searchableText(stream), lang)
    }

    fun buildAvailableLanguages(streams: List<StreamItem>): List<Pair<String, Int>> {
        if (streams.isEmpty()) return emptyList()
        val texts = streams.map { searchableText(it) }
        val result = mutableListOf("All" to streams.size)
        for (option in StreamLanguageFilterOptions) {
            if (option == "All") continue
            val lang = option.lowercase()
            var count = 0
            for (text in texts) {
                if (languageMatchRankFromText(text, lang) != StreamLanguageMatchRank.NONE) {
                    count++
                }
            }
            if (count > 0) {
                result.add(option to count)
            }
        }
        return result
    }

    fun buildAvailableQualities(streams: List<StreamItem>): List<Pair<String, Int>> {
        if (streams.isEmpty()) return emptyList()
        val counts = HashMap<String, Int>(8)
        for (stream in streams) {
            val bucket = qualityBucketFromLowerText(searchableText(stream).lowercase()) ?: continue
            counts[bucket] = (counts[bucket] ?: 0) + 1
        }
        val result = mutableListOf("All" to streams.size)
        for (option in StreamQualityFilterOptions) {
            if (option == "All") continue
            val count = counts[option] ?: 0
            if (count > 0) {
                result.add(option to count)
            }
        }
        return if (result.size <= 2) emptyList() else result
    }

    private data class SortMeta(
        val stream: StreamItem,
        val qualityRank: Int,
        val sizeBytes: Long,
        val langScore: Int,
    )

    fun sortStreams(
        streams: List<StreamItem>,
        selectedLanguage: String? = null,
        selectedSort: StreamSortOption = StreamSortOption.BEST_MATCH,
    ): List<StreamItem> {
        if (selectedSort == StreamSortOption.BEST_MATCH || streams.size <= 1) return streams
        val lang = selectedLanguage?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }
        val metas = streams.map { stream ->
            val rawText = searchableText(stream)
            val qRank = qualityRankFromBucket(qualityBucketFromLowerText(rawText.lowercase()))
            val sBytes = stream.behaviorHints.videoSize?.takeIf { it > 0L } ?: streamSizeBytesFromText(rawText)
            val lScore = if (selectedSort == StreamSortOption.LANGUAGE_MATCH && lang != null) {
                when (languageMatchRankFromText(rawText, lang)) {
                    StreamLanguageMatchRank.EXACT_LANGUAGE -> 2
                    StreamLanguageMatchRank.MULTI_AUDIO -> 1
                    StreamLanguageMatchRank.NONE -> 0
                }
            } else {
                0
            }
            SortMeta(stream, qRank, sBytes, lScore)
        }
        val sorted = when (selectedSort) {
            StreamSortOption.BEST_MATCH -> metas
            StreamSortOption.QUALITY_DESC -> metas.sortedWith(
                compareByDescending<SortMeta> { it.qualityRank }
                    .thenByDescending { it.sizeBytes },
            )
            StreamSortOption.SIZE_DESC -> metas.sortedWith(
                compareByDescending<SortMeta> { it.sizeBytes }
                    .thenByDescending { it.qualityRank },
            )
            StreamSortOption.SIZE_ASC -> metas.sortedWith(
                compareBy<SortMeta> {
                    if (it.sizeBytes <= 0L) Long.MAX_VALUE else it.sizeBytes
                }.thenByDescending { it.qualityRank },
            )
            StreamSortOption.LANGUAGE_MATCH -> metas.sortedWith(
                compareByDescending<SortMeta> { it.langScore }
                    .thenByDescending { it.qualityRank }
                    .thenByDescending { it.sizeBytes },
            )
        }
        return sorted.map { it.stream }
    }

    fun filterAndSortStreams(
        streams: List<StreamItem>,
        searchQuery: String,
        selectedLanguage: String?,
        selectedQuality: String? = null,
        selectedSort: StreamSortOption = StreamSortOption.BEST_MATCH,
    ): List<StreamItem> {
        val hasLangFilter = !selectedLanguage.isNullOrBlank() && !selectedLanguage.equals("All", ignoreCase = true)
        val hasQualityFilter = !selectedQuality.isNullOrBlank() && !selectedQuality.equals("All", ignoreCase = true)
        val hasSearch = searchQuery.isNotBlank()

        val filtered = if (!hasLangFilter && !hasQualityFilter && !hasSearch) {
            streams
        } else {
            streams
                .asSequence()
                .filter { stream -> matchesSearch(stream, searchQuery) }
                .filter { stream -> matchesQuality(stream, selectedQuality) }
                .mapNotNull { stream ->
                    val rank = languageMatchRank(stream, selectedLanguage)
                    if (rank == StreamLanguageMatchRank.NONE) null else stream to rank
                }
                .let { seq ->
                    if (hasLangFilter && selectedSort == StreamSortOption.BEST_MATCH) {
                        seq.sortedByDescending { (_, rank) ->
                            when (rank) {
                                StreamLanguageMatchRank.EXACT_LANGUAGE -> 2
                                StreamLanguageMatchRank.MULTI_AUDIO -> 1
                                StreamLanguageMatchRank.NONE -> 0
                            }
                        }
                    } else {
                        seq
                    }
                }
                .map { (stream, _) -> stream }
                .toList()
        }

        return sortStreams(
            streams = filtered,
            selectedLanguage = selectedLanguage,
            selectedSort = selectedSort,
        )
    }
}

@Composable
internal fun StreamSearchAndLanguageBar(
    searchQuery: String,
    selectedLanguage: String?,
    onSearchQueryChange: (String) -> Unit,
    onLanguageSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
    availableStreams: List<StreamItem> = emptyList(),
    selectedQuality: String? = null,
    onQualitySelected: ((String?) -> Unit)? = null,
    selectedSort: StreamSortOption = StreamSortOption.BEST_MATCH,
    onSortSelected: ((StreamSortOption) -> Unit)? = null,
    onClearAllFilters: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.nuvio
    val activeLanguage = selectedLanguage?.takeIf { it.isNotBlank() }
    val activeQuality = selectedQuality?.takeIf { it.isNotBlank() }

    val languageOptions = remember(availableStreams) {
        val dynamic = StreamSearchAndLanguageMatcher.buildAvailableLanguages(availableStreams)
        if (dynamic.size > 1) dynamic
        else StreamLanguageFilterOptions.map { it to 0 }
    }
    val qualityOptions = remember(availableStreams) {
        val dynamic = StreamSearchAndLanguageMatcher.buildAvailableQualities(availableStreams)
        if (dynamic.isNotEmpty()) dynamic
        else StreamQualityFilterOptions.map { it to 0 }
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        activeLanguage != null ||
        activeQuality != null ||
        selectedSort != StreamSortOption.BEST_MATCH

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search sources",
                tint = tokens.colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                NuvioInputField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Search sources (language, quality, codec...)",
                )
            }
            if (searchQuery.isNotBlank()) {
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear source search",
                        tint = tokens.colors.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Euthopiar-style compact single-row Audio + Quality + Sort filter bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SourceFilterDropdownChip(
                    label = activeLanguage ?: "Audio",
                    isActive = activeLanguage != null,
                    options = languageOptions,
                    selectedOption = activeLanguage ?: "All",
                    onSelect = { chosen ->
                        onLanguageSelected(if (chosen == "All") null else chosen)
                    },
                )

                if (onQualitySelected != null) {
                    SourceFilterDropdownChip(
                        label = activeQuality ?: "Quality",
                        isActive = activeQuality != null,
                        options = qualityOptions,
                        selectedOption = activeQuality ?: "All",
                        onSelect = { chosen ->
                            onQualitySelected(if (chosen == "All") null else chosen)
                        },
                    )
                }

                if (hasActiveFilters && onClearAllFilters != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                            .clickable(onClick = onClearAllFilters)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = tokens.colors.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (onSortSelected != null) {
                SourceSortDropdownButton(
                    selectedSort = selectedSort,
                    onSelectSort = onSortSelected,
                )
            }
        }
    }
}

@Composable
private fun SourceFilterDropdownChip(
    label: String,
    isActive: Boolean,
    options: List<Pair<String, Int>>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val chipShape = RoundedCornerShape(999.dp)
    val bgColor = if (isActive) Color.White else Color.White.copy(alpha = 0.08f)
    val borderColor = if (isActive) Color.White else Color.White.copy(alpha = 0.16f)
    val contentColor = if (isActive) Color(0xFF101216) else Color.White.copy(alpha = 0.88f)

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .widthIn(max = 132.dp)
                .clip(chipShape)
                .background(bgColor)
                .border(0.5.dp, borderColor, chipShape)
                .clickable { expanded = true }
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Color(0xFF16181E),
        ) {
            options.forEach { (option, count) ->
                val selected = selectedOption.equals(option, ignoreCase = true)
                val displayText = if (count > 0) "$option ($count)" else option
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = displayText,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            if (selected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun SourceSortDropdownButton(
    selectedSort: StreamSortOption,
    onSelectSort: (StreamSortOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val isActive = selectedSort != StreamSortOption.BEST_MATCH
    val shape = RoundedCornerShape(999.dp)
    val bgColor = if (isActive) Color.White else Color.White.copy(alpha = 0.08f)
    val borderColor = if (isActive) Color.White else Color.White.copy(alpha = 0.16f)
    val iconColor = if (isActive) Color(0xFF101216) else Color.White.copy(alpha = 0.88f)

    Box {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(bgColor)
                .border(0.5.dp, borderColor, shape)
                .clickable { expanded = true }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Sort,
                contentDescription = "Sort sources",
                tint = iconColor,
                modifier = Modifier.size(16.dp),
            )
            if (isActive) {
                Text(
                    text = selectedSort.label.substringBefore(':'),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = iconColor,
                    maxLines = 1,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Color(0xFF16181E),
        ) {
            StreamSortOption.entries.forEach { option ->
                val selected = option == selectedSort
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = option.label,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            if (selected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectSort(option)
                    },
                )
            }
        }
    }
}
