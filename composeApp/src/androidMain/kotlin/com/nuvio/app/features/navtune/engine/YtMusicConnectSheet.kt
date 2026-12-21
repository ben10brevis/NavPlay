/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord) — GPL-3.0.
 * Optional YouTube Music account connection — completely independent of NavPlay's
 * Google identity so users can connect/disconnect YT Music without affecting NavPlay.
 */
package com.nuvio.app.features.navtune.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.navtune.YtMusicAccountInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val YTM_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&prompt=select_account&continue=https%3A%2F%2Fmusic.youtube.com%2F"

internal object YtMusicSessionStore {
    private const val PREFS_NAME = "navtune_ytmusic_auth"
    private const val KEY_COOKIE = "ytm_cookie"
    private const val KEY_VISITOR = "ytm_visitor_data"
    private const val KEY_SYNC_ID = "ytm_data_sync_id"
    private const val KEY_NAME = "ytm_account_name"

    private val _account = MutableStateFlow(YtMusicAccountInfo())
    val account: StateFlow<YtMusicAccountInfo> = _account.asStateFlow()

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cookie = prefs.getString(KEY_COOKIE, null)
        val visitor = prefs.getString(KEY_VISITOR, null)
        val syncId = prefs.getString(KEY_SYNC_ID, null)
        val name = prefs.getString(KEY_NAME, null)
        NavTuneInnertubeClient.cookie = cookie
        NavTuneInnertubeClient.visitorData = visitor
        NavTuneInnertubeClient.dataSyncId = syncId
        _account.value = YtMusicAccountInfo(
            isConnected = !cookie.isNullOrBlank(),
            accountName = name,
        )
    }

    fun saveSession(cookie: String, visitorData: String?, dataSyncId: String?, accountName: String?) {
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
        prefs.edit()
            .putString(KEY_COOKIE, cookie)
            .putString(KEY_VISITOR, visitorData)
            .putString(KEY_SYNC_ID, dataSyncId)
            .putString(KEY_NAME, accountName ?: "YouTube Music Connected")
            .apply()
        NavTuneInnertubeClient.cookie = cookie
        NavTuneInnertubeClient.visitorData = visitorData
        NavTuneInnertubeClient.dataSyncId = dataSyncId
        _account.value = YtMusicAccountInfo(
            isConnected = true,
            accountName = accountName ?: "YouTube Music Connected",
        )
    }

    fun disconnect() {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()?.clear()?.apply()
        NavTuneInnertubeClient.cookie = null
        NavTuneInnertubeClient.dataSyncId = null
        _account.value = YtMusicAccountInfo(isConnected = false)
    }
}

@Composable
internal fun YtMusicConnectDialog(
    onConnected: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var cookieInput by remember { mutableStateOf("") }
    var statusError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NavPlayOttColors.BackgroundSecondary)
                .border(0.9.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Connect YouTube Music",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Signs in via your external browser (not an embedded WebView)",
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            Button(
                onClick = {
                    statusError = null
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(YTM_LOGIN_URL))
                            .addCategory(Intent.CATEGORY_BROWSABLE)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    }.onFailure {
                        runCatching { uriHandler.openUri(YTM_LOGIN_URL) }
                            .onFailure { err ->
                                statusError = err.message ?: "Unable to open external browser."
                            }
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null)
                Text(
                    text = "  Open Google Sign-In in Browser",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }

            Text(
                text = "After signing in to YouTube Music in your browser, paste your music.youtube.com cookie header below if you want personalized shelves:",
                color = NavPlayOttColors.TextMuted,
                fontSize = 12.sp,
            )

            OutlinedTextField(
                value = cookieInput,
                onValueChange = {
                    cookieInput = it
                    statusError = null
                },
                placeholder = { Text("Paste SAPISID / __Secure-3PAPISID cookie...", fontSize = 12.sp) },
                singleLine = false,
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = NavPlayOttColors.BrandCyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (statusError != null) {
                Text(
                    text = statusError!!,
                    color = Color(0xFFEF4444),
                    fontSize = 12.sp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.1f),
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Cancel", fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        val trimmed = cookieInput.trim()
                        if (trimmed.contains("SAPISID=") || trimmed.contains("__Secure-3PAPISID=")) {
                            YtMusicSessionStore.saveSession(
                                cookie = trimmed,
                                visitorData = NavTuneInnertubeClient.visitorData,
                                dataSyncId = null,
                                accountName = "YouTube Music Account",
                            )
                            onConnected()
                        } else {
                            statusError = "Cookie must include SAPISID or __Secure-3PAPISID."
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = NavPlayOttColors.BrandCyan, contentColor = Color.Black),
                ) {
                    Text("Save Session", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }
    }
}
