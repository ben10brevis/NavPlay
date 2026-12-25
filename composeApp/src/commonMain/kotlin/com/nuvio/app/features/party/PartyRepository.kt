package com.nuvio.app.features.party

import co.touchlab.kermit.Logger
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.deeplink.NAVPLAY_WEB_BASE_URL
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.AuthStorage
import com.nuvio.app.core.network.ServerConfigurationRepository
import com.nuvio.app.core.sync.AppForegroundMonitor
import com.nuvio.app.core.sync.AppVisibility
import com.nuvio.app.core.sync.SyncClientIdentity
import com.nuvio.app.features.profiles.AvatarRepository
import com.nuvio.app.features.profiles.ProfileRepository
import io.github.jan.supabase.realtime.Presence
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark

@OptIn(ExperimentalCoroutinesApi::class)
object PartyRepository {
    private val log = Logger.withTag("Party")
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val mutex = Mutex()
    private val clock = PartyClock()

    private val _state = MutableStateFlow(PartyUiState())
    val state: StateFlow<PartyUiState> = _state.asStateFlow()

    private val _playback = MutableStateFlow<PartyPlayback?>(null)
    val playback: StateFlow<PartyPlayback?> = _playback.asStateFlow()

    private val _events = MutableSharedFlow<PartyEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<PartyEvent> = _events.asSharedFlow()

    private val _notices = MutableSharedFlow<PartyNotice>(extraBufferCapacity = 8)
    val notices: SharedFlow<PartyNotice> = _notices.asSharedFlow()

    private val _sharedStream = MutableStateFlow<PartyStream?>(null)
    val sharedStream: StateFlow<PartyStream?> = _sharedStream.asStateFlow()

    private val _enabled = MutableStateFlow(true)
    val available: StateFlow<Boolean> = combine(ServerConfigurationRepository.active, _enabled) { server, enabled ->
        server.capabilities.watchParty && enabled
    }.stateIn(scope, SharingStarted.Eagerly, ServerConfigurationRepository.active.value.capabilities.watchParty)

    private var channel: PartyChannel? = null
    private var sessionScope: CoroutineScope? = null
    private var sessionJob: Job? = null
    private var persistJob: Job? = null
    private var presenceJob: Job? = null
    private var localPresence: PartyPresence? = null
    private var waitStartedAt: TimeMark? = null
    private var resumedAt: TimeMark? = null
    private val ignoredWaiting = mutableSetOf<String>()
    private var rejoining = false
    private var sessionJoinedWithoutProfile = false
    private var sessionRealtimeDirect = false
    private var pendingRealtimeStream: PartyStream? = null
    private var pendingRealtimePresence: Map<String, PartyPresence> = emptyMap()

    internal val isRealtimeDirectSession: Boolean
        get() = sessionRealtimeDirect

    init {
        restorePersistedSessionIfSignedIn()
        scope.launch {
            AuthRepository.state.collect { auth ->
                when {
                    auth is AuthState.Authenticated && !auth.isAnonymous -> {
                        refreshEnabled()
                        if (_state.value.party == null) {
                            restorePersistedSession()
                        }
                    }
                    auth is AuthState.Loading -> {
                        // Never tear down an active watch party during transient auth loading.
                    }
                    else -> {
                        if (_state.value.party != null) {
                            mutex.withLock { stopSession() }
                        }
                    }
                }
            }
        }
        scope.launch {
            refreshEnabled()
            AppForegroundMonitor.events()
                .flowOn(Dispatchers.Main)
                .filter { it == AppVisibility.Foreground }
                .collect {
                    refreshEnabled()
                    reconnectActiveSessionOnForeground()
                }
        }
    }

    val isSupported: Boolean
        get() = available.value

    val canUse: Boolean
        get() = isSupported && (AuthRepository.state.value as? AuthState.Authenticated)?.isAnonymous == false

    fun nowMs(): Long = clock.nowMs()

    suspend fun create(
        media: PartyMedia,
        initialPlayback: PartyPlayback? = null,
        initialStream: PartyStream? = null,
    ): PartyError? =
        start(
            joinedWithoutProfile = false,
            initialStream = initialStream?.takeIf { it.mediaKey == media.key && isShareableStreamUrl(it.url) },
        ) { identity ->
            createThreeDigitRealtimeSnapshot(identity, media, initialPlayback)
        }

    suspend fun join(code: String): PartyError? {
        val normalized = normalizePartyCode(code)
        val companionActiveOnProfile = PartyCompanion.state.value.link != null
        val useNullProfileFirst = companionActiveOnProfile
        return start(joinedWithoutProfile = useNullProfileFirst) { identity ->
            joinRealtimeSnapshot(normalized, identity)
        }
    }

    suspend fun preview(code: String): PartyPreview {
        val normalized = normalizePartyCode(code)
        _state.value.party?.takeIf { it.code == normalized }?.let { active ->
            return PartyPreview(
                media = active.media,
                host = active.member(active.hostMemberId),
                members = active.members.size,
                maxMembers = active.maxMembers,
            )
        }
        return withContext(dispatcher) {
            try {
                previewRealtime(normalized)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                log.w(error) { "Watch party preview failed" }
                PartyPreview(error = "network")
            }
        }
    }

    fun leave() {
        scope.launch {
            mutex.withLock {
                val party = _state.value.party ?: return@withLock
                val direct = sessionRealtimeDirect
                val activeChannel = channel
                if (direct) {
                    val nextHost = party.members.firstOrNull { it.id != party.memberId }?.id
                    runCatching {
                        activeChannel?.send(
                            "member_left",
                            buildJsonObject {
                                put("member_id", party.memberId)
                                put("reason", "left")
                                nextHost?.let { put("host_member_id", it) }
                            },
                        )
                    }
                    stopSession()
                } else {
                    stopSession()
                    runRemote { PartyApi.leave(party.id, deviceId()) }
                }
            }
        }
    }

    fun end() {
        scope.launch {
            mutex.withLock {
                val party = _state.value.party ?: return@withLock
                if (sessionRealtimeDirect) {
                    runCatching {
                        channel?.send("ended", buildJsonObject { put("reason", "host_ended") })
                    }
                    stopSession()
                    return@withLock
                }
                val result = runRemote { PartyApi.end(party.id, deviceId()) } ?: return@withLock
                if (result.error == null) stopSession()
            }
        }
    }

    fun removeMember(memberId: String) {
        scope.launch {
            val party = _state.value.party ?: return@launch
            if (sessionRealtimeDirect) {
                if (!party.isHost || memberId == party.memberId) return@launch
                updateParty { current ->
                    current.copy(
                        members = current.members.filterNot { it.id == memberId },
                        presence = current.presence - memberId,
                    )
                }
                runCatching {
                    channel?.send(
                        "member_left",
                        buildJsonObject {
                            put("member_id", memberId)
                            put("reason", "removed")
                            party.hostMemberId?.let { put("host_member_id", it) }
                        },
                    )
                }
                broadcastRoomState()
                return@launch
            }
            val snapshot = runRemote { PartyApi.removeMember(party.id, deviceId(), memberId) } ?: return@launch
            applySnapshot(snapshot)
        }
    }

    fun setHostOnly(enabled: Boolean) {
        scope.launch {
            val party = _state.value.party ?: return@launch
            if (!party.isHost || party.hostOnly == enabled) return@launch
            updateParty { it.copy(hostOnly = enabled) }
            if (sessionRealtimeDirect) {
                runCatching {
                    channel?.send("control", buildJsonObject { put("host_only", enabled) })
                }
                broadcastRoomState()
                return@launch
            }
            val snapshot = runRemote { PartyApi.setHostOnly(party.id, deviceId(), enabled) }
            if (snapshot?.party == null) updateParty { it.copy(hostOnly = party.hostOnly) }
            snapshot?.let(::applySnapshot)
        }
    }

    fun setSharing(enabled: Boolean) {
        scope.launch {
            val party = _state.value.party ?: return@launch
            if (!party.isHost || party.sharing == enabled) return@launch
            updateParty { it.copy(sharing = enabled) }
            if (!enabled) {
                sendStream(null)
            } else if (sessionRealtimeDirect && party.connected) {
                broadcastRoomState()
            }
        }
    }

    fun shareStream(stream: PartyStream?) {
        scope.launch {
            val party = _state.value.party ?: return@launch
            if (!party.isHost || !party.sharing || stream == _sharedStream.value) return@launch
            sendStream(stream)
        }
    }

    fun publishPlayback(paused: Boolean, positionMs: Long, rate: Float) {
        val at = clock.nowMs()
        scope.launch { publish(paused = paused, positionMs = positionMs, rate = rate, waiting = false, at = at) }
    }

    fun publishMedia(media: PartyMedia, positionMs: Long, stream: PartyStream? = null) {
        scope.launch {
            val party = _state.value.party ?: return@launch
            if (media == party.media || !party.isHost) return@launch
            val sameContent = media.key == party.media.key
            val nextSharedStream = if (party.sharing) {
                stream?.takeIf { it.mediaKey == media.key && isShareableStreamUrl(it.url) }
                    ?: _sharedStream.value?.takeIf { it.mediaKey == media.key }
            } else {
                null
            }
            if (!sameContent && _sharedStream.value != nextSharedStream) {
                sendStream(nextSharedStream)
            } else if (nextSharedStream != null && nextSharedStream != _sharedStream.value) {
                sendStream(nextSharedStream)
            }
            updateParty { it.copy(media = media) }
            val next = if (sameContent) {
                _playback.value
            } else {
                nextPlayback(party, paused = false, positionMs = positionMs, rate = 1f, waiting = false, mediaKey = media.key, at = clock.nowMs())
                    .also { _playback.value = it }
            }
            if (sessionRealtimeDirect) {
                val payload = buildJsonObject {
                    put("media", PartyApi.json.encodeToJsonElement(PartyMedia.serializer(), media))
                    next?.let { put("playback", PartyApi.json.encodeToJsonElement(PartyPlayback.serializer(), it)) }
                }
                runCatching { channel?.send("media", payload) }
                broadcastRoomState()
                return@launch
            }
            persistJob?.cancel()
            val snapshot = runRemote { PartyApi.update(party.id, deviceId(), media, next) }
            snapshot?.let(::applySnapshot)
        }
    }

    fun setLocalStatus(status: PartyMemberStatus, mediaKey: String?, behindMs: Long? = null) {
        scope.launch {
            val party = _state.value.party ?: return@launch
            val next = PartyPresence(memberId = party.memberId, status = status, mediaKey = mediaKey, behindMs = behindMs)
            if (next == localPresence) return@launch
            localPresence = next
            if (status == PartyMemberStatus.Ready) ignoredWaiting.remove(party.memberId)
            updateParty { it.copy(presence = it.presence + (party.memberId to next)) }
            presenceJob?.cancel()
            presenceJob = sessionScope?.launch {
                delay(250)
                val encoded = encodePresence(next)
                runCatching { channel?.track(encoded) }
                runCatching { channel?.send("status", encoded) }
            }
        }
    }

    private suspend fun start(
        joinedWithoutProfile: Boolean = false,
        initialStream: PartyStream? = null,
        request: suspend (PartyIdentity) -> PartySnapshot,
    ): PartyError? {
        if (!isSupported) return PartyError.Unavailable
        if (!canUse) return PartyError.SignInRequired
        return scope.async {
            mutex.withLock {
                _state.update { it.copy(busy = true) }
                try {
                    sessionJoinedWithoutProfile = joinedWithoutProfile
                    pendingRealtimeStream = null
                    pendingRealtimePresence = emptyMap()
                    PartyCompanion.stop()
                    val sentAt = clock.mark()
                    val snapshot = request(identity())
                    partyErrorOf(snapshot.error)?.let { error ->
                        if (error == PartyError.Unavailable) _enabled.value = false
                        pendingRealtimeStream = null
                        pendingRealtimePresence = emptyMap()
                        return@withLock error
                    }
                    val party = snapshot.toActiveParty() ?: run {
                        pendingRealtimeStream = null
                        pendingRealtimePresence = emptyMap()
                        return@withLock PartyError.Network
                    }
                    val directMode = party.id.startsWith(REALTIME_ROOM_PREFIX)
                    val resolvedInitialStream = pendingRealtimeStream ?: initialStream
                    val resolvedInitialPresence = pendingRealtimePresence
                    pendingRealtimeStream = null
                    pendingRealtimePresence = emptyMap()
                    stopSession()
                    clock.reset()
                    snapshot.serverTimeMs?.let { clock.addSample(it, sentAt) }
                    val connected = startSession(
                        party = if (resolvedInitialPresence.isNotEmpty()) {
                            party.copy(presence = resolvedInitialPresence + (party.memberId to PartyPresence(memberId = party.memberId, mediaKey = party.media.key)))
                        } else {
                            party
                        },
                        playback = snapshot.party?.playback,
                        realtimeDirect = directMode,
                        initialStream = resolvedInitialStream,
                    )
                    if (directMode && !connected) {
                        stopSession()
                        return@withLock PartyError.Network
                    }
                    null
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    log.w(error) { "Watch party request failed" }
                    PartyError.Network
                } finally {
                    pendingRealtimeStream = null
                    pendingRealtimePresence = emptyMap()
                    _state.update { it.copy(busy = false) }
                }
            }
        }.await()
    }

    private suspend fun startSession(
        party: ActiveParty,
        playback: PartyPlayback?,
        realtimeDirect: Boolean = false,
        initialStream: PartyStream? = null,
    ): Boolean {
        val job = SupervisorJob(scope.coroutineContext[Job])
        val session = CoroutineScope(dispatcher + job)
        val partyChannel = PartyChannel(
            partyId = party.id,
            memberId = party.memberId,
            privateChannel = !realtimeDirect,
        )
        sessionRealtimeDirect = realtimeDirect
        sessionJob = job
        sessionScope = session
        channel = partyChannel
        localPresence = null
        ignoredWaiting.clear()
        waitStartedAt = null
        resumedAt = null
        _playback.value = playback?.takeIf { it.mediaKey == null || it.mediaKey == party.media.key }
        _sharedStream.value = initialStream
            ?.takeIf { it.mediaKey == party.media.key && isShareableStreamUrl(it.url) }
            ?.takeIf { !party.isHost || party.sharing }
        _state.value = PartyUiState(party = party)
        runCatching {
            partyChannel.open(
                scope = session,
                onMessage = { event, payload -> session.launch { onMessage(event, payload) } },
                onPresence = { joins, leaves -> session.launch { onPresence(joins, leaves) } },
                onConnected = { connected -> session.launch { onConnection(connected) } },
            )
        }.onFailure { log.w(it) { "Watch party channel failed" } }
        val subscribed = if (realtimeDirect) {
            partyChannel.awaitSubscribed(REALTIME_CONNECT_TIMEOUT_MS)
        } else {
            true
        }
        if (realtimeDirect && !subscribed) {
            return false
        }
        session.launch { heartbeatLoop() }
        if (!realtimeDirect) {
            session.launch { refineClock() }
        }
        session.launch { coordinatorLoop() }
        PartyChat.start(PartyChatRoom(party.id, party.memberId, party.members))
        PartyVoice.start(party.id, party.memberId)
        PartyVideo.start(party.id, party.memberId)
        persistActiveSession()
        return true
    }

    private suspend fun stopSession(clearPersisted: Boolean = true) {
        sessionJob?.cancel()
        sessionJob = null
        sessionScope = null
        persistJob?.cancel()
        persistJob = null
        presenceJob = null
        channel?.close()
        channel = null
        localPresence = null
        _playback.value = null
        _sharedStream.value = null
        sessionJoinedWithoutProfile = false
        sessionRealtimeDirect = false
        _state.value = PartyUiState()
        if (clearPersisted) clearPersistedSession()
        PartyChat.stop()
        PartyVoice.stop()
        PartyVideo.stop()
    }

    private fun finish(event: PartyEvent) {
        val partyId = _state.value.party?.id ?: return
        scope.launch {
            mutex.withLock {
                if (_state.value.party?.id != partyId) return@withLock
                stopSession()
                _events.tryEmit(event)
            }
        }
    }

    private suspend fun onConnection(connected: Boolean) {
        if (!connected) {
            updateParty { current -> current.copy(connected = false) }
            return
        }
        updateParty { it.copy(connected = true) }
        val party = _state.value.party ?: return
        val presence = encodePresence(ownPresence(party))
        runCatching { channel?.track(presence) }
        runCatching { channel?.send("status", presence) }
        _playback.value?.let { current -> runCatching { channel?.send("state", encodePlayback(current)) } }
        if (party.isHost && party.sharing) _sharedStream.value?.let { sendStream(it) }
        if (sessionRealtimeDirect) {
            if (party.isHost) {
                broadcastRoomState()
            } else {
                val selfMember = party.member(party.memberId)
                if (selfMember != null) {
                    runCatching {
                        channel?.send(
                            "join_request",
                            buildJsonObject {
                                put("member", PartyApi.json.encodeToJsonElement(PartyMember.serializer(), selfMember))
                            },
                        )
                    }
                }
            }
        }
        requestState(party)
        PartyChat.refresh()
    }

    private suspend fun onMessage(event: String, payload: JsonObject) {
        val party = _state.value.party ?: return
        when (event) {
            "state" -> decode(payload, PartyPlayback.serializer())?.let(::accept)
            "state_request" -> {
                if (payload.string("member_id") == party.memberId) return
                runCatching { channel?.send("status", encodePresence(ownPresence(party))) }
                if (party.isHost && party.sharing) _sharedStream.value?.let { sendStream(it) }
                val current = _playback.value ?: return
                runCatching { channel?.send("state", encodePlayback(current)) }
            }
            "status" -> decode(payload, PartyPresence.serializer())?.let(::applyStatus)
            "control" -> {
                val hostOnly = (payload["host_only"] as? JsonPrimitive)?.booleanOrNull ?: return
                if (party.hostOnly == hostOnly) return
                updateParty { it.copy(hostOnly = hostOnly) }
                if (!party.isHost) _events.tryEmit(PartyEvent.ControlChanged(hostOnly))
            }
            "member_joined" -> refreshMembers(announceMemberId = payload.string("member_id"))
            "member_left" -> onMemberLeft(
                memberId = payload.string("member_id"),
                reason = payload.string("reason"),
                hostMemberId = payload.string("host_member_id"),
            )
            "ended" -> {
                if (payload.string("reason") == "disabled") _enabled.value = false
                finish(PartyEvent.Ended)
            }
            "media" -> {
                val media = payload["media"]?.let { decode(it, PartyMedia.serializer()) } ?: return
                val playback = payload["playback"]?.takeIf { it !is JsonNull }?.let { decode(it, PartyPlayback.serializer()) }
                applyMedia(media, playback)
            }
            "stream" -> {
                if (party.isHost || payload.string("member_id") != party.hostMemberId) return
                _sharedStream.value = payload["stream"]
                    ?.takeIf { it !is JsonNull }
                    ?.let { decode(it, PartyStream.serializer()) }
                    ?.takeIf { isShareableStreamUrl(it.url) }
            }
            "chat" -> PartyChat.receive(payload)
            "voice" -> PartyVoice.receive(payload)
            "video" -> PartyVideo.receive(payload)
            "join_request" -> {
                if (!sessionRealtimeDirect || !party.isHost) return
                val joining = payload["member"]?.let { decode(it, PartyMember.serializer()) } ?: return
                val existing = party.members.any { it.id == joining.id }
                if (!existing && party.members.size >= party.maxMembers) {
                    runCatching {
                        channel?.send(
                            "join_rejected",
                            buildJsonObject {
                                put("member_id", joining.id)
                                put("error", "party_full")
                            },
                        )
                    }
                    return
                }
                val updatedMembers = party.members.filterNot { it.id == joining.id } + joining
                val updatedPresence = party.presence.toMutableMap().apply {
                    if (joining.id !in this) {
                        this[joining.id] = PartyPresence(
                            memberId = joining.id,
                            status = PartyMemberStatus.Browsing,
                            mediaKey = party.media.key,
                        )
                    }
                }
                updateParty { it.copy(members = updatedMembers, presence = updatedPresence) }
                broadcastRoomState()
                val hostPresence = encodePresence(ownPresence(party))
                runCatching { channel?.track(hostPresence) }
                runCatching { channel?.send("status", hostPresence) }
                if (!existing) _events.tryEmit(PartyEvent.MemberJoined(joining.displayName))
            }
            "preview_request" -> {
                if (sessionRealtimeDirect && party.isHost) broadcastRoomState()
            }
            "room_state" -> {
                if (!sessionRealtimeDirect || party.isHost) return
                val snapshot = payload["snapshot"]?.let { decode(it, PartySnapshot.serializer()) } ?: return
                applySnapshot(snapshot)
                val remotePresence = payload["presence"]
                    ?.takeIf { it !is JsonNull }
                    ?.let { decode(it, kotlinx.serialization.builtins.MapSerializer(kotlinx.serialization.serializer<String>(), PartyPresence.serializer())) }
                    .orEmpty()
                if (remotePresence.isNotEmpty()) {
                    updateParty { current ->
                        val merged = remotePresence.toMutableMap()
                        current.presence.forEach { (id, existing) ->
                            if (id == current.memberId || id !in merged) {
                                merged[id] = existing
                            }
                        }
                        current.copy(presence = merged)
                    }
                }
                val stream = payload["stream"]
                    ?.takeIf { it !is JsonNull }
                    ?.let { decode(it, PartyStream.serializer()) }
                    ?.takeIf { isShareableStreamUrl(it.url) }
                if (stream != null) _sharedStream.value = stream
                val currentParty = _state.value.party ?: party
                val own = encodePresence(ownPresence(currentParty))
                runCatching { channel?.track(own) }
                runCatching { channel?.send("status", own) }
            }
        }
    }

    private fun onPresence(joins: Map<String, Presence>, leaves: Map<String, Presence>) {
        val party = _state.value.party ?: return
        val presence = party.presence.toMutableMap()
        val left = leaves.keys.filter { it != party.memberId && it !in joins }
        presence -= left.toSet()
        joins.forEach { (key, value) ->
            val decoded = decode(value.state, PartyPresence.serializer())
            val memberId = decoded?.memberId?.takeIf { it.isNotBlank() } ?: key
            if (memberId == party.memberId) return@forEach
            val resolved = (decoded ?: PartyPresence(memberId = memberId)).copy(memberId = memberId)
            presence[memberId] = resolved
            if (resolved.status == PartyMemberStatus.Ready) ignoredWaiting.remove(memberId)
        }
        updateParty { it.copy(presence = presence) }
        if (left.isNotEmpty()) sessionScope?.launch { requestState(party) }
    }

    private suspend fun requestState(party: ActiveParty) {
        runCatching { channel?.send("state_request", buildJsonObject { put("member_id", party.memberId) }) }
    }

    private fun applyStatus(status: PartyPresence) {
        val party = _state.value.party ?: return
        if (status.memberId == party.memberId) return
        if (status.status == PartyMemberStatus.Ready) ignoredWaiting.remove(status.memberId)
        updateParty { it.copy(presence = it.presence + (status.memberId to status)) }
    }

    private fun ownPresence(party: ActiveParty): PartyPresence =
        localPresence ?: PartyPresence(memberId = party.memberId)

    private fun onMemberLeft(memberId: String?, reason: String?, hostMemberId: String?) {
        val party = _state.value.party ?: return
        if (memberId == null) return
        if (memberId == party.memberId) {
            if (reason == "removed") finish(PartyEvent.Removed) else rejoinOrFinish()
            return
        }
        val name = party.member(memberId)?.displayName
        if (memberId == party.hostMemberId) _sharedStream.value = null
        updateParty { current ->
            current.copy(
                members = current.members.filterNot { it.id == memberId },
                presence = current.presence - memberId,
                hostMemberId = hostMemberId ?: current.hostMemberId,
            )
        }
        ignoredWaiting.remove(memberId)
        PartyVideo.removeMember(memberId)
        if (name != null) _events.tryEmit(PartyEvent.MemberLeft(name))
    }

    private suspend fun refreshMembers(announceMemberId: String?) {
        val party = _state.value.party ?: return
        val snapshot = runRemote { PartyApi.heartbeat(party.id, deviceId()) } ?: return
        applySnapshot(snapshot)
        val name = _state.value.party?.member(announceMemberId)?.displayName
        if (announceMemberId != null && announceMemberId != party.memberId && name != null) {
            _events.tryEmit(PartyEvent.MemberJoined(name))
        }
    }

    private fun applySnapshot(snapshot: PartySnapshot) {
        when (snapshot.error) {
            null -> Unit
            "not_member" -> {
                rejoinOrFinish()
                return
            }
            "party_ended" -> {
                finish(PartyEvent.Ended)
                return
            }
            else -> return
        }
        val info = snapshot.party ?: return
        updateParty { current ->
            current.copy(
                members = snapshot.members,
                hostMemberId = info.hostMemberId,
                maxMembers = info.maxMembers,
                hostOnly = info.hostOnly,
                presence = current.presence.filterKeys { key -> snapshot.members.any { it.id == key } },
            )
        }
        if (info.media.key != _state.value.party?.media?.key) applyMedia(info.media, info.playback)
        info.playback?.let(::accept)
    }

    private fun applyMedia(media: PartyMedia, playback: PartyPlayback?) {
        val party = _state.value.party ?: return
        val changed = media.key != party.media.key
        updateParty { it.copy(media = media) }
        if (changed) {
            _playback.value = playback?.takeIf { it.mediaKey == null || it.mediaKey == media.key }
            if (_sharedStream.value?.mediaKey != media.key) _sharedStream.value = null
            ignoredWaiting.clear()
            waitStartedAt = null
            _events.tryEmit(PartyEvent.MediaChanged(media))
        } else {
            playback?.let(::accept)
        }
    }

    private fun accept(candidate: PartyPlayback) {
        val party = _state.value.party ?: return
        if (candidate.mediaKey != null && candidate.mediaKey != party.media.key) return
        if (party.hostOnly && candidate.memberId != party.hostMemberId) return
        val current = _playback.value
        if (!PartySync.isNewer(candidate, current)) return
        if (current != null && current.paused && !candidate.paused) {
            resumedAt = clock.mark()
            if (current.waiting) ignoredWaiting += PartySync.waitingMemberIds(party, emptySet())
        }
        _playback.value = candidate
        if (candidate.memberId == party.memberId) return
        val action = PartySync.actionOf(current, candidate) ?: return
        val name = party.member(candidate.memberId)?.displayName ?: return
        _notices.tryEmit(PartyNotice(name, action, candidate.positionMs, candidate.rate))
    }

    private suspend fun publish(
        paused: Boolean,
        positionMs: Long,
        rate: Float,
        waiting: Boolean,
        at: Long = clock.nowMs(),
    ) {
        val party = _state.value.party ?: return
        if (!party.canControl) return
        val current = _playback.value
        val next = nextPlayback(party, paused, positionMs, rate, waiting, party.media.key, at)
        if (current != null && current.paused && !paused) {
            resumedAt = clock.mark()
            if (current.waiting && !waiting) ignoredWaiting += PartySync.waitingMemberIds(party, emptySet())
        }
        if (!waiting) waitStartedAt = null
        _playback.value = next
        runCatching { channel?.send("state", encodePlayback(next)) }
        schedulePersist()
    }

    private fun nextPlayback(
        party: ActiveParty,
        paused: Boolean,
        positionMs: Long,
        rate: Float,
        waiting: Boolean,
        mediaKey: String,
        at: Long,
    ) = PartyPlayback(
        seq = (_playback.value?.seq ?: 0L) + 1L,
        memberId = party.memberId,
        paused = paused,
        positionMs = positionMs.coerceAtLeast(0L),
        rate = rate.coerceIn(0.25f, 4f),
        at = at,
        mediaKey = mediaKey,
        waiting = waiting,
    )

    private fun schedulePersist() {
        if (sessionRealtimeDirect) return
        persistJob?.cancel()
        persistJob = sessionScope?.launch {
            delay(PERSIST_DELAY)
            val party = _state.value.party ?: return@launch
            val playback = _playback.value ?: return@launch
            runRemote { PartyApi.update(party.id, deviceId(), null, playback) }?.let { applySnapshot(it) }
        }
    }

    private suspend fun heartbeatLoop() {
        while (currentScopeActive()) {
            delay(if (sessionRealtimeDirect) REALTIME_HEARTBEAT_INTERVAL else HEARTBEAT_INTERVAL)
            val party = _state.value.party ?: return
            if (party.connected) {
                val own = encodePresence(ownPresence(party))
                runCatching { channel?.track(own) }
                runCatching { channel?.send("status", own) }
            }
            if (sessionRealtimeDirect) {
                if (party.isHost && party.connected) broadcastRoomState()
                continue
            }
            val snapshot = runRemote { PartyApi.heartbeat(party.id, deviceId()) } ?: continue
            applySnapshot(snapshot)
        }
    }

    private suspend fun refreshEnabled() {
        if (!ServerConfigurationRepository.active.value.capabilities.watchParty) return
        val enabled = runRemote { PartyApi.enabled() } ?: return
        _enabled.value = enabled
        if (!enabled) finish(PartyEvent.Ended)
    }

    private suspend fun refineClock() {
        repeat(CLOCK_SAMPLES) {
            delay(CLOCK_SAMPLE_GAP)
            val sentAt = clock.mark()
            runCatching { PartyApi.clock() }.getOrNull()?.let { clock.addSample(it, sentAt) }
        }
    }

    private suspend fun coordinatorLoop() {
        while (currentScopeActive()) {
            delay(COORDINATOR_TICK)
            val party = _state.value.party ?: return
            if (!party.connected) continue
            if (PartySync.coordinatorId(party) != party.memberId) {
                waitStartedAt = null
                continue
            }
            val playback = _playback.value ?: continue
            if (playback.mediaKey != null && playback.mediaKey != party.media.key) continue
            val waiting = PartySync.waitingMemberIds(party, ignoredWaiting)
            if (!playback.paused) {
                val graceOver = resumedAt?.let { it.elapsedNow() > RESUME_GRACE } ?: true
                if (waiting.isNotEmpty() && graceOver) {
                    val position = PartySync.expectedPositionMs(playback, clock.nowMs())
                    publish(paused = true, positionMs = position, rate = playback.rate, waiting = true)
                    waitStartedAt = clock.mark()
                }
            } else if (playback.waiting) {
                val started = waitStartedAt ?: clock.mark().also { waitStartedAt = it }
                if (waiting.isEmpty() || started.elapsedNow() > WAIT_LIMIT) {
                    ignoredWaiting += waiting
                    publish(paused = false, positionMs = playback.positionMs, rate = playback.rate, waiting = false)
                }
            }
        }
    }

    fun forceResumeWaiting() {
        scope.launch {
            val party = _state.value.party ?: return@launch
            if (PartySync.coordinatorId(party) != party.memberId) return@launch
            val playback = _playback.value ?: return@launch
            if (!playback.waiting) return@launch
            val waiting = PartySync.waitingMemberIds(party, ignoredWaiting)
            ignoredWaiting += waiting
            waitStartedAt = null
            publish(paused = false, positionMs = playback.positionMs, rate = playback.rate, waiting = false)
        }
    }

    private suspend fun reconnectActiveSessionOnForeground() {
        mutex.withLock {
            val party = _state.value.party ?: return@withLock
            val direct = sessionRealtimeDirect
            val currentChannel = channel
            if (currentChannel == null || !currentChannel.isConnected) {
                val existingScope = sessionScope ?: SupervisorJob(scope.coroutineContext[Job]).let { job ->
                    sessionJob = job
                    CoroutineScope(dispatcher + job).also { sessionScope = it }
                }
                runCatching { currentChannel?.close() }
                var delayMs = 1_000L
                var opened = false
                for (attempt in 1..3) {
                    val reopened = PartyChannel(
                        partyId = party.id,
                        memberId = party.memberId,
                        privateChannel = !direct,
                    )
                    channel = reopened
                    val result = runCatching {
                        reopened.open(
                            scope = existingScope,
                            onMessage = { event, payload -> existingScope.launch { onMessage(event, payload) } },
                            onPresence = { joins, leaves -> existingScope.launch { onPresence(joins, leaves) } },
                            onConnected = { connected -> existingScope.launch { onConnection(connected) } },
                        )
                    }
                    if (result.isSuccess) {
                        opened = true
                        break
                    }
                    log.w(result.exceptionOrNull()) { "Watch party channel reopen attempt $attempt failed" }
                    runCatching { reopened.close() }
                    if (attempt < 3) {
                        delay(delayMs)
                        delayMs *= 2
                    }
                }
                if (!opened) {
                    log.w { "Watch party foreground channel reopen exhausted retries" }
                }
            }
            if (!direct) {
                val snapshot = runRemote { PartyApi.heartbeat(party.id, deviceId()) }
                snapshot?.let(::applySnapshot)
            } else if (party.isHost && currentChannel?.isConnected == true) {
                broadcastRoomState()
            }
        }
    }

    private fun rejoinOrFinish() {
        val party = _state.value.party ?: return
        if (rejoining) return
        rejoining = true
        val wasDirect = sessionRealtimeDirect
        scope.launch {
            try {
                mutex.withLock {
                    if (_state.value.party?.id != party.id) return@withLock
                    if (wasDirect) {
                        val playback = _playback.value
                        val shared = _sharedStream.value
                        stopSession(clearPersisted = false)
                        val connected = startSession(party, playback, realtimeDirect = true, initialStream = shared)
                        if (!connected) {
                            updateParty { it.copy(connected = false) }
                        }
                        return@withLock
                    }
                    val baseIdentity = identity()
                    val rejoinIdentity = if (sessionJoinedWithoutProfile) {
                        baseIdentity.copy(profileIndex = null)
                    } else {
                        baseIdentity
                    }
                    val snapshot = runRemote { PartyApi.join(party.code, rejoinIdentity) }
                    if (snapshot == null) {
                        updateParty { it.copy(connected = false) }
                        return@withLock
                    }
                    val rejoined = snapshot.takeIf { it.error == null }?.toActiveParty()
                    if (rejoined == null) {
                        stopSession()
                        _events.tryEmit(if (snapshot.error == "removed") PartyEvent.Removed else PartyEvent.Ended)
                        return@withLock
                    }
                    if (rejoined.memberId == party.memberId) {
                        updateParty { it.copy(members = rejoined.members, hostMemberId = rejoined.hostMemberId) }
                        return@withLock
                    }
                    val playback = _playback.value
                    stopSession()
                    startSession(rejoined, playback)
                }
            } finally {
                rejoining = false
            }
        }
    }

    internal suspend fun broadcastDirectChat(partyId: String, payload: JsonObject): Boolean {
        val activeChannel = channel ?: return false
        if (_state.value.party?.id != partyId || !sessionRealtimeDirect) return false
        if (!activeChannel.awaitSubscribed(3_000L)) return false
        return runCatching {
            activeChannel.send("chat", payload)
            true
        }.getOrDefault(false)
    }

    internal suspend fun sendVoiceBroadcast(partyId: String, payload: JsonObject) {
        val activeChannel = channel ?: return
        if (_state.value.party?.id != partyId || !activeChannel.isConnected) return
        runCatching { activeChannel.send("voice", payload) }
    }

    internal suspend fun sendVideoBroadcast(partyId: String, payload: JsonObject) {
        val activeChannel = channel ?: return
        if (_state.value.party?.id != partyId || !activeChannel.isConnected) return
        runCatching { activeChannel.send("video", payload) }
    }

    private fun realtimeRoomId(code: String): String = "$REALTIME_ROOM_PREFIX${normalizePartyCode(code)}"

    private fun realtimeMemberId(deviceId: String): String =
        "m-${deviceId.trim().ifEmpty { generatePartyCode() }}"

    private fun generatePartyCode(): String = buildString {
        repeat(PARTY_CODE_LENGTH) { append(PARTY_CODE_ALPHABET[Random.nextInt(PARTY_CODE_ALPHABET.length)]) }
    }

    private suspend fun createThreeDigitRealtimeSnapshot(
        identity: PartyIdentity,
        media: PartyMedia,
        initialPlayback: PartyPlayback?,
    ): PartySnapshot {
        var code = generatePartyCode()
        repeat(CODE_ALLOCATION_ATTEMPTS) {
            val probe = previewRealtime(code, replyTimeoutMs = REALTIME_COLLISION_PROBE_MS)
            if (probe.error != null) {
                return createRealtimeSnapshot(identity, media, initialPlayback, code = code)
            }
            code = generatePartyCode()
        }
        return createRealtimeSnapshot(identity, media, initialPlayback, code = code)
    }

    private fun createRealtimeSnapshot(
        identity: PartyIdentity,
        media: PartyMedia,
        initialPlayback: PartyPlayback?,
        code: String = generatePartyCode(),
    ): PartySnapshot {
        val roomId = realtimeRoomId(code)
        val memberId = realtimeMemberId(identity.deviceId)
        val self = PartyMember(
            id = memberId,
            displayName = identity.displayName,
            avatarUrl = identity.avatarUrl,
            avatarColor = identity.avatarColor,
        )
        val playback = initialPlayback?.copy(memberId = memberId)
        return PartySnapshot(
            party = PartyInfo(
                id = roomId,
                code = code,
                hostMemberId = memberId,
                hostOnly = false,
                media = media,
                playback = playback,
                maxMembers = REALTIME_MAX_MEMBERS,
            ),
            members = listOf(self),
            memberId = memberId,
            serverTimeMs = clock.nowMs(),
        )
    }

    private suspend fun joinRealtimeSnapshot(
        normalizedCode: String,
        identity: PartyIdentity,
    ): PartySnapshot {
        if (!isValidPartyCode(normalizedCode)) return PartySnapshot(error = "party_not_found")
        val roomId = realtimeRoomId(normalizedCode)
        val memberId = realtimeMemberId(identity.deviceId)
        val self = PartyMember(
            id = memberId,
            displayName = identity.displayName,
            avatarUrl = identity.avatarUrl,
            avatarColor = identity.avatarColor,
        )
        val probeId = "join-$memberId"
        val handshakeJob = SupervisorJob()
        val handshakeScope = CoroutineScope(dispatcher + handshakeJob)
        val probe = PartyChannel(
            partyId = roomId,
            memberId = probeId,
            events = listOf("room_state", "join_rejected"),
            privateChannel = false,
        )
        val deferred = CompletableDeferred<Triple<PartySnapshot, PartyStream?, Map<String, PartyPresence>>>()
        try {
            probe.open(
                scope = handshakeScope,
                onMessage = { event, payload ->
                    when (event) {
                        "join_rejected" -> {
                            if (payload.string("member_id") == memberId) {
                                val err = payload.string("error") ?: "party_full"
                                deferred.complete(Triple(PartySnapshot(error = err), null, emptyMap()))
                            }
                        }
                        "room_state" -> {
                            val snap = payload["snapshot"]?.let { decode(it, PartySnapshot.serializer()) }
                            if (snap?.party != null) {
                                val mergedMembers = (snap.members.filterNot { it.id == memberId } + self)
                                val stream = payload["stream"]
                                    ?.takeIf { it !is JsonNull }
                                    ?.let { decode(it, PartyStream.serializer()) }
                                val remotePresence = payload["presence"]
                                    ?.takeIf { it !is JsonNull }
                                    ?.let {
                                        decode(
                                            it,
                                            kotlinx.serialization.builtins.MapSerializer(
                                                kotlinx.serialization.serializer<String>(),
                                                PartyPresence.serializer(),
                                            ),
                                        )
                                    }
                                    .orEmpty()
                                deferred.complete(
                                    Triple(
                                        snap.copy(members = mergedMembers, memberId = memberId),
                                        stream,
                                        remotePresence,
                                    ),
                                )
                            }
                        }
                    }
                },
                onConnected = {},
            )
            if (!probe.awaitSubscribed(REALTIME_CONNECT_TIMEOUT_MS)) {
                return PartySnapshot(error = "network")
            }
            val joinPayload = buildJsonObject {
                put("member", PartyApi.json.encodeToJsonElement(PartyMember.serializer(), self))
            }
            handshakeScope.launch {
                runCatching { probe.send("join_request", joinPayload) }
                delay(800)
                if (!deferred.isCompleted) {
                    runCatching { probe.send("join_request", joinPayload) }
                }
                delay(1_400)
                if (!deferred.isCompleted) {
                    runCatching { probe.send("join_request", joinPayload) }
                }
            }
            val reply = withTimeoutOrNull(REALTIME_REPLY_TIMEOUT_MS) { deferred.await() }
                ?: return PartySnapshot(error = "party_not_found")
            pendingRealtimeStream = reply.second
            pendingRealtimePresence = reply.third
            return reply.first
        } finally {
            probe.close()
            handshakeJob.cancel()
        }
    }

    private suspend fun previewRealtime(
        normalizedCode: String,
        replyTimeoutMs: Long = REALTIME_PREVIEW_TIMEOUT_MS,
    ): PartyPreview {
        if (!isValidPartyCode(normalizedCode)) return PartyPreview(error = "party_not_found")
        val roomId = realtimeRoomId(normalizedCode)
        val probeId = "pv-${realtimeMemberId(deviceId())}"
        val handshakeJob = SupervisorJob()
        val handshakeScope = CoroutineScope(dispatcher + handshakeJob)
        val probe = PartyChannel(
            partyId = roomId,
            memberId = probeId,
            events = listOf("room_state"),
            privateChannel = false,
        )
        val deferred = CompletableDeferred<PartySnapshot>()
        return try {
            probe.open(
                scope = handshakeScope,
                onMessage = { event, payload ->
                    if (event == "room_state") {
                        payload["snapshot"]?.let { decode(it, PartySnapshot.serializer()) }?.let { snap ->
                            if (snap.party != null) deferred.complete(snap)
                        }
                    }
                },
                onConnected = {},
            )
            if (!probe.awaitSubscribed(6_000L)) return PartyPreview(error = "network")
            handshakeScope.launch {
                runCatching { probe.send("preview_request", buildJsonObject { put("member_id", probeId) }) }
            }
            val snap = withTimeoutOrNull(replyTimeoutMs) { deferred.await() }
                ?: return PartyPreview(error = "party_not_found")
            val info = snap.party ?: return PartyPreview(error = "party_not_found")
            PartyPreview(
                media = info.media,
                host = snap.members.firstOrNull { it.id == info.hostMemberId },
                members = snap.members.size,
                maxMembers = info.maxMembers,
            )
        } finally {
            probe.close()
            handshakeJob.cancel()
        }
    }

    private suspend fun broadcastRoomState() {
        val party = _state.value.party ?: return
        if (!sessionRealtimeDirect || !party.isHost) return
        val snapshot = PartySnapshot(
            party = PartyInfo(
                id = party.id,
                code = party.code,
                hostMemberId = party.hostMemberId,
                hostOnly = party.hostOnly,
                media = party.media,
                playback = _playback.value,
                maxMembers = party.maxMembers,
            ),
            members = party.members,
            serverTimeMs = clock.nowMs(),
        )
        val presenceSnapshot = party.presence + (party.memberId to ownPresence(party))
        val payload = buildJsonObject {
            put("snapshot", PartyApi.json.encodeToJsonElement(PartySnapshot.serializer(), snapshot))
            put(
                "presence",
                PartyApi.json.encodeToJsonElement(
                    kotlinx.serialization.builtins.MapSerializer(
                        kotlinx.serialization.serializer<String>(),
                        PartyPresence.serializer(),
                    ),
                    presenceSnapshot,
                ),
            )
            if (party.sharing) {
                _sharedStream.value
                    ?.takeIf { it.mediaKey == party.media.key && isShareableStreamUrl(it.url) }
                    ?.let { stream ->
                        put("stream", PartyApi.json.encodeToJsonElement(PartyStream.serializer(), stream))
                    }
            }
        }
        runCatching { channel?.send("room_state", payload) }
    }

    private fun currentScopeActive(): Boolean = sessionScope?.isActive == true

    private fun updateParty(transform: (ActiveParty) -> ActiveParty) {
        _state.update { state -> state.party?.let { state.copy(party = transform(it)) } ?: state }
        persistActiveSession()
    }

    private fun restorePersistedSessionIfSignedIn() {
        val auth = AuthRepository.state.value
        if (auth is AuthState.Authenticated && !auth.isAnonymous) {
            scope.launch { restorePersistedSession() }
        }
    }

    private suspend fun restorePersistedSession() {
        val raw = AuthStorage.loadString(KEY_PERSISTED_PARTY_SESSION)?.trim().orEmpty()
        if (raw.isEmpty()) return
        val persisted = runCatching { PartyApi.json.decodeFromString<PersistedPartySession>(raw) }.getOrNull() ?: run {
            clearPersistedSession()
            return
        }
        mutex.withLock {
            if (_state.value.party != null) return@withLock
            val auth = AuthRepository.state.value
            if (auth !is AuthState.Authenticated || auth.isAnonymous) return@withLock
            sessionJoinedWithoutProfile = persisted.joinedWithoutProfile
            startSession(
                party = persisted.party.copy(connected = false),
                playback = persisted.playback,
                realtimeDirect = persisted.realtimeDirect,
            )
            persisted.sharedStream?.let { _sharedStream.value = it }
            if (!persisted.realtimeDirect) {
                val snapshot = runRemote { PartyApi.heartbeat(persisted.party.id, deviceId()) }
                snapshot?.let(::applySnapshot)
            }
        }
    }

    private fun persistActiveSession() {
        val party = _state.value.party
        if (party == null) {
            clearPersistedSession()
            return
        }
        val payload = PersistedPartySession(
            party = party.copy(connected = false, presence = emptyMap()),
            playback = _playback.value,
            sharedStream = _sharedStream.value,
            realtimeDirect = sessionRealtimeDirect,
            joinedWithoutProfile = sessionJoinedWithoutProfile,
        )
        runCatching { PartyApi.json.encodeToString(PersistedPartySession.serializer(), payload) }
            .getOrNull()
            ?.let { AuthStorage.saveString(KEY_PERSISTED_PARTY_SESSION, it) }
    }

    private fun clearPersistedSession() {
        AuthStorage.saveString(KEY_PERSISTED_PARTY_SESSION, null)
    }

    private suspend fun <T> runRemote(block: suspend () -> T): T? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            log.w(error) { "Watch party call failed" }
            null
        }

    private suspend fun identity(): PartyIdentity {
        val profile = ProfileRepository.state.value.activeProfile
        return PartyIdentity(
            deviceId = deviceId(),
            displayName = profile?.name?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: DEFAULT_NAME,
            avatarUrl = profile?.let { AvatarRepository.shareableImageUrl(it) }?.takeIf { it.startsWith("https://") && it.length <= 512 },
            avatarColor = profile?.avatarColorHex?.takeIf { COLOR_PATTERN.matches(it) },
            profileIndex = profile?.profileIndex,
        )
    }

    private fun deviceId(): String = SyncClientIdentity.currentClientId()

    private suspend fun sendStream(stream: PartyStream?) {
        val party = _state.value.party ?: return
        _sharedStream.value = stream
        persistActiveSession()
        val payload = buildJsonObject {
            put("member_id", party.memberId)
            put("stream", stream?.let { PartyApi.json.encodeToJsonElement(PartyStream.serializer(), it) } ?: JsonNull)
        }
        runCatching { channel?.send("stream", payload) }
        if (sessionRealtimeDirect && party.isHost && party.connected) {
            broadcastRoomState()
        }
    }

    private fun encodePlayback(playback: PartyPlayback): JsonObject =
        PartyApi.json.encodeToJsonElement(PartyPlayback.serializer(), playback).jsonObject

    private fun encodePresence(presence: PartyPresence): JsonObject =
        PartyApi.json.encodeToJsonElement(PartyPresence.serializer(), presence).jsonObject

    private fun <T> decode(element: JsonElement, serializer: KSerializer<T>): T? =
        runCatching { PartyApi.json.decodeFromJsonElement(serializer, element) }.getOrNull()

    private fun JsonObject.string(key: String): String? =
        (get(key) as? JsonPrimitive)?.contentOrNull

    private fun PartySnapshot.toActiveParty(): ActiveParty? {
        val info = party ?: return null
        val self = memberId ?: return null
        return ActiveParty(
            id = info.id,
            code = info.code,
            memberId = self,
            hostMemberId = info.hostMemberId,
            members = members,
            presence = emptyMap(),
            media = info.media,
            maxMembers = info.maxMembers,
            connected = false,
            hostOnly = info.hostOnly,
            sharing = true,
        )
    }

    private const val DEFAULT_NAME = "NavPlay"
    private val COLOR_PATTERN = Regex("^#[0-9A-Fa-f]{6}$")
    private val HEARTBEAT_INTERVAL = 2.minutes
    private val REALTIME_HEARTBEAT_INTERVAL = 8.seconds
    private val PERSIST_DELAY = 1.5.seconds
    private val COORDINATOR_TICK = 0.5.seconds
    private val RESUME_GRACE = 3.seconds
    private val WAIT_LIMIT = 15.seconds
    private val CLOCK_SAMPLE_GAP = 0.4.seconds
    private const val CLOCK_SAMPLES = 4
    private const val REALTIME_ROOM_PREFIX = "rt-"
    private const val REALTIME_MAX_MEMBERS = 8
    private const val REALTIME_CONNECT_TIMEOUT_MS = 8_000L
    private const val REALTIME_REPLY_TIMEOUT_MS = 7_000L
    private const val REALTIME_PREVIEW_TIMEOUT_MS = 3_500L
    private const val REALTIME_COLLISION_PROBE_MS = 650L
    private const val CODE_ALLOCATION_ATTEMPTS = 4
    private const val KEY_PERSISTED_PARTY_SESSION = "persisted_watch_party_session"
}

@Serializable
private data class PersistedPartySession(
    val party: ActiveParty,
    val playback: PartyPlayback? = null,
    val sharedStream: PartyStream? = null,
    val realtimeDirect: Boolean = false,
    val joinedWithoutProfile: Boolean = false,
)

fun normalizePartyCode(input: String): String =
    input.filter { it in PARTY_CODE_ALPHABET }

fun isValidPartyCode(input: String): Boolean = normalizePartyCode(input).length == PARTY_CODE_LENGTH

fun formatPartyCode(code: String): String = normalizePartyCode(code)

fun partyInviteLink(code: String): String =
    if (ServerConfigurationRepository.active.value.isCustom) "navplay://party/$code" else "$NAVPLAY_WEB_BASE_URL/party/$code"

const val PARTY_CODE_LENGTH = 3
private const val PARTY_CODE_ALPHABET = "0123456789"
