package com.nuvio.app.features.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.DialogButton
import com.nuvio.app.core.ui.DialogButtonStyle
import com.nuvio.app.core.ui.DialogButtons
import com.nuvio.app.core.ui.DialogSurface

@Composable
internal fun NetworkStreamDialog(
    onPlay: (DirectMediaPlaybackRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var userAgentInput by remember { mutableStateOf("") }
    var refererInput by remember { mutableStateOf("") }
    var authorizationInput by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var parsedPlaylist by remember { mutableStateOf<List<M3uPlaylistEntry>>(emptyList()) }

    val recentStreams = RecentNetworkStreamsStore.items

    fun submit() {
        val normalizedUrl = normalizeNetworkStreamUrl(urlInput)
        if (normalizedUrl == null) {
            errorMessage = "Enter a valid stream URL (http, https, rtsp, rtmp, udp, srt, smb, etc.)"
            return
        }
        val resolvedTitle = titleInput.trim().ifBlank { deriveTitleFromStreamUrl(normalizedUrl) }
        val headers = buildMap {
            sanitizeHeaderValue(userAgentInput).takeIf { it.isNotEmpty() }?.let { put("User-Agent", it) }
            sanitizeHeaderValue(refererInput).takeIf { it.isNotEmpty() }?.let { put("Referer", it) }
            sanitizeHeaderValue(authorizationInput).takeIf { it.isNotEmpty() }?.let { put("Authorization", it) }
        }
        RecentNetworkStreamsStore.record(
            url = normalizedUrl,
            title = resolvedTitle,
            headers = headers,
        )
        onPlay(
            DirectMediaPlaybackRequest(
                sourceUrl = normalizedUrl,
                title = resolvedTitle,
                subtitle = normalizedUrl,
                headers = headers,
                isLocalFile = false,
            ),
        )
    }

    DialogSurface(
        onDismissRequest = onDismiss,
        title = "Play Network Stream",
        message = "Supports HTTP/HTTPS, HLS (.m3u8), DASH (.mpd), RTSP, RTMP, UDP, SRT, and SMB links",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = { next ->
                    if (next.contains('\n') && (next.contains("#EXTM3U", ignoreCase = true) || next.contains("#EXTINF", ignoreCase = true))) {
                        val entries = parseM3uPlaylist(next)
                        if (entries.isNotEmpty()) {
                            parsedPlaylist = entries
                            urlInput = entries.first().url
                            if (titleInput.isBlank()) titleInput = entries.first().title
                            errorMessage = null
                            return@OutlinedTextField
                        }
                    }
                    urlInput = next
                    if (errorMessage != null) errorMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Stream URL") },
                placeholder = { Text("https://example.com/stream.m3u8") },
                singleLine = true,
                isError = errorMessage != null,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (urlInput.isNotEmpty()) {
                            IconButton(onClick = {
                                urlInput = ""
                                errorMessage = null
                            }) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Clear URL",
                                )
                            }
                        } else {
                            IconButton(onClick = {
                                val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                                if (clip.isNotEmpty()) {
                                    if (clip.contains('\n') && (clip.contains("#EXTM3U", ignoreCase = true) || clip.contains("#EXTINF", ignoreCase = true))) {
                                        val entries = parseM3uPlaylist(clip)
                                        if (entries.isNotEmpty()) {
                                            parsedPlaylist = entries
                                            urlInput = entries.first().url
                                            if (titleInput.isBlank()) titleInput = entries.first().title
                                            errorMessage = null
                                            return@IconButton
                                        }
                                    }
                                    urlInput = clip
                                    errorMessage = null
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = "Paste URL",
                                )
                            }
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { submit() }),
            )

            errorMessage?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Title (optional)") },
                placeholder = { Text("Custom player title") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Custom HTTP Headers (optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = userAgentInput,
                        onValueChange = { userAgentInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("User-Agent") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = refererInput,
                        onValueChange = { refererInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Referer") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = authorizationInput,
                        onValueChange = { authorizationInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Authorization") },
                        singleLine = true,
                    )
                }
            }

            if (parsedPlaylist.isNotEmpty()) {
                Text(
                    text = "Playlist Items (${parsedPlaylist.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    parsedPlaylist.take(15).forEach { entry ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    urlInput = entry.url
                                    titleInput = entry.title
                                    errorMessage = null
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            if (recentStreams.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Recent Links",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentStreams.forEach { recent ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    urlInput = recent.url
                                    titleInput = recent.title
                                    userAgentInput = recent.headers["User-Agent"].orEmpty()
                                    refererInput = recent.headers["Referer"].orEmpty()
                                    authorizationInput = recent.headers["Authorization"].orEmpty()
                                    errorMessage = null
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = recent.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = recent.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        DialogButtons {
            DialogButton(
                text = "Cancel",
                onClick = onDismiss,
                style = DialogButtonStyle.Secondary,
            )
            DialogButton(
                text = "Play",
                onClick = ::submit,
                style = DialogButtonStyle.Primary,
            )
        }
    }
}
