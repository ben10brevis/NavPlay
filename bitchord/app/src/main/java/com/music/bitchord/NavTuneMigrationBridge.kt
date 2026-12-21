package com.music.bitchord

import android.content.Context
import android.util.Log
import com.music.bitchord.auth.GoogleAccountSession
import com.music.bitchord.auth.YouTubeProfile
import com.music.bitchord.data.innertube.Innertube
import org.json.JSONObject
import java.io.File

/**
 * Versioned, idempotent migration from legacy NavTune storage into BitChord's
 * native stores. Backs up legacy JSON blobs before migrating so no user data
 * or downloaded files are ever lost.
 */
internal object NavTuneMigrationBridge {
    private const val TAG = "NavTuneMigration"
    private const val MIGRATION_PREFS = "navtune_bitchord_migration_v1"
    private const val KEY_MIGRATED_V1 = "migrated_v1"

    private const val LEGACY_STATE_PREFS = "navtune_user_state_prefs"
    private const val LEGACY_YT_PREFS = "navtune_ytmusic_auth"
    private const val LEGACY_DOWNLOADS_PREFS = "navtune_downloads_prefs"

    @Synchronized
    fun migrateIfNeeded(context: Context) {
        val appContext = context.applicationContext
        val migrationPrefs = appContext.getSharedPreferences(MIGRATION_PREFS, Context.MODE_PRIVATE)
        if (migrationPrefs.getBoolean(KEY_MIGRATED_V1, false)) return

        runCatching {
            backupLegacyPrefs(appContext)
            migrateYtMusicSession(appContext)
            migrationPrefs.edit().putBoolean(KEY_MIGRATED_V1, true).apply()
        }.onFailure { error ->
            Log.w(TAG, "Legacy NavTune migration failed safely; will retry next launch", error)
        }
    }

    private fun backupLegacyPrefs(context: Context) {
        val backupDir = File(context.filesDir, "navtune_migration_backup").apply { mkdirs() }
        val statePrefs = context.getSharedPreferences(LEGACY_STATE_PREFS, Context.MODE_PRIVATE)
        if (statePrefs.all.isNotEmpty()) {
            val json = JSONObject(statePrefs.all.mapValues { it.value?.toString() ?: "" }).toString(2)
            File(backupDir, "navtune_user_state_backup.json").writeText(json)
        }
        val dlPrefs = context.getSharedPreferences(LEGACY_DOWNLOADS_PREFS, Context.MODE_PRIVATE)
        dlPrefs.getString("downloads_index", null)?.let { raw ->
            File(backupDir, "navtune_downloads_backup.json").writeText(raw)
        }
    }

    private fun migrateYtMusicSession(context: Context) {
        val ytPrefs = context.getSharedPreferences(LEGACY_YT_PREFS, Context.MODE_PRIVATE)
        val legacyCookie = ytPrefs.getString("ytm_cookie", null)?.trim()
        if (legacyCookie.isNullOrEmpty()) return

        val authStore = BitChordRuntime.authStore
        if (!authStore.isSignedIn && authStore.cookie.isNullOrBlank()) {
            val legacySyncId = ytPrefs.getString("ytm_data_sync_id", null)
            val legacyName = ytPrefs.getString("ytm_account_name", null)?.takeIf { it.isNotBlank() } ?: "Personal"
            val profile = YouTubeProfile(
                profileId = "personal",
                name = legacyName,
                pageId = null,
                dataSyncId = legacySyncId,
                authUser = null,
                isBrandAccount = false,
            )
            authStore.cookie = legacyCookie
            authStore.upsertSession(
                GoogleAccountSession(
                    accountId = legacySyncId ?: "migrated_ytm",
                    cookie = legacyCookie,
                    profiles = listOf(profile),
                    activeProfileId = profile.profileId,
                ),
                activate = true,
            )
            Innertube.cookie = legacyCookie
        }
    }
}
