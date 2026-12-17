package com.nuvio.app.features.streams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioInputField
import com.nuvio.app.core.ui.glass.GlassChip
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
    "Multi",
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
    )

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

    fun matchesSearch(stream: StreamItem, query: String): Boolean {
        val trimmed = query.trim().lowercase()
        if (trimmed.isBlank()) return true
        val haystack = searchableText(stream).lowercase()
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        return tokens.all { token -> haystack.contains(token) }
    }

    fun languageMatchRank(stream: StreamItem, selectedLanguage: String?): StreamLanguageMatchRank {
        val lang = selectedLanguage?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }
            ?: return StreamLanguageMatchRank.EXACT_LANGUAGE
        val haystack = searchableText(stream)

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

    fun filterAndSortStreams(
        streams: List<StreamItem>,
        searchQuery: String,
        selectedLanguage: String?,
    ): List<StreamItem> {
        val hasLangFilter = !selectedLanguage.isNullOrBlank() && !selectedLanguage.equals("All", ignoreCase = true)
        val hasSearch = searchQuery.isNotBlank()
        if (!hasLangFilter && !hasSearch) return streams

        return streams
            .asSequence()
            .filter { stream -> matchesSearch(stream, searchQuery) }
            .mapNotNull { stream ->
                val rank = languageMatchRank(stream, selectedLanguage)
                if (rank == StreamLanguageMatchRank.NONE) null else stream to rank
            }
            .sortedByDescending { (_, rank) ->
                when (rank) {
                    StreamLanguageMatchRank.EXACT_LANGUAGE -> 2
                    StreamLanguageMatchRank.MULTI_AUDIO -> 1
                    StreamLanguageMatchRank.NONE -> 0
                }
            }
            .map { (stream, _) -> stream }
            .toList()
    }
}

@Composable
internal fun StreamSearchAndLanguageBar(
    searchQuery: String,
    selectedLanguage: String?,
    onSearchQueryChange: (String) -> Unit,
    onLanguageSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.nuvio
    val activeLanguage = selectedLanguage?.takeIf { it.isNotBlank() } ?: "All"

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
            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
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

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Language:",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.colors.textMuted,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                items(StreamLanguageFilterOptions, key = { it }) { language ->
                    val isSelected = activeLanguage.equals(language, ignoreCase = true)
                    GlassChip(
                        label = language,
                        selected = isSelected,
                        onClick = {
                            onLanguageSelected(if (language == "All" || isSelected) null else language)
                        },
                    )
                }
            }
        }
    }
}
