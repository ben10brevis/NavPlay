package com.nuvio.app.features.downloads

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import com.nuvio.app.core.ui.NuvioToastController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

internal actual object DownloadSettingsStorage {
    private const val PREFS_NAME = "navplay_download_settings"
    private const val KEY_PAYLOAD = "payload"
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    actual fun load(): String? = appContext
        ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ?.getString(KEY_PAYLOAD, null)

    actual fun save(payload: String) {
        appContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_PAYLOAD, payload)
            ?.apply()
    }
}

internal actual object DownloadPermissionPlatform {
    private var appContext: Context? = null
    private var permissionRequester: ((Array<String>) -> Unit)? = null
    private val _permissionsGranted = MutableStateFlow(true)
    val permissionsGranted: StateFlow<Boolean> = _permissionsGranted.asStateFlow()

    fun initialize(context: Context, requester: ((Array<String>) -> Unit)? = null) {
        appContext = context.applicationContext
        if (requester != null) permissionRequester = requester
        _permissionsGranted.value = hasRequiredPermissions()
    }

    fun onPermissionsResult(results: Map<String, Boolean>) {
        val allGranted = hasRequiredPermissions() && results.values.all { it }
        _permissionsGranted.value = allGranted
        if (!allGranted) {
            NuvioToastController.show("Download permissions are required for background notifications and public storage.")
        }
    }

    fun requiredPermissions(): Array<String> = buildList {
        if (Build.VERSION.SDK_INT >= 33) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT <= 29) {
            add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }.toTypedArray()

    actual fun hasRequiredPermissions(): Boolean {
        val context = appContext ?: return true
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    actual fun requestPermissionsIfNeeded() {
        val context = appContext ?: return
        val missing = requiredPermissions().filter { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
        if (missing.isNotEmpty()) {
            permissionRequester?.invoke(missing)
        }
    }

    actual fun currentSaveDirectoryLabel(): String {
        val context = appContext ?: return "Downloads/NavPlay"
        if (DownloadSettingsRepository.current.saveLocation == DownloadSaveLocation.PUBLIC_DOWNLOADS &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        ) {
            return "Downloads/NavPlay"
        }
        return resolveAndroidDownloadsDirectory(context).absolutePath
    }
}

internal fun resolveAndroidDownloadsDirectory(context: Context): File {
    val location = DownloadSettingsRepository.current.saveLocation
    if (location == DownloadSaveLocation.PUBLIC_DOWNLOADS) {
        val publicDir = runCatching {
            File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "NavPlay",
            )
        }.getOrNull()
        if (publicDir != null && (publicDir.isDirectory || publicDir.mkdirs()) && publicDir.canWrite()) {
            return publicDir
        }
    }
    return File(context.filesDir, "downloads").apply { mkdirs() }
}
