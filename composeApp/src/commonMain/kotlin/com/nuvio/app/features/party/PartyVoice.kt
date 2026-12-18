package com.nuvio.app.features.party

import co.touchlab.kermit.Logger
import com.nuvio.app.features.party.PartyVoiceCodec.FRAME_SAMPLES
import com.nuvio.app.features.party.PartyVoiceCodec.VOICE_HANGOVER_FRAMES
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlin.time.TimeMark
import kotlin.time.TimeSource

data class PartyVoiceUiState(
    val supported: Boolean = PartyVoicePlatform.supported,
    val micEnabled: Boolean = false,
    val speakerEnabled: Boolean = true,
    val permissionDenied: Boolean = false,
    val speakingMemberIds: Set<String> = emptySet(),
)

/**
 * Thread-safe, ultra-low-latency multi-speaker jitter buffer and PCM mixer.
 * Designed for direct invocation from blocking audio output loops without coroutine suspension.
 */
internal class PartyVoiceMixer(
    private val frameSamples: Int = FRAME_SAMPLES,
    private val maxJitterFrames: Int = MAX_JITTER_FRAMES,
) {
    private val lock = SynchronizedObject()
    private val queues = linkedMapOf<String, ArrayDeque<ShortArray>>()
    private val active = mutableMapOf<String, Boolean>()

    fun enqueue(memberId: String, pcm: ShortArray) {
        if (memberId.isBlank() || pcm.isEmpty()) return
        synchronized(lock) {
            val q = queues.getOrPut(memberId) { ArrayDeque() }
            while (q.size >= maxJitterFrames) {
                q.removeFirst()
            }
            q.addLast(pcm)
            if (!active.getOrDefault(memberId, false) && q.size >= PREBUFFER_FRAMES) {
                active[memberId] = true
            }
        }
    }

    fun nextMixedFrame(): ShortArray? = synchronized(lock) {
        if (queues.isEmpty()) return null
        val mixed = IntArray(frameSamples)
        var anyAudio = false
        val emptySpeakers = mutableListOf<String>()

        queues.forEach { (id, q) ->
            if (!active.getOrDefault(id, false)) return@forEach
            val frame = q.removeFirstOrNull()
            if (frame == null) {
                active[id] = false
                emptySpeakers += id
                return@forEach
            }
            anyAudio = true
            val limit = minOf(frame.size, frameSamples)
            for (i in 0 until limit) {
                mixed[i] += frame[i].toInt()
            }
            if (q.isEmpty()) {
                active[id] = false
                emptySpeakers += id
            }
        }
        emptySpeakers.forEach { id ->
            if (queues[id]?.isEmpty() == true) queues.remove(id)
        }
        if (!anyAudio) return null
        ShortArray(frameSamples) { i ->
            mixed[i].coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun clear() {
        synchronized(lock) {
            queues.clear()
            active.clear()
        }
    }

    companion object {
        const val PREBUFFER_FRAMES = 1
        const val MAX_JITTER_FRAMES = 5
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
object PartyVoice {
    private val log = Logger.withTag("PartyVoice")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private val mixer = PartyVoiceMixer()
    private val clock = TimeSource.Monotonic

    private val _state = MutableStateFlow(PartyVoiceUiState())
    val state: StateFlow<PartyVoiceUiState> = _state.asStateFlow()

    private var activePartyId: String? = null
    private var activeMemberId: String? = null
    private var voiceSeq = 0L
    private var hangover = 0
    private var decayJob: Job? = null
    private val speakingMarks = mutableMapOf<String, TimeMark>()

    fun toggleMic() {
        if (!PartyVoicePlatform.supported) return
        if (_state.value.micEnabled) {
            disableMic()
            return
        }
        if (PartyVoicePlatform.hasPermission()) {
            enableMicInternal()
        } else {
            PartyVoicePlatform.requestPermission { granted ->
                scope.launch {
                    if (granted) {
                        _state.update { it.copy(permissionDenied = false) }
                        enableMicInternal()
                    } else {
                        _state.update { it.copy(permissionDenied = true, micEnabled = false) }
                    }
                }
            }
        }
    }

    fun toggleSpeaker() {
        scope.launch {
            val next = !_state.value.speakerEnabled
            _state.update { it.copy(speakerEnabled = next) }
            if (!next) {
                PartyVoicePlatform.stopPlayback()
                mixer.clear()
            } else if (activePartyId != null) {
                PartyVoicePlatform.startPlayback { mixer.nextMixedFrame() }
            }
        }
    }

    internal fun start(partyId: String, memberId: String) {
        scope.launch {
            if (activePartyId == partyId && activeMemberId == memberId) return@launch
            stopInternal()
            activePartyId = partyId
            activeMemberId = memberId
            if (_state.value.speakerEnabled && PartyVoicePlatform.supported) {
                PartyVoicePlatform.startPlayback { mixer.nextMixedFrame() }
            }
            startSpeakingDecay()
            if (PartyVoicePlatform.supported) {
                if (PartyVoicePlatform.hasPermission()) {
                    enableMicInternal()
                } else {
                    PartyVoicePlatform.requestPermission { granted ->
                        scope.launch {
                            if (activePartyId == partyId && granted) {
                                _state.update { it.copy(permissionDenied = false) }
                                enableMicInternal()
                            } else if (activePartyId == partyId) {
                                _state.update { it.copy(permissionDenied = true, micEnabled = false) }
                            }
                            PartyVideo.ensureDefaultCameraEnabled()
                        }
                    }
                }
            }
        }
    }

    internal fun stop() {
        scope.launch { stopInternal() }
    }

    internal fun receive(payload: JsonObject) {
        val partyId = activePartyId ?: return
        val selfId = activeMemberId ?: return
        if (!_state.value.speakerEnabled || !PartyVoicePlatform.supported) return
        val senderId = (payload["m"] as? JsonPrimitive)?.contentOrNull ?: return
        if (senderId == selfId) return
        val encoded = (payload["a"] as? JsonPrimitive)?.contentOrNull ?: return
        val pcm = PartyVoiceCodec.decodePacket(encoded) ?: return
        mixer.enqueue(senderId, pcm)
        scope.launch {
            if (activePartyId == partyId) markSpeaking(senderId)
        }
    }

    private fun enableMicInternal() {
        scope.launch {
            if (activePartyId == null || _state.value.micEnabled) return@launch
            hangover = 0
            val started = runCatching {
                PartyVoicePlatform.startCapture(::onCapturedFrame)
            }.getOrElse {
                log.w(it) { "Failed to start Watch Party mic capture" }
                false
            }
            _state.update { it.copy(micEnabled = started, permissionDenied = false) }
        }
    }

    private fun disableMic() {
        scope.launch {
            PartyVoicePlatform.stopCapture()
            hangover = 0
            _state.update { current ->
                current.copy(
                    micEnabled = false,
                    speakingMemberIds = activeMemberId?.let { current.speakingMemberIds - it } ?: current.speakingMemberIds,
                )
            }
            activeMemberId?.let { speakingMarks.remove(it) }
        }
    }

    private fun onCapturedFrame(frame: ShortArray) {
        val partyId = activePartyId ?: return
        val selfId = activeMemberId ?: return
        val speech = PartyVoiceCodec.isSpeech(frame)
        if (speech) {
            hangover = VOICE_HANGOVER_FRAMES
        } else if (hangover > 0) {
            hangover -= 1
        } else {
            return
        }
        val encoded = PartyVoiceCodec.encodePacket(frame)
        val seq = ++voiceSeq
        scope.launch {
            if (activePartyId != partyId || !_state.value.micEnabled) return@launch
            markSpeaking(selfId)
            val payload = buildJsonObject {
                put("m", selfId)
                put("s", seq)
                put("a", encoded)
            }
            PartyRepository.sendVoiceBroadcast(partyId, payload)
        }
    }

    private fun markSpeaking(memberId: String) {
        speakingMarks[memberId] = clock.markNow()
        _state.update { it.copy(speakingMemberIds = speakingMarks.keys.toSet()) }
    }

    private fun startSpeakingDecay() {
        decayJob?.cancel()
        decayJob = scope.launch {
            while (isActive) {
                delay(180)
                val expired = speakingMarks.entries
                    .filter { (_, mark) -> mark.elapsedNow().inWholeMilliseconds > SPEAKING_HOLD_MS }
                    .map { it.key }
                if (expired.isNotEmpty()) {
                    expired.forEach(speakingMarks::remove)
                    _state.update { it.copy(speakingMemberIds = speakingMarks.keys.toSet()) }
                }
            }
        }
    }

    private fun stopInternal() {
        decayJob?.cancel()
        decayJob = null
        PartyVoicePlatform.stopCapture()
        PartyVoicePlatform.stopPlayback()
        mixer.clear()
        speakingMarks.clear()
        activePartyId = null
        activeMemberId = null
        hangover = 0
        voiceSeq = 0L
        _state.update {
            it.copy(
                micEnabled = false,
                speakingMemberIds = emptySet(),
            )
        }
    }

    private const val SPEAKING_HOLD_MS = 450L
}
