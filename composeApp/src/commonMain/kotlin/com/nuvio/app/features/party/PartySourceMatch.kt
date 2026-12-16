package com.nuvio.app.features.party

import com.nuvio.app.features.downloads.DownloadItem
import com.nuvio.app.features.downloads.DownloadsRepository
import com.nuvio.app.features.streams.StreamItem

internal fun findPlayableDownloadForPartyMedia(media: PartyMedia): DownloadItem? =
    DownloadsRepository.findPlayableDownload(
        parentMetaId = media.metaId,
        seasonNumber = media.season,
        episodeNumber = media.episode,
        videoId = media.videoId,
    )?.takeIf { item ->
        !DownloadsRepository.playableLocalFileUri(item).isNullOrBlank()
    }

internal fun matchPlayableDownloadForPartyMedia(
    items: List<DownloadItem>,
    media: PartyMedia,
    hasPlayableFile: (DownloadItem) -> Boolean = { it.isPlayable },
): DownloadItem? {
    val normalizedMetaId = media.metaId.trim()
    val normalizedVideoId = media.videoId?.trim().orEmpty()
    val season = media.season
    val episode = media.episode

    if (normalizedVideoId.isNotBlank()) {
        items.firstOrNull { item ->
            item.videoId == normalizedVideoId &&
                item.seasonNumber == season &&
                item.episodeNumber == episode &&
                hasPlayableFile(item)
        }?.let { return it }
    }

    return if (season != null && episode != null) {
        items.firstOrNull { item ->
            item.parentMetaId.trim() == normalizedMetaId &&
                item.seasonNumber == season &&
                item.episodeNumber == episode &&
                hasPlayableFile(item)
        }
    } else {
        items.firstOrNull { item ->
            item.parentMetaId.trim() == normalizedMetaId &&
                item.seasonNumber == null &&
                item.episodeNumber == null &&
                hasPlayableFile(item)
        }
    }
}

internal fun PartySource.matches(stream: StreamItem): Boolean {
    val hash = infoHash?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val streamHash = stream.p2pInfoHash?.lowercase()
    if (hash != null && streamHash != null) {
        val index = fileIdx
        val streamIndex = stream.p2pFileIdx
        return hash == streamHash && (index == null || streamIndex == null || index == streamIndex)
    }
    val file = filename?.trim()?.takeIf { it.isNotEmpty() }
    val streamFile = (stream.behaviorHints.filename ?: stream.clientResolve?.filename)?.trim()
    if (file != null && !streamFile.isNullOrEmpty()) return file.equals(streamFile, ignoreCase = true)
    val label = name?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    return stream.addonId == addonId && stream.streamLabel.trim().equals(label, ignoreCase = true)
}
