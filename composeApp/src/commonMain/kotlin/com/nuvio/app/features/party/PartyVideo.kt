package com.nuvio.app.features.party

import androidx.compose.ui.graphics.ImageBitmap
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.TimeMark
import kotlin.time.TimeSource

data class PartyVideoUiState(
    val supported: Boolean = PartyVideoPlatform.supported,
    val camEnabled: Boolean = false,
    val showSelfOnScreen: Boolean = true,
    val cinemaAutoFade: Boolean = true,
    val permissionDenied: Boolean = false,
    val selfFrame: ImageBitmap? = null,
    val remoteFrames: Map<String, ImageBitmap> = emptyMap(),
    val remoteCamActiveMemberIds: Set<String> = emptySet(),
)

internal sealed interface PartyVideoPacket {
    val memberId: String
    val seq: Long

    data class Frame(
        override val memberId: String,
        override val seq: Long,
        val jpegBytes: ByteArray,
    ) : PartyVideoPacket

    data class CameraOff(
        override val memberId: String,
        override val seq: Long,
    ) : PartyVideoPacket
}

@OptIn(ExperimentalEncodingApi::class)
internal object PartyVideoCodec {
    const val MIN_FRAME_INTERVAL_MS = 220L
    const val MAX_PACKET_BYTES = 28_000

    fun encodeFramePayload(memberId: String, seq: Long, jpegBytes: ByteArray): JsonObject = buildJsonObject {
        put("m", memberId)
        put("s", seq)
        put("on", true)
        put("v", Base64.encode(jpegBytes))
    }

    fun encodeCameraOffPayload(memberId: String, seq: Long): JsonObject = buildJsonObject {
        put("m", memberId)
        put("s", seq)
        put("on", false)
    }

    fun decodePayload(payload: JsonObject): PartyVideoPacket? {
        val memberId = (payload["m"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val seq = (payload["s"] as? JsonPrimitive)?.longOrNull ?: 0L
        val on = (payload["on"] as? JsonPrimitive)?.booleanOrNull ?: true
        if (!on) {
            return PartyVideoPacket.CameraOff(memberId = memberId, seq = seq)
        }
        val encoded = (payload["v"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val bytes = runCatching { Base64.decode(encoded) }.getOrNull()?.takeIf {
            it.isNotEmpty() && it.size <= MAX_PACKET_BYTES
        } ?: return null
        return PartyVideoPacket.Frame(memberId = memberId, seq = seq, jpegBytes = bytes)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
object PartyVideo {
    private val log = Logger.withTag("PartyVideo")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val clock = TimeSource.Monotonic

    private val _state = MutableStateFlow(PartyVideoUiState(supported = PartyVideoPlatform.supported))
    val state: StateFlow<PartyVideoUiState> = _state.asStateFlow()

    private var activePartyId: String? = null
    private var activeMemberId: String? = null
    private var videoSeq = 0L
    private var lastSentMark: TimeMark? = null
    private var decayJob: Job? = null
    private val remoteMarks = mutableMapOf<String, TimeMark>()
    private val lastRemoteSeq = mutableMapOf<String, Long>()

    fun toggleCamera() {
        if (!PartyVideoPlatform.supported) return
        if (_state.value.camEnabled) {
            disableCamera()
            return
        }
        if (PartyVideoPlatform.hasPermission()) {
            enableCameraInternal()
        } else {
            PartyVideoPlatform.requestPermission { granted ->
                scope.launch {
                    if (granted) {
                        _state.update { it.copy(permissionDenied = false) }
                        enableCameraInternal()
                    } else {
                        _state.update { it.copy(permissionDenied = true, camEnabled = false) }
                    }
                }
            }
        }
    }

    fun setShowSelfOnScreen(enabled: Boolean) {
        _state.update { it.copy(showSelfOnScreen = enabled) }
    }

    fun setCinemaAutoFade(enabled: Boolean) {
        _state.update { it.copy(cinemaAutoFade = enabled) }
    }

    internal fun start(partyId: String, memberId: String) {
        scope.launch {
            if (activePartyId == partyId && activeMemberId == memberId) return@launch
            stopInternal()
            activePartyId = partyId
            activeMemberId = memberId
            _state.update { it.copy(supported = PartyVideoPlatform.supported) }
            startRemoteDecay()
            if (PartyVideoPlatform.supported && PartyVideoPlatform.hasPermission()) {
                enableCameraInternal()
            } else if (PartyVideoPlatform.supported && PartyVoicePlatform.hasPermission()) {
                // Only request camera immediately if mic permission isn't currently prompting.
                ensureDefaultCameraEnabled()
            }
        }
    }

    internal fun ensureDefaultCameraEnabled() {
        scope.launch {
            if (activePartyId == null || _state.value.camEnabled || !PartyVideoPlatform.supported) return@launch
            if (PartyVideoPlatform.hasPermission()) {
                enableCameraInternal()
            } else {
                val partyId = activePartyId
                PartyVideoPlatform.requestPermission { granted ->
                    scope.launch {
                        if (activePartyId == partyId && granted) {
                            _state.update { it.copy(permissionDenied = false) }
                            enableCameraInternal()
                        } else if (activePartyId == partyId) {
                            _state.update { it.copy(permissionDenied = true, camEnabled = false) }
                        }
                    }
                }
            }
        }
    }

    internal fun stop() {
        scope.launch { stopInternal() }
    }

    internal fun removeMember(memberId: String) {
        scope.launch {
            remoteMarks.remove(memberId)
            lastRemoteSeq.remove(memberId)
            _state.update { current ->
                current.copy(
                    remoteFrames = current.remoteFrames - memberId,
                    remoteCamActiveMemberIds = current.remoteCamActiveMemberIds - memberId,
                )
            }
        }
    }

    internal fun receive(payload: JsonObject) {
        val partyId = activePartyId ?: return
        val selfId = activeMemberId ?: return
        val packet = PartyVideoCodec.decodePayload(payload) ?: return
        if (packet.memberId == selfId) return

        when (packet) {
            is PartyVideoPacket.CameraOff -> {
                scope.launch {
                    if (activePartyId != partyId) return@launch
                    val prevSeq = lastRemoteSeq[packet.memberId] ?: -1L
                    if (packet.seq in 1..prevSeq) return@launch
                    lastRemoteSeq[packet.memberId] = packet.seq
                    remoteMarks.remove(packet.memberId)
                    _state.update { current ->
                        current.copy(
                            remoteFrames = current.remoteFrames - packet.memberId,
                            remoteCamActiveMemberIds = current.remoteCamActiveMemberIds - packet.memberId,
                        )
                    }
                }
            }
            is PartyVideoPacket.Frame -> {
                scope.launch(Dispatchers.Default) {
                    if (activePartyId != partyId) return@launch
                    val bitmap = PartyVideoPlatform.decodeImage(packet.jpegBytes) ?: return@launch
                    val prevSeq = lastRemoteSeq[packet.memberId] ?: -1L
                    if (packet.seq in 1..prevSeq) return@launch
                    lastRemoteSeq[packet.memberId] = packet.seq
                    remoteMarks[packet.memberId] = clock.markNow()
                    _state.update { current ->
                        current.copy(
                            remoteFrames = current.remoteFrames + (packet.memberId to bitmap),
                            remoteCamActiveMemberIds = current.remoteCamActiveMemberIds + packet.memberId,
                        )
                    }
                }
            }
        }
    }

    private fun enableCameraInternal() {
        scope.launch {
            if (activePartyId == null || _state.value.camEnabled) return@launch
            lastSentMark = null
            val started = runCatching {
                PartyVideoPlatform.startCapture(::onCapturedFrame)
            }.getOrElse {
                log.w(it) { "Failed to start Watch Party camera capture" }
                false
            }
            _state.update {
                it.copy(
                    supported = PartyVideoPlatform.supported,
                    camEnabled = started,
                    permissionDenied = false,
                )
            }
        }
    }

    private fun disableCamera() {
        scope.launch {
            PartyVideoPlatform.stopCapture()
            val partyId = activePartyId
            val selfId = activeMemberId
            _state.update { it.copy(camEnabled = false, selfFrame = null) }
            if (partyId != null && selfId != null) {
                val seq = ++videoSeq
                PartyRepository.sendVideoBroadcast(partyId, PartyVideoCodec.encodeCameraOffPayload(selfId, seq))
            }
        }
    }

    private fun onCapturedFrame(jpegBytes: ByteArray, preview: ImageBitmap?) {
        val partyId = activePartyId ?: return
        val selfId = activeMemberId ?: return
        if (jpegBytes.isEmpty() || jpegBytes.size > PartyVideoCodec.MAX_PACKET_BYTES) return

        scope.launch {
            if (activePartyId != partyId || !_state.value.camEnabled) return@launch
            val decodedPreview = preview ?: PartyVideoPlatform.decodeImage(jpegBytes)
            if (decodedPreview != null) {
                _state.update { it.copy(selfFrame = decodedPreview) }
            }
            val last = lastSentMark
            if (last != null && last.elapsedNow().inWholeMilliseconds < PartyVideoCodec.MIN_FRAME_INTERVAL_MS) {
                return@launch
            }
            lastSentMark = clock.markNow()
            val seq = ++videoSeq
            PartyRepository.sendVideoBroadcast(
                partyId,
                PartyVideoCodec.encodeFramePayload(selfId, seq, jpegBytes),
            )
        }
    }

    private fun startRemoteDecay() {
        decayJob?.cancel()
        decayJob = scope.launch {
            while (isActive) {
                delay(750)
                val expired = remoteMarks.entries
                    .filter { (_, mark) -> mark.elapsedNow().inWholeMilliseconds > REMOTE_VIDEO_HOLD_MS }
                    .map { it.key }
                if (expired.isNotEmpty()) {
                    expired.forEach(remoteMarks::remove)
                    _state.update { current ->
                        current.copy(
                            remoteFrames = current.remoteFrames - expired.toSet(),
                            remoteCamActiveMemberIds = current.remoteCamActiveMemberIds - expired.toSet(),
                        )
                    }
                }
            }
        }
    }

    private fun stopInternal() {
        decayJob?.cancel()
        decayJob = null
        PartyVideoPlatform.stopCapture()
        remoteMarks.clear()
        lastRemoteSeq.clear()
        lastSentMark = null
        activePartyId = null
        activeMemberId = null
        videoSeq = 0L
        _state.update {
            it.copy(
                supported = PartyVideoPlatform.supported,
                camEnabled = false,
                permissionDenied = false,
                selfFrame = null,
                remoteFrames = emptyMap(),
                remoteCamActiveMemberIds = emptySet(),
            )
        }
    }

    private const val REMOTE_VIDEO_HOLD_MS = 4_000L
}
