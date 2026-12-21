/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord) — GPL-3.0.
 * Optional YouTube Music account connection — completely independent of NavPlay's
 * Google identity so users can connect/disconnect YT Music without affecting NavPlay.
 */
package com.nuvio.app.features.navtune.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nuvio.app.core.ui.ott.NavPlayOttColors
import com.nuvio.app.features.navtune.YtMusicAccountInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

private const val YTM_ORIGIN = "https://music.youtube.com"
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun YtMusicConnectDialog(
    onConnected: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoading by remember { mutableStateOf(true) }
    var pageReady by remember { mutableStateOf(false) }
    var captured by remember { mutableStateOf(false) }

    fun captureSession(wv: WebView) {
        if (captured) return
        val cookie = CookieManager.getInstance().getCookie(YTM_ORIGIN).orEmpty()
        if (!cookie.contains("SAPISID=") && !cookie.contains("__Secure-3PAPISID=")) return
        wv.evaluateJavascript(
            """(function(){try{var c=window.ytcfg&&ytcfg.data_?ytcfg.data_:{};return JSON.stringify({visitorData:c.VISITOR_DATA||"",dataSyncId:c.DATASYNC_ID||"",loggedIn:!!c.LOGGED_IN});}catch(e){return "{}";}})()""",
        ) { raw ->
            val clean = raw.trim().removeSurrounding("\"").replace("\\\"", "\"")
            val obj = runCatching { JSONObject(clean) }.getOrNull()
            if (obj?.optBoolean("loggedIn", true) == true) {
                captured = true
                YtMusicSessionStore.saveSession(
                    cookie = cookie,
                    visitorData = obj?.optString("visitorData")?.takeIf { it.isNotBlank() },
                    dataSyncId = obj?.optString("dataSyncId")?.takeIf { it.isNotBlank() },
                    accountName = "YouTube Music Account",
                )
                onConnected()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(NavPlayOttColors.Background)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(NavPlayOttColors.BackgroundSecondary)
                    .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sign in to YouTube Music",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (pageReady) "Connected! Confirm or switch channel below." else "Sign in once — connects automatically",
                        color = NavPlayOttColors.TextMuted,
                        fontSize = 11.5.sp,
                    )
                }
                if (pageReady) {
                    Button(
                        onClick = { webViewRef?.let(::captureSession) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    ) {
                        Text("Done", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                    }
                }
                IconButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(YTM_LOGIN_URL))
                                    .addCategory(Intent.CATEGORY_BROWSABLE)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in Browser", tint = Color.White)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            if (pageLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(CircleShape),
                    color = NavPlayOttColors.BrandCyan,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp)),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                        }
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            // Strip "; wv)" so Google treats this as a standard mobile browser
                            settings.userAgentString = settings.userAgentString.replace("; wv)", ")")
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                    super.onPageStarted(view, url, favicon)
                                    pageLoading = true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    pageLoading = false
                                    val currentUrl = url.orEmpty()
                                    val ck = CookieManager.getInstance().getCookie(YTM_ORIGIN).orEmpty()
                                    val hasSid = ck.contains("SAPISID=") || ck.contains("__Secure-3PAPISID=")
                                    pageReady = currentUrl.startsWith(YTM_ORIGIN) && hasSid
                                    if (pageReady && view != null) {
                                        captureSession(view)
                                    }
                                }
                            }
                            webViewRef = this
                            loadUrl(YTM_LOGIN_URL)
                        }
                    },
                )
            }
        }
    }
}
