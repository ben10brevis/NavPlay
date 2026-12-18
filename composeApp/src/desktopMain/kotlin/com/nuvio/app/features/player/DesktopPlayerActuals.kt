package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import com.nuvio.app.core.storage.DesktopStorageSupport
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.util.Locale
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val PLAYER_STORE = "nuvio_player_settings"
private const val TRACK_STORE = "nuvio_player_track_prefs"
private const val FONT_STORE = "nuvio_subtitle_fonts"
private val playerJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal actual suspend fun computeVideoHash(
    url: String,
    headers: Map<String, String>,
): Pair<String, Long>? = null

internal actual object DeviceLanguagePreferences {
    actual fun preferredLanguageCodes(): List<String> =
        listOfNotNull(Locale.getDefault().language.takeIf { it.isNotBlank() })
}

internal actual fun applyExoPlayerNativeMemory(enabled: Boolean) = Unit
internal actual fun isExoNativeMemorySupported(): Boolean = false
internal actual fun exoNativeMemoryInfo(): ExoNativeMemoryInfo? = null
internal actual fun playbackCacheUsableSpaceBytes(): Long =
    DesktopStorageSupport.appDataDir.usableSpace.coerceAtLeast(0L)

internal actual fun playbackHeapBufferMaxMb(): Int =
    (Runtime.getRuntime().maxMemory() / (1024L * 1024L)).toInt().coerceAtLeast(256)

@Composable
actual fun LockPlayerToLandscape() = Unit

@Composable
actual fun FullscreenPlayerDialog(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    content()
}

@Composable
actual fun HidePlayerSystemBars() = Unit

@Composable
actual fun EnterImmersivePlayerMode(keepScreenAwake: Boolean) = Unit

@Composable
actual fun ManagePlayerPictureInPicture(
    isPlaying: Boolean,
    videoSize: IntSize,
) = Unit

@Composable
actual fun rememberIsInPictureInPicture(): Boolean = false

@Composable
internal actual fun rememberAudioOutputKey(enabled: Boolean): String? = "desktop_default"

@Composable
internal actual fun rememberPlatformPlayerGestureController(): PlayerGestureController? = null

actual object SubtitleCacheProvider {
    actual suspend fun cacheForExternalPlayer(subtitles: List<SubtitleInput>): List<SubtitleInput>? = subtitles
}

internal actual object SubtitleFontStorage {
    actual fun defaultFamily(): FontFamily = FontFamily.SansSerif
    actual fun read(name: String): ByteArray? {
        val f = File(File(DesktopStorageSupport.appDataDir, "fonts"), name)
        return if (f.isFile) runCatching { f.readBytes() }.getOrNull() else null
    }
    actual fun write(name: String, bytes: ByteArray) {
        val dir = File(DesktopStorageSupport.appDataDir, "fonts").apply { mkdirs() }
        File(dir, name).writeBytes(bytes)
    }
    actual fun remove(name: String) {
        runCatching { File(File(DesktopStorageSupport.appDataDir, "fonts"), name).delete() }
    }
    actual fun fontFamily(id: String): FontFamily? = null
}

@Composable
internal actual fun rememberSubtitleFontImporter(onResult: (Result<SubtitleFont>) -> Unit): () -> Unit = {
    val chooser = JFileChooser().apply {
        fileFilter = FileNameExtensionFilter("Font files (*.ttf, *.otf)", "ttf", "otf")
    }
    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        val file = chooser.selectedFile
        onResult(
            Result.success(
                SubtitleFont(
                    id = file.nameWithoutExtension,
                    name = file.nameWithoutExtension,
                ),
            ),
        )
    }
}

private data class DesktopExternalPlayerIntent(
    val request: ExternalPlayerPlaybackRequest,
    val playerId: String?,
)

@Composable
actual fun rememberExternalPlayerLauncher(
    onResult: (ExternalPlaybackResult?) -> Unit,
): (ExternalPlayerIntentResult.Success) -> Boolean = { success ->
    val ok = when (val intent = success.intent) {
        is DesktopExternalPlayerIntent ->
            ExternalPlayerPlatform.open(intent.request, intent.playerId) == ExternalPlayerOpenResult.Opened
        is ExternalPlayerPlaybackRequest ->
            ExternalPlayerPlatform.open(intent, null) == ExternalPlayerOpenResult.Opened
        is String -> launchDesktopExternalUrl(intent, emptyMap(), null)
        else -> false
    }
    onResult(null)
    ok
}

private data class DesktopExternalPlayerSpec(
    val id: String,
    val label: String,
    val exePaths: List<String>,
)

private val DESKTOP_EXTERNAL_PLAYERS = listOf(
    DesktopExternalPlayerSpec(
        id = "mpv",
        label = "mpv",
        exePaths = listOfNotNull(
            System.getenv("ProgramFiles")?.let { "$it\\mpv\\mpv.exe" },
            System.getenv("LOCALAPPDATA")?.let { "$it\\Programs\\mpv\\mpv.exe" },
            System.getenv("USERPROFILE")?.let { "$it\\scoop\\apps\\mpv\\current\\mpv.exe" },
        ),
    ),
    DesktopExternalPlayerSpec(
        id = "vlc",
        label = "VLC Media Player",
        exePaths = listOfNotNull(
            findWindowsVlcInstallDir()?.let { "$it\\vlc.exe" },
            System.getenv("ProgramFiles")?.let { "$it\\VideoLAN\\VLC\\vlc.exe" },
            System.getenv("ProgramFiles(x86)")?.let { "$it\\VideoLAN\\VLC\\vlc.exe" },
        ),
    ),
    DesktopExternalPlayerSpec(
        id = "potplayer",
        label = "PotPlayer",
        exePaths = listOfNotNull(
            System.getenv("ProgramFiles")?.let { "$it\\DAUM\\PotPlayer\\PotPlayerMini64.exe" },
            System.getenv("ProgramFiles(x86)")?.let { "$it\\DAUM\\PotPlayer\\PotPlayerMini.exe" },
        ),
    ),
    DesktopExternalPlayerSpec(
        id = "mpchc",
        label = "MPC-HC",
        exePaths = listOfNotNull(
            System.getenv("ProgramFiles")?.let { "$it\\MPC-HC\\mpc-hc64.exe" },
            System.getenv("ProgramFiles(x86)")?.let { "$it\\MPC-HC\\mpc-hc.exe" },
        ),
    ),
)

private fun findDesktopPlayerExecutable(playerId: String?): Pair<String, File>? {
    val ordered = if (playerId != null) {
        DESKTOP_EXTERNAL_PLAYERS.filter { it.id == playerId } +
            DESKTOP_EXTERNAL_PLAYERS.filter { it.id != playerId }
    } else {
        DESKTOP_EXTERNAL_PLAYERS
    }
    for (spec in ordered) {
        val exe = spec.exePaths.map(::File).firstOrNull { it.isFile }
        if (exe != null) return spec.id to exe
    }
    return null
}

private fun launchDesktopExternalUrl(
    sourceUrl: String,
    headers: Map<String, String>,
    playerId: String?,
): Boolean {
    val found = findDesktopPlayerExecutable(playerId)
    if (found != null) {
        val (id, exe) = found
        val resolvedTarget = resolveDesktopMediaSourceMrl(sourceUrl)
        val args = buildList {
            add(exe.absolutePath)
            if (id == "mpv") {
                headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value?.let {
                    add("--user-agent=$it")
                }
                headers.entries.firstOrNull { it.key.equals("Referer", true) }?.value?.let {
                    add("--referrer=$it")
                }
            } else if (id == "vlc") {
                headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value?.let {
                    add("--http-user-agent=$it")
                }
                headers.entries.firstOrNull { it.key.equals("Referer", true) }?.value?.let {
                    add("--http-referrer=$it")
                }
            }
            add(resolvedTarget)
        }
        return runCatching {
            ProcessBuilder(args).start()
            true
        }.getOrDefault(false)
    }
    return runCatching {
        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().browse(URI(sourceUrl))
            true
        } else false
    }.getOrDefault(false)
}

internal actual object ExternalPlayerPlatform {
    actual fun defaultPlayerId(): String? = findDesktopPlayerExecutable(null)?.first

    actual fun availablePlayers(): List<ExternalPlayerApp> =
        DESKTOP_EXTERNAL_PLAYERS.mapNotNull { spec ->
            val installed = spec.exePaths.any { File(it).isFile }
            if (installed) ExternalPlayerApp(id = spec.id, name = spec.label) else null
        }

    actual fun open(request: ExternalPlayerPlaybackRequest, playerId: String?): ExternalPlayerOpenResult {
        val ok = launchDesktopExternalUrl(request.sourceUrl, request.sourceHeaders, playerId)
        return if (ok) ExternalPlayerOpenResult.Opened else ExternalPlayerOpenResult.Failed
    }

    actual fun buildIntent(request: ExternalPlayerPlaybackRequest, playerId: String?): ExternalPlayerIntentResult =
        ExternalPlayerIntentResult.Success(DesktopExternalPlayerIntent(request, playerId))
}

internal actual object PlayerTrackPreferenceStorage {
    actual fun load(contentId: String): PersistedPlayerTrackPreference? {
        val raw = DesktopStorageSupport.getString(TRACK_STORE, "c_${DesktopStorageSupport.sha256Hex(contentId)}")
            ?: return null
        return runCatching { playerJson.decodeFromString<PersistedTrackDto>(raw).toModel() }.getOrNull()
    }

    actual fun save(contentId: String, preference: PersistedPlayerTrackPreference) {
        val encoded = playerJson.encodeToString(PersistedTrackDto.fromModel(preference))
        DesktopStorageSupport.putString(TRACK_STORE, "c_${DesktopStorageSupport.sha256Hex(contentId)}", encoded)
    }

    actual fun loadSubtitleDelayMs(videoId: String): Int? =
        DesktopStorageSupport.getString(TRACK_STORE, "sub_delay_${DesktopStorageSupport.sha256Hex(videoId)}")?.toIntOrNull()

    actual fun saveSubtitleDelayMs(videoId: String, delayMs: Int) =
        DesktopStorageSupport.putString(TRACK_STORE, "sub_delay_${DesktopStorageSupport.sha256Hex(videoId)}", delayMs.toString())

    actual fun loadAudioDelayMs(audioOutputKey: String): Int? =
        DesktopStorageSupport.getString(TRACK_STORE, "aud_delay_${DesktopStorageSupport.sha256Hex(audioOutputKey)}")?.toIntOrNull()

    actual fun saveAudioDelayMs(audioOutputKey: String, delayMs: Int) =
        DesktopStorageSupport.putString(TRACK_STORE, "aud_delay_${DesktopStorageSupport.sha256Hex(audioOutputKey)}", delayMs.toString())

    @kotlinx.serialization.Serializable
    private data class PersistedTrackDto(
        val subtitleType: String? = null,
        val subtitleLanguage: String? = null,
        val subtitleName: String? = null,
        val subtitleTrackId: String? = null,
        val addonSubtitleId: String? = null,
        val addonSubtitleUrl: String? = null,
        val addonSubtitleAddonName: String? = null,
        val audioLanguage: String? = null,
        val audioName: String? = null,
        val audioTrackId: String? = null,
        val subtitleIsForced: Boolean? = null,
    ) {
        fun toModel() = PersistedPlayerTrackPreference(
            subtitleType, subtitleLanguage, subtitleName, subtitleTrackId,
            addonSubtitleId, addonSubtitleUrl, addonSubtitleAddonName,
            audioLanguage, audioName, audioTrackId, subtitleIsForced,
        )

        companion object {
            fun fromModel(p: PersistedPlayerTrackPreference) = PersistedTrackDto(
                p.subtitleType, p.subtitleLanguage, p.subtitleName, p.subtitleTrackId,
                p.addonSubtitleId, p.addonSubtitleUrl, p.addonSubtitleAddonName,
                p.audioLanguage, p.audioName, p.audioTrackId, p.subtitleIsForced,
            )
        }
    }
}

internal actual object PlayerSettingsStorage {
    private fun str(k: String): String? = DesktopStorageSupport.getString(PLAYER_STORE, k)
    private fun putStr(k: String, v: String?) = DesktopStorageSupport.putString(PLAYER_STORE, k, v)
    private fun bool(k: String): Boolean? = str(k)?.toBooleanStrictOrNull()
    private fun putBool(k: String, v: Boolean) = putStr(k, v.toString())
    private fun intVal(k: String): Int? = str(k)?.toIntOrNull()
    private fun putInt(k: String, v: Int) = putStr(k, v.toString())
    private fun floatVal(k: String): Float? = str(k)?.toFloatOrNull()
    private fun putFloat(k: String, v: Float) = putStr(k, v.toString())
    private fun setVal(k: String): Set<String>? = str(k)?.let { runCatching { playerJson.decodeFromString<Set<String>>(it) }.getOrNull() }
    private fun putSet(k: String, v: Set<String>) = putStr(k, playerJson.encodeToString(v))

    actual fun loadPendingExternalPlayback(): String? = str("pending_external_playback")
    actual fun savePendingExternalPlayback(value: String?) = putStr("pending_external_playback", value)
    actual fun loadPlaybackBrightness(): Float? = floatVal("playback_brightness")
    actual fun savePlaybackBrightness(level: Float) = putFloat("playback_brightness", level)
    actual fun loadUseLegacyPlayerLayout(): Boolean? = bool("use_legacy_player_layout")
    actual fun saveUseLegacyPlayerLayout(enabled: Boolean) = putBool("use_legacy_player_layout", enabled)
    actual fun loadShowLoadingOverlay(): Boolean? = bool("show_loading_overlay")
    actual fun saveShowLoadingOverlay(enabled: Boolean) = putBool("show_loading_overlay", enabled)
    actual fun loadAutoSwitchPlaybackEngineOnError(): Boolean? = bool("auto_switch_engine")
    actual fun saveAutoSwitchPlaybackEngineOnError(enabled: Boolean) = putBool("auto_switch_engine", enabled)
    actual fun loadStreamAutoPlayFallbackOnFailure(): Boolean? = bool("autoplay_fallback")
    actual fun saveStreamAutoPlayFallbackOnFailure(enabled: Boolean) = putBool("autoplay_fallback", enabled)
    actual fun loadStreamAutoPlayFallbackMaxSources(): Int? = intVal("autoplay_fallback_max")
    actual fun saveStreamAutoPlayFallbackMaxSources(count: Int) = putInt("autoplay_fallback_max", count)
    actual fun loadStreamAutoPlayFallbackStartupTimeoutSeconds(): Int? = intVal("autoplay_fallback_timeout")
    actual fun saveStreamAutoPlayFallbackStartupTimeoutSeconds(seconds: Int) = putInt("autoplay_fallback_timeout", seconds)
    actual fun loadShowPlayerLoadingStatus(): Boolean? = bool("show_loading_status")
    actual fun saveShowPlayerLoadingStatus(enabled: Boolean) = putBool("show_loading_status", enabled)
    actual fun loadPauseOverlayEnabled(): Boolean? = bool("pause_overlay")
    actual fun savePauseOverlayEnabled(enabled: Boolean) = putBool("pause_overlay", enabled)
    actual fun loadShowParentalGuide(): Boolean? = bool("show_parental_guide")
    actual fun saveShowParentalGuide(enabled: Boolean) = putBool("show_parental_guide", enabled)
    actual fun loadResizeMode(): String? = str("resize_mode")
    actual fun saveResizeMode(mode: String) = putStr("resize_mode", mode)
    actual fun loadHoldToSpeedEnabled(): Boolean? = bool("hold_to_speed")
    actual fun saveHoldToSpeedEnabled(enabled: Boolean) = putBool("hold_to_speed", enabled)
    actual fun loadHoldToSpeedValue(): Float? = floatVal("hold_to_speed_val")
    actual fun saveHoldToSpeedValue(speed: Float) = putFloat("hold_to_speed_val", speed)
    actual fun loadTouchGesturesEnabled(): Boolean? = bool("touch_gestures")
    actual fun saveTouchGesturesEnabled(enabled: Boolean) = putBool("touch_gestures", enabled)
    actual fun loadExternalPlayerEnabled(): Boolean? = bool("external_player")
    actual fun saveExternalPlayerEnabled(enabled: Boolean) = putBool("external_player", enabled)
    actual fun loadExternalPlayerForwardSubtitles(): Boolean? = bool("external_forward_subs")
    actual fun saveExternalPlayerForwardSubtitles(enabled: Boolean) = putBool("external_forward_subs", enabled)
    actual fun loadExternalPlayerSendSkipSegments(): Boolean? = bool("external_send_skips")
    actual fun saveExternalPlayerSendSkipSegments(enabled: Boolean) = putBool("external_send_skips", enabled)
    actual fun loadExternalPlayerId(): String? = str("external_player_id")
    actual fun saveExternalPlayerId(playerId: String?) = putStr("external_player_id", playerId)
    actual fun loadPreferredAudioLanguage(): String? = str("pref_audio_lang")
    actual fun savePreferredAudioLanguage(language: String) = putStr("pref_audio_lang", language)
    actual fun loadSecondaryPreferredAudioLanguage(): String? = str("sec_pref_audio_lang")
    actual fun saveSecondaryPreferredAudioLanguage(language: String?) = putStr("sec_pref_audio_lang", language)
    actual fun loadPreferredSubtitleLanguage(): String? = str("pref_sub_lang")
    actual fun savePreferredSubtitleLanguage(language: String) = putStr("pref_sub_lang", language)
    actual fun loadSecondaryPreferredSubtitleLanguage(): String? = str("sec_pref_sub_lang")
    actual fun saveSecondaryPreferredSubtitleLanguage(language: String?) = putStr("sec_pref_sub_lang", language)
    actual fun loadSubtitleTextColor(): String? = str("sub_text_color")
    actual fun saveSubtitleTextColor(colorHex: String) = putStr("sub_text_color", colorHex)
    actual fun loadSubtitleBackgroundColor(): String? = str("sub_bg_color")
    actual fun saveSubtitleBackgroundColor(colorHex: String) = putStr("sub_bg_color", colorHex)
    actual fun loadSubtitleAppearance(): String? = str("sub_appearance")
    actual fun saveSubtitleAppearance(value: String) = putStr("sub_appearance", value)
    actual fun loadAssSubtitleStyle(): String? = str("ass_sub_style")
    actual fun saveAssSubtitleStyle(value: String) = putStr("ass_sub_style", value)
    actual fun loadSubtitleOutlineColor(): String? = str("sub_outline_color")
    actual fun saveSubtitleOutlineColor(colorHex: String) = putStr("sub_outline_color", colorHex)
    actual fun loadSubtitleOutlineEnabled(): Boolean? = bool("sub_outline_enabled")
    actual fun saveSubtitleOutlineEnabled(enabled: Boolean) = putBool("sub_outline_enabled", enabled)
    actual fun loadSubtitleOutlineWidth(): Int? = intVal("sub_outline_width")
    actual fun saveSubtitleOutlineWidth(width: Int) = putInt("sub_outline_width", width)
    actual fun loadSubtitleBold(): Boolean? = bool("sub_bold")
    actual fun saveSubtitleBold(enabled: Boolean) = putBool("sub_bold", enabled)
    actual fun loadSubtitleFontSizeSp(): Int? = intVal("sub_font_size")
    actual fun saveSubtitleFontSizeSp(fontSizeSp: Int) = putInt("sub_font_size", fontSizeSp)
    actual fun loadSubtitleBottomOffset(): Int? = intVal("sub_bottom_offset")
    actual fun saveSubtitleBottomOffset(bottomOffset: Int) = putInt("sub_bottom_offset", bottomOffset)
    actual fun loadSubtitleStripSdh(): Boolean? = bool("sub_strip_sdh")
    actual fun saveSubtitleStripSdh(enabled: Boolean) = putBool("sub_strip_sdh", enabled)
    actual fun loadSubtitleUseForcedSubtitles(): Boolean? = bool("sub_forced")
    actual fun saveSubtitleUseForcedSubtitles(enabled: Boolean) = putBool("sub_forced", enabled)
    actual fun loadSubtitleShowOnlyPreferredLanguages(): Boolean? = bool("sub_only_pref")
    actual fun saveSubtitleShowOnlyPreferredLanguages(enabled: Boolean) = putBool("sub_only_pref", enabled)
    actual fun loadStreamReuseLastLinkEnabled(): Boolean? = bool("reuse_last_link")
    actual fun saveStreamReuseLastLinkEnabled(enabled: Boolean) = putBool("reuse_last_link", enabled)
    actual fun loadStreamReuseLastLinkCacheHours(): Int? = intVal("reuse_last_link_hours")
    actual fun saveStreamReuseLastLinkCacheHours(hours: Int) = putInt("reuse_last_link_hours", hours)
    actual fun loadAndroidPlaybackEngine(): String? = str("android_playback_engine")
    actual fun saveAndroidPlaybackEngine(engine: String) = putStr("android_playback_engine", engine)
    actual fun loadAndroidLibmpvVideoOutput(): String? = str("libmpv_vo")
    actual fun saveAndroidLibmpvVideoOutput(output: String) = putStr("libmpv_vo", output)
    actual fun loadAndroidLibmpvHardwareDecodingEnabled(): Boolean? = bool("libmpv_hwdec")
    actual fun saveAndroidLibmpvHardwareDecodingEnabled(enabled: Boolean) = putBool("libmpv_hwdec", enabled)
    actual fun loadAndroidLibmpvYuv420pEnabled(): Boolean? = bool("libmpv_yuv420p")
    actual fun loadAndroidExoChaptersEnabled(): Boolean? = bool("exo_chapters")
    actual fun loadChapterTitleEnabled(): Boolean? = bool("chapter_title")
    actual fun saveAndroidLibmpvYuv420pEnabled(enabled: Boolean) = putBool("libmpv_yuv420p", enabled)
    actual fun saveAndroidExoChaptersEnabled(enabled: Boolean) = putBool("exo_chapters", enabled)
    actual fun saveChapterTitleEnabled(enabled: Boolean) = putBool("chapter_title", enabled)
    actual fun loadRememberAudioDelayPerDevice(): Boolean? = bool("remember_audio_delay")
    actual fun saveRememberAudioDelayPerDevice(enabled: Boolean) = putBool("remember_audio_delay", enabled)
    actual fun loadPersistAudioAmplification(): Boolean? = bool("persist_audio_amp")
    actual fun savePersistAudioAmplification(enabled: Boolean) = putBool("persist_audio_amp", enabled)
    actual fun loadAudioAmplificationDb(): Int? = intVal("audio_amp_db")
    actual fun saveAudioAmplificationDb(db: Int) = putInt("audio_amp_db", db)
    actual fun loadDownmixEnabled(): Boolean? = bool("downmix_enabled")
    actual fun saveDownmixEnabled(enabled: Boolean) = putBool("downmix_enabled", enabled)
    actual fun loadAudioOutputChannels(): String? = str("audio_output_channels")
    actual fun saveAudioOutputChannels(value: String) = putStr("audio_output_channels", value)
    actual fun loadMaintainOriginalAudioOnDownmix(): Boolean? = bool("maintain_orig_audio")
    actual fun saveMaintainOriginalAudioOnDownmix(enabled: Boolean) = putBool("maintain_orig_audio", enabled)
    actual fun loadCenterMixLevelDb(): Int? = intVal("center_mix_db")
    actual fun saveCenterMixLevelDb(db: Int) = putInt("center_mix_db", db)
    actual fun loadNightMode(): String? = str("night_mode")
    actual fun saveNightMode(value: String) = putStr("night_mode", value)
    actual fun loadDecoderPriority(): Int? = intVal("decoder_priority")
    actual fun saveDecoderPriority(priority: Int) = putInt("decoder_priority", priority)
    actual fun loadMapDV7ToHevc(): Boolean? = bool("map_dv7_hevc")
    actual fun saveMapDV7ToHevc(enabled: Boolean) = putBool("map_dv7_hevc", enabled)
    actual fun loadTunnelingEnabled(): Boolean? = bool("tunneling")
    actual fun saveTunnelingEnabled(enabled: Boolean) = putBool("tunneling", enabled)
    actual fun loadExoNativeMemoryEnabled(): Boolean? = bool("exo_native_mem")
    actual fun saveExoNativeMemoryEnabled(enabled: Boolean) = putBool("exo_native_mem", enabled)
    actual fun loadVodCacheEnabled(): Boolean? = bool("vod_cache")
    actual fun saveVodCacheEnabled(enabled: Boolean) = putBool("vod_cache", enabled)
    actual fun loadVodCacheSizeMode(): String? = str("vod_cache_mode")
    actual fun saveVodCacheSizeMode(mode: String) = putStr("vod_cache_mode", mode)
    actual fun loadVodCacheSizeMb(): Int? = intVal("vod_cache_mb")
    actual fun saveVodCacheSizeMb(sizeMb: Int) = putInt("vod_cache_mb", sizeMb)
    actual fun loadBufferEngineEnabled(): Boolean? = bool("buffer_engine")
    actual fun saveBufferEngineEnabled(enabled: Boolean) = putBool("buffer_engine", enabled)
    actual fun loadMinBufferMs(): Int? = intVal("min_buffer_ms")
    actual fun saveMinBufferMs(value: Int) = putInt("min_buffer_ms", value)
    actual fun loadMaxBufferMs(): Int? = intVal("max_buffer_ms")
    actual fun saveMaxBufferMs(value: Int) = putInt("max_buffer_ms", value)
    actual fun loadBufferForPlaybackMs(): Int? = intVal("buf_playback_ms")
    actual fun saveBufferForPlaybackMs(value: Int) = putInt("buf_playback_ms", value)
    actual fun loadBufferForPlaybackAfterRebufferMs(): Int? = intVal("buf_rebuffer_ms")
    actual fun saveBufferForPlaybackAfterRebufferMs(value: Int) = putInt("buf_rebuffer_ms", value)
    actual fun loadBackBufferDurationMs(): Int? = intVal("back_buf_ms")
    actual fun saveBackBufferDurationMs(value: Int) = putInt("back_buf_ms", value)
    actual fun loadTargetBufferSizeMb(): Int? = intVal("target_buf_mb")
    actual fun saveTargetBufferSizeMb(value: Int) = putInt("target_buf_mb", value)
    actual fun loadStreamAutoPlayMode(): String? = str("autoplay_mode")
    actual fun saveStreamAutoPlayMode(mode: String) = putStr("autoplay_mode", mode)
    actual fun loadStreamAutoPlayPreferredQuality(): String? = str("autoplay_quality")
    actual fun saveStreamAutoPlayPreferredQuality(quality: String) = putStr("autoplay_quality", quality)
    actual fun loadStreamAutoPlaySource(): String? = str("autoplay_source")
    actual fun saveStreamAutoPlaySource(source: String) = putStr("autoplay_source", source)
    actual fun loadStreamAutoPlaySelectedAddons(): Set<String>? = setVal("autoplay_addons")
    actual fun saveStreamAutoPlaySelectedAddons(addons: Set<String>) = putSet("autoplay_addons", addons)
    actual fun loadStreamAutoPlaySelectedPlugins(): Set<String>? = setVal("autoplay_plugins")
    actual fun saveStreamAutoPlaySelectedPlugins(plugins: Set<String>) = putSet("autoplay_plugins", plugins)
    actual fun loadStreamAutoPlayRegex(): String? = str("autoplay_regex")
    actual fun saveStreamAutoPlayRegex(regex: String) = putStr("autoplay_regex", regex)
    actual fun loadStreamAutoPlayTimeoutSeconds(): Int? = intVal("autoplay_timeout")
    actual fun saveStreamAutoPlayTimeoutSeconds(seconds: Int) = putInt("autoplay_timeout", seconds)
    actual fun loadSkipIntroEnabled(): Boolean? = bool("skip_intro")
    actual fun loadAutoSkipMovieCredits(): Boolean? = bool("autoskip_credits")
    actual fun loadAutoSkipSegmentTypes(): Set<String>? = setVal("autoskip_types")
    actual fun saveAutoSkipSegmentTypes(types: Set<String>) = putSet("autoskip_types", types)
    actual fun saveAutoSkipMovieCredits(enabled: Boolean) = putBool("autoskip_credits", enabled)
    actual fun loadAutoSkipPostCredits(): Boolean? = bool("autoskip_postcredits")
    actual fun saveAutoSkipPostCredits(enabled: Boolean) = putBool("autoskip_postcredits", enabled)
    actual fun saveSkipIntroEnabled(enabled: Boolean) = putBool("skip_intro", enabled)
    actual fun loadAnimeSkipEnabled(): Boolean? = bool("anime_skip")
    actual fun saveAnimeSkipEnabled(enabled: Boolean) = putBool("anime_skip", enabled)
    actual fun loadAnimeSkipClientId(): String? = str("anime_skip_id")
    actual fun saveAnimeSkipClientId(clientId: String) = putStr("anime_skip_id", clientId)
    actual fun loadIntroDbApiKey(): String? = str("introdb_key")
    actual fun saveIntroDbApiKey(apiKey: String) = putStr("introdb_key", apiKey)
    actual fun loadIntroSubmitEnabled(): Boolean? = bool("intro_submit")
    actual fun saveIntroSubmitEnabled(enabled: Boolean) = putBool("intro_submit", enabled)
    actual fun loadStreamAutoPlayNextEpisodeEnabled(): Boolean? = bool("autoplay_next_ep")
    actual fun saveStreamAutoPlayNextEpisodeEnabled(enabled: Boolean) = putBool("autoplay_next_ep", enabled)
    actual fun loadStreamAutoPlayNextEpisodeFallbackEnabled(): Boolean? = bool("autoplay_next_ep_fallback")
    actual fun saveStreamAutoPlayNextEpisodeFallbackEnabled(enabled: Boolean) = putBool("autoplay_next_ep_fallback", enabled)
    actual fun loadStreamAutoPlayPreferBingeGroup(): Boolean? = bool("prefer_binge")
    actual fun saveStreamAutoPlayPreferBingeGroup(enabled: Boolean) = putBool("prefer_binge", enabled)
    actual fun loadStreamAutoPlayReuseBingeGroup(): Boolean? = bool("reuse_binge")
    actual fun saveStreamAutoPlayReuseBingeGroup(enabled: Boolean) = putBool("reuse_binge", enabled)
    actual fun loadNextEpisodeThresholdMode(): String? = str("next_ep_threshold_mode")
    actual fun saveNextEpisodeThresholdMode(mode: String) = putStr("next_ep_threshold_mode", mode)
    actual fun loadNextEpisodeThresholdPercent(): Float? = floatVal("next_ep_threshold_pct")
    actual fun saveNextEpisodeThresholdPercent(percent: Float) = putFloat("next_ep_threshold_pct", percent)
    actual fun loadNextEpisodeThresholdMinutesBeforeEnd(): Float? = floatVal("next_ep_threshold_min")
    actual fun saveNextEpisodeThresholdMinutesBeforeEnd(minutes: Float) = putFloat("next_ep_threshold_min", minutes)
    actual fun loadPreloadNextEpisodeSources(): Boolean? = bool("preload_next_ep")
    actual fun savePreloadNextEpisodeSources(enabled: Boolean) = putBool("preload_next_ep", enabled)
    actual fun loadStillWatchingEnabled(): Boolean? = bool("still_watching")
    actual fun saveStillWatchingEnabled(enabled: Boolean) = putBool("still_watching", enabled)
    actual fun loadStillWatchingEpisodeThreshold(): Int? = intVal("still_watching_thresh")
    actual fun saveStillWatchingEpisodeThreshold(threshold: Int) = putInt("still_watching_thresh", threshold)
    actual fun loadUseLibass(): Boolean? = bool("use_libass")
    actual fun saveUseLibass(enabled: Boolean) = putBool("use_libass", enabled)
    actual fun loadLibassRenderType(): String? = str("libass_type")
    actual fun saveLibassRenderType(renderType: String) = putStr("libass_type", renderType)
    actual fun loadLibassRenderScale(): String? = str("libass_scale")
    actual fun saveLibassRenderScale(scale: String) = putStr("libass_scale", scale)
    actual fun loadLibassRenderMode(): String? = str("libass_mode")
    actual fun saveLibassRenderMode(mode: String) = putStr("libass_mode", mode)
    actual fun loadIosVideoOutputPreset(): String? = str("ios_vo")
    actual fun saveIosVideoOutputPreset(preset: String) = putStr("ios_vo", preset)
    actual fun loadIosToneMappingMode(): String? = str("ios_tm")
    actual fun saveIosToneMappingMode(mode: String) = putStr("ios_tm", mode)
    actual fun loadIosTargetPrimaries(): String? = str("ios_primaries")
    actual fun saveIosTargetPrimaries(primaries: String) = putStr("ios_primaries", primaries)
    actual fun loadIosTargetTransfer(): String? = str("ios_transfer")
    actual fun saveIosTargetTransfer(transfer: String) = putStr("ios_transfer", transfer)
    actual fun loadIosHardwareDecoderMode(): String? = str("ios_hwdec")
    actual fun saveIosHardwareDecoderMode(mode: String) = putStr("ios_hwdec", mode)
    actual fun loadIosAudioOutputMode(): String? = str("ios_audio")
    actual fun saveIosAudioOutputMode(mode: String) = putStr("ios_audio", mode)
    actual fun loadIosExtendedDynamicRangeEnabled(): Boolean? = bool("ios_edr")
    actual fun saveIosExtendedDynamicRangeEnabled(enabled: Boolean) = putBool("ios_edr", enabled)
    actual fun loadIosTargetColorspaceHintEnabled(): Boolean? = bool("ios_cs_hint")
    actual fun saveIosTargetColorspaceHintEnabled(enabled: Boolean) = putBool("ios_cs_hint", enabled)
    actual fun loadIosHdrComputePeakEnabled(): Boolean? = bool("ios_hdr_peak")
    actual fun saveIosHdrComputePeakEnabled(enabled: Boolean) = putBool("ios_hdr_peak", enabled)
    actual fun loadIosDebandEnabled(): Boolean? = bool("ios_deband")
    actual fun saveIosDebandEnabled(enabled: Boolean) = putBool("ios_deband", enabled)
    actual fun loadIosInterpolationEnabled(): Boolean? = bool("ios_interp")
    actual fun saveIosInterpolationEnabled(enabled: Boolean) = putBool("ios_interp", enabled)
    actual fun loadIosBrightness(): Int? = intVal("ios_brightness")
    actual fun saveIosBrightness(value: Int) = putInt("ios_brightness", value)
    actual fun loadIosContrast(): Int? = intVal("ios_contrast")
    actual fun saveIosContrast(value: Int) = putInt("ios_contrast", value)
    actual fun loadIosSaturation(): Int? = intVal("ios_saturation")
    actual fun saveIosSaturation(value: Int) = putInt("ios_saturation", value)
    actual fun loadIosGamma(): Int? = intVal("ios_gamma")
    actual fun saveIosGamma(value: Int) = putInt("ios_gamma", value)

    actual fun exportToSyncPayload(): JsonObject = buildJsonObject {
        DesktopStorageSupport.loadProperties(PLAYER_STORE).forEach { (k, v) ->
            put(k.toString(), JsonPrimitive(v.toString()))
        }
    }

    actual fun replaceFromSyncPayload(payload: JsonObject) {
        DesktopStorageSupport.updateProperties(PLAYER_STORE) { props ->
            props.clear()
            payload.forEach { (k, v) -> props.setProperty(k, v.jsonPrimitive.content) }
        }
    }
}
