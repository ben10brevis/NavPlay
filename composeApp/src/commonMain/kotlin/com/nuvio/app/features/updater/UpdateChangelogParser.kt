package com.nuvio.app.features.updater

internal sealed interface ChangelogNode {
    data class Header(val title: String) : ChangelogNode
    data class FeatureBullet(val title: String?, val description: String) : ChangelogNode
    data class Paragraph(val text: String) : ChangelogNode
}

internal data class ParsedChangelog(
    val photos: List<String>,
    val nodes: List<ChangelogNode>,
)

internal object UpdateChangelogParser {
    private val imgMdRegex = Regex("""!\[.*?\]\((https?://[^\s)]+)\)""")
    private val imgHtmlRegex = Regex("""<img[^>]*src=["'](https?://[^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val htmlCommentRegex = Regex("""<!--.*?-->""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val standaloneImgRegex = Regex("""^https?://[^\s]+\.(?:png|jpg|jpeg|webp|gif)(?:\?[^\s]*)?$""", RegexOption.IGNORE_CASE)
    private val mdLinkRegex = Regex("""\[([^\]]+)\]\((https?://[^)]+)\)""")
    private val boldPrefixRegex = Regex("""^\*\*(.*?)\*\*(.*)$""")

    fun parse(rawText: String): ParsedChangelog {
        if (rawText.isBlank()) {
            return ParsedChangelog(
                photos = emptyList(),
                nodes = listOf(
                    ChangelogNode.FeatureBullet(
                        title = "Bug Fixes & Improvements",
                        description = "General stability enhancements, playback optimization, and performance updates.",
                    ),
                ),
            )
        }

        val extractedPhotos = mutableListOf<String>()
        imgMdRegex.findAll(rawText).forEach { extractedPhotos.add(it.groupValues[1]) }
        imgHtmlRegex.findAll(rawText).forEach { extractedPhotos.add(it.groupValues[1]) }

        var cleanText = htmlCommentRegex.replace(rawText, "")
        cleanText = imgMdRegex.replace(cleanText, "")
        cleanText = imgHtmlRegex.replace(cleanText, "")
        cleanText = mdLinkRegex.replace(cleanText) { it.groupValues[1] }

        val nodes = mutableListOf<ChangelogNode>()
        for (line in cleanText.lines()) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue
            if (trimmed.matches(Regex("""^[-_*]{3,}$"""))) continue

            if (standaloneImgRegex.matches(trimmed)) {
                extractedPhotos.add(trimmed)
                continue
            }

            if (trimmed.startsWith("#")) {
                val headerText = trimmed.trimStart('#').trim()
                    .removePrefix("**").removeSuffix("**").trim()
                if (headerText.isNotBlank()) {
                    nodes.add(ChangelogNode.Header(headerText))
                }
                continue
            }

            var content = trimmed
            var isBullet = false
            for (prefix in listOf("* ", "- ", "• ", "+ ")) {
                if (content.startsWith(prefix)) {
                    content = content.removePrefix(prefix).trim()
                    isBullet = true
                    break
                }
            }

            // Standalone bold line without description acts as a section header
            if (!isBullet && content.startsWith("**") && content.endsWith("**") && content.indexOf("**", 2) == content.length - 2) {
                val headerText = content.removePrefix("**").removeSuffix("**").trim()
                if (headerText.isNotBlank()) {
                    nodes.add(ChangelogNode.Header(headerText))
                    continue
                }
            }

            val boldMatch = boldPrefixRegex.find(content)
            if (boldMatch != null) {
                val title = boldMatch.groupValues[1].trim().removeSuffix(":").trim()
                val desc = boldMatch.groupValues[2].trim().removePrefix(":").removePrefix("-").trim()
                if (title.isNotBlank() && desc.isNotBlank()) {
                    nodes.add(ChangelogNode.FeatureBullet(title, desc))
                    continue
                }
            }

            if (isBullet) {
                val colonIdx = content.indexOf(':')
                if (colonIdx in 2..48) {
                    val potentialTitle = content.substring(0, colonIdx).trim().removeSurrounding("**").trim()
                    val potentialDesc = content.substring(colonIdx + 1).trim()
                    if (!potentialTitle.startsWith("http", ignoreCase = true) && potentialDesc.isNotBlank()) {
                        nodes.add(ChangelogNode.FeatureBullet(potentialTitle, potentialDesc))
                        continue
                    }
                }
                val dashIdx = content.indexOf(" - ")
                if (dashIdx in 2..48) {
                    val potentialTitle = content.substring(0, dashIdx).trim().removeSurrounding("**").trim()
                    val potentialDesc = content.substring(dashIdx + 3).trim()
                    if (potentialDesc.isNotBlank()) {
                        nodes.add(ChangelogNode.FeatureBullet(potentialTitle, potentialDesc))
                        continue
                    }
                }
                nodes.add(ChangelogNode.FeatureBullet(null, content))
            } else {
                nodes.add(ChangelogNode.Paragraph(content))
            }
        }

        if (nodes.isEmpty()) {
            nodes.add(
                ChangelogNode.FeatureBullet(
                    title = "Bug Fixes & Improvements",
                    description = "General stability enhancements, playback optimization, and performance updates.",
                ),
            )
        }

        return ParsedChangelog(
            photos = extractedPhotos.distinct().take(2),
            nodes = nodes,
        )
    }
}
