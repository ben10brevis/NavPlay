package com.nuvio.app.core.auth

import co.touchlab.kermit.Logger
import com.nuvio.app.core.network.ServerConfigurationRepository
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.core.storage.LocalAccountDataCleaner
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString

private const val KEY_HAD_ACCOUNT_SESSION = "had_account_session"
private const val KEY_SIGNED_OUT_NOTICE = "signed_out_notice"
private const val KEY_CACHED_ACCOUNT_USER_ID = "cached_account_user_id"
private const val KEY_CACHED_ACCOUNT_EMAIL = "cached_account_email"

object AuthRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val log = Logger.withTag("AuthRepository")

    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private var initialized = false
    private var sessionStatusJob: Job? = null
    private var validatedRemoteUserId: String? = null
    private val refreshMutex = Mutex()

    fun initialize() {
        if (initialized) return
        initialized = true

        val savedAnonId = AuthStorage.loadAnonymousUserId()
        if (savedAnonId != null) {
            _state.value = AuthState.Authenticated(
                userId = savedAnonId,
                email = null,
                isAnonymous = true,
            )
        } else {
            val cachedSessionUser = runCatching { SupabaseProvider.client.auth.currentSessionOrNull()?.user }.getOrNull()
            if (cachedSessionUser != null && cachedSessionUser.id.isNotBlank()) {
                saveCachedAccount(cachedSessionUser.id, cachedSessionUser.email)
                _state.value = AuthState.Authenticated(
                    userId = cachedSessionUser.id,
                    email = cachedSessionUser.email,
                    isAnonymous = false,
                )
            } else if (AuthStorage.loadFlag(KEY_HAD_ACCOUNT_SESSION)) {
                val cachedUserId = AuthStorage.loadString(KEY_CACHED_ACCOUNT_USER_ID)?.trim().orEmpty()
                if (cachedUserId.isNotEmpty()) {
                    _state.value = AuthState.Authenticated(
                        userId = cachedUserId,
                        email = AuthStorage.loadString(KEY_CACHED_ACCOUNT_EMAIL),
                        isAnonymous = false,
                    )
                }
            }
        }

        sessionStatusJob = scope.launch {
            if (AuthStorage.loadFlag(KEY_SIGNED_OUT_NOTICE)) {
                runCatching { getString(Res.string.auth_notice_signed_out) }
                    .getOrNull()
                    ?.let { _error.value = it }
            }
            runCatching {
                SupabaseProvider.client.auth.sessionStatus.collect { status ->
                    if (AuthStorage.loadAnonymousUserId() != null) return@collect
                    when (status) {
                        is SessionStatus.Authenticated -> {
                            val user = status.session.user
                            val userId = user?.id.orEmpty().ifBlank {
                                AuthStorage.loadString(KEY_CACHED_ACCOUNT_USER_ID).orEmpty()
                            }
                            val email = user?.email ?: AuthStorage.loadString(KEY_CACHED_ACCOUNT_EMAIL)
                            if (userId.isNotBlank()) {
                                AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, true)
                                AuthStorage.saveFlag(KEY_SIGNED_OUT_NOTICE, false)
                                saveCachedAccount(userId, email)
                                _state.value = AuthState.Authenticated(
                                    userId = userId,
                                    email = email,
                                    isAnonymous = false,
                                )
                                validateRemoteSession(userId)
                            }
                        }
                        is SessionStatus.NotAuthenticated -> {
                            if (status.isSignOut) {
                                if (AuthStorage.loadFlag(KEY_HAD_ACCOUNT_SESSION)) {
                                    resetAfterLostSession()
                                } else {
                                    _state.value = AuthState.Unauthenticated
                                }
                            } else if (AuthStorage.loadFlag(KEY_HAD_ACCOUNT_SESSION)) {
                                // Supabase can briefly emit NotAuthenticated(isSignOut=false) on cold wake
                                // or while restoring/refreshing a persisted session. Attempt recovery before
                                // clearing local auth so we never transiently sign out then re-sign in.
                                handleTransientNotAuthenticated()
                            } else {
                                _state.value = AuthState.Unauthenticated
                            }
                        }
                        is SessionStatus.Initializing -> {
                            if (AuthStorage.loadAnonymousUserId() == null && _state.value !is AuthState.Authenticated) {
                                _state.value = AuthState.Loading
                            }
                        }
                        is SessionStatus.RefreshFailure -> {
                            // Keep cached authenticated state across transient refresh failures (e.g. offline/background wake).
                            val cachedUser = runCatching { SupabaseProvider.client.auth.currentSessionOrNull()?.user }.getOrNull()
                            if (cachedUser != null && cachedUser.id.isNotBlank()) {
                                saveCachedAccount(cachedUser.id, cachedUser.email)
                                _state.value = AuthState.Authenticated(
                                    userId = cachedUser.id,
                                    email = cachedUser.email,
                                    isAnonymous = false,
                                )
                            } else if (_state.value !is AuthState.Authenticated && AuthStorage.loadFlag(KEY_HAD_ACCOUNT_SESSION)) {
                                val cachedUserId = AuthStorage.loadString(KEY_CACHED_ACCOUNT_USER_ID)?.trim().orEmpty()
                                if (cachedUserId.isNotEmpty()) {
                                    _state.value = AuthState.Authenticated(
                                        userId = cachedUserId,
                                        email = AuthStorage.loadString(KEY_CACHED_ACCOUNT_EMAIL),
                                        isAnonymous = false,
                                    )
                                } else if (_state.value is AuthState.Loading) {
                                    _state.value = AuthState.Unauthenticated
                                }
                            } else if (_state.value is AuthState.Loading) {
                                _state.value = AuthState.Unauthenticated
                            }
                        }
                    }
                }
            }.onFailure { e ->
                if (e is CancellationException) throw e
                log.e(e) { "Auth session status collection failed; preserving cached state if available" }
                if (_state.value is AuthState.Loading) {
                    _state.value = AuthState.Unauthenticated
                }
            }
        }
    }

    private fun saveCachedAccount(userId: String, email: String?) {
        if (userId.isBlank()) return
        AuthStorage.saveString(KEY_CACHED_ACCOUNT_USER_ID, userId)
        AuthStorage.saveString(KEY_CACHED_ACCOUNT_EMAIL, email)
    }

    private fun clearCachedAccount() {
        AuthStorage.saveString(KEY_CACHED_ACCOUNT_USER_ID, null)
        AuthStorage.saveString(KEY_CACHED_ACCOUNT_EMAIL, null)
    }

    private suspend fun handleTransientNotAuthenticated() {
        val recovered = runCatching {
            refreshMutex.withLock {
                val auth = SupabaseProvider.client.auth
                if (auth.currentSessionOrNull() == null) {
                    runCatching { auth.loadFromStorage() }
                }
                val session = auth.currentSessionOrNull()
                if (session != null) {
                    val user = session.user
                    val userId = user?.id.orEmpty().ifBlank {
                        AuthStorage.loadString(KEY_CACHED_ACCOUNT_USER_ID).orEmpty()
                    }
                    val email = user?.email ?: AuthStorage.loadString(KEY_CACHED_ACCOUNT_EMAIL)
                    if (userId.isNotBlank()) {
                        saveCachedAccount(userId, email)
                        _state.value = AuthState.Authenticated(
                            userId = userId,
                            email = email,
                            isAnonymous = false,
                        )
                    }
                    return@withLock true
                }
                false
            }
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            false
        }
        if (recovered) return

        if (SupabaseProvider.client.auth.currentSessionOrNull() == null) {
            resetAfterLostSession()
        }
    }

    suspend fun ensureSessionFreshOnForeground() {
        val current = _state.value as? AuthState.Authenticated ?: return
        if (current.isAnonymous) return
        runCatching {
            refreshMutex.withLock {
                val auth = SupabaseProvider.client.auth
                val session = auth.currentSessionOrNull()
                if (session == null) {
                    auth.loadFromStorage()
                }
                val loaded = auth.currentSessionOrNull() ?: return@withLock
                val tokenBefore = loaded.accessToken
                runCatching { auth.retrieveUserForCurrentSession(false) }
                    .onFailure { e ->
                        if (e is CancellationException) throw e
                        if (e.isJwtExpiredError() || e.findCause<RestException>()?.statusCode == 401) {
                            val tokenAfter = auth.currentSessionOrNull()?.accessToken
                            if (tokenAfter != null && tokenAfter != tokenBefore) return@onFailure
                            runCatching { auth.refreshCurrentSession() }.onFailure { refreshErr ->
                                if (refreshErr is CancellationException) throw refreshErr
                                if (refreshErr.isInvalidRefreshError() || refreshErr.isDeletedAccountError()) {
                                    clearLocalSessionAfterRemoteInvalidation()
                                }
                            }
                        }
                    }
            }
        }
    }

    private suspend fun validateRemoteSession(userId: String): Boolean {
        if (userId.isBlank() || validatedRemoteUserId == userId) return true

        val tokenBefore = runCatching { SupabaseProvider.client.auth.currentSessionOrNull()?.accessToken }.getOrNull()
        return runCatching {
            SupabaseProvider.client.auth.retrieveUserForCurrentSession(false)
            validatedRemoteUserId = userId
            true
        }.getOrElse { e ->
            val invalid = if (e.isJwtExpiredError() || e.findCause<RestException>()?.statusCode == 401) {
                refreshRejected(tokenBefore)
            } else {
                e.isInvalidSessionError()
            }
            if (invalid) {
                log.w(e) { "Stored Supabase session no longer belongs to an active account; clearing local auth" }
                clearLocalSessionAfterRemoteInvalidation()
                false
            } else {
                log.w(e) { "Unable to validate stored Supabase session; keeping cached auth state" }
                true
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun signInAnonymously() {
        _error.value = null
        val userId = Uuid.random().toString()
        AuthStorage.saveAnonymousUserId(userId)
        _state.value = AuthState.Authenticated(
            userId = userId,
            email = null,
            isAnonymous = true,
        )
    }

    fun isCloudAuthConfigured(): Boolean {
        val config = ServerConfigurationRepository.active.value
        val url = config.backendUrl.trim()
        val key = config.publishableKey.trim()
        return url.isNotBlank() &&
            key.isNotBlank() &&
            !url.contains("localhost", ignoreCase = true) &&
            !url.contains("127.0.0.1")
    }

    suspend fun signUpWithEmail(email: String, password: String): Result<Unit> = runCatching {
        _error.value = null
        _notice.value = null
        if (!isCloudAuthConfigured()) {
            error("Supabase server is not configured yet. Enter your Supabase URL & Anon Key in Account Server Setup, or use Continue Without Account.")
        }
        val trimmedEmail = email.trim()
        SupabaseProvider.client.auth.signUpWith(
            provider = Email,
            redirectUrl = AUTH_CALLBACK_URL,
        ) {
            this.email = trimmedEmail
            this.password = password
        }
        val session = SupabaseProvider.client.auth.currentSessionOrNull()
        val user = session?.user
        if (session != null && user != null) {
            AuthStorage.clearAnonymousUserId()
            AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, true)
            AuthStorage.saveFlag(KEY_SIGNED_OUT_NOTICE, false)
            validatedRemoteUserId = user.id
            saveCachedAccount(user.id, user.email ?: trimmedEmail)
            _state.value = AuthState.Authenticated(
                userId = user.id,
                email = user.email ?: trimmedEmail,
                isAnonymous = false,
            )
        } else {
            _notice.value = "Account created! Check your email to verify, then sign in."
        }
        Unit
    }.onFailure { e ->
        log.e(e) { "Email sign-up failed" }
        _error.value = e.safeAuthErrorDescription()
            ?: getString(Res.string.auth_sign_up_failed)
    }

    suspend fun signInWithEmail(email: String, password: String): Result<Unit> = runCatching {
        _error.value = null
        _notice.value = null
        if (!isCloudAuthConfigured()) {
            error("Supabase server is not configured yet. Enter your Supabase URL & Anon Key in Account Server Setup, or use Continue Without Account.")
        }
        val trimmedEmail = email.trim()
        SupabaseProvider.client.auth.signInWith(Email) {
            this.email = trimmedEmail
            this.password = password
        }
        AuthStorage.clearAnonymousUserId()
        AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, true)
        AuthStorage.saveFlag(KEY_SIGNED_OUT_NOTICE, false)
        val user = SupabaseProvider.client.auth.currentSessionOrNull()?.user
        if (user != null) {
            validatedRemoteUserId = user.id
            saveCachedAccount(user.id, user.email ?: trimmedEmail)
            _state.value = AuthState.Authenticated(
                userId = user.id,
                email = user.email ?: trimmedEmail,
                isAnonymous = false,
            )
        }
        Unit
    }.onFailure { e ->
        log.e(e) { "Email sign-in failed" }
        _error.value = e.safeAuthErrorDescription()
            ?: getString(Res.string.auth_sign_in_failed)
    }

    suspend fun signOut(): Result<Unit> {
        _error.value = null
        val anonymousRead = runCatching { AuthStorage.loadAnonymousUserId() }
        val wasAnonymous = anonymousRead.getOrNull() != null
        val anonymousClear = runCatching { AuthStorage.clearAnonymousUserId() }
        AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, false)
        AuthStorage.saveFlag(KEY_SIGNED_OUT_NOTICE, false)
        clearCachedAccount()
        validatedRemoteUserId = null
        val remoteSignOut = if (wasAnonymous) {
            Result.success(Unit)
        } else {
            runCatching { SupabaseProvider.client.auth.signOut() }
        }

        val fallbackSessionClear = if (remoteSignOut.isFailure) {
            runCatching { SupabaseProvider.client.auth.clearSession() }
                .onFailure { error -> log.w(error) { "Failed to clear Supabase session after sign-out failure" } }
        } else {
            Result.success(Unit)
        }
        val localCleanup = runCatching { LocalAccountDataCleaner.wipe() }
        _state.value = AuthState.Unauthenticated

        val failure = anonymousRead.exceptionOrNull()
            ?: anonymousClear.exceptionOrNull()
            ?: remoteSignOut.exceptionOrNull()
            ?: fallbackSessionClear.exceptionOrNull()
            ?: localCleanup.exceptionOrNull()
        val cancellation = remoteSignOut.exceptionOrNull() as? CancellationException
            ?: fallbackSessionClear.exceptionOrNull() as? CancellationException
        if (cancellation != null) throw cancellation
        return if (failure == null) {
            Result.success(Unit)
        } else {
            log.e(failure) { "Sign-out did not complete cleanly; all local cleanup steps were attempted" }
            _error.value = failure.message ?: runCatching {
                getString(Res.string.auth_sign_out_failed)
            }.getOrDefault("Sign out failed")
            Result.failure(failure)
        }
    }

    suspend fun prepareForServerSwitch(): Result<Unit> {
        _error.value = null
        val anonymousClear = runCatching { AuthStorage.clearAnonymousUserId() }
        AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, false)
        clearCachedAccount()
        validatedRemoteUserId = null
        val sessionClear = runCatching { SupabaseProvider.client.auth.clearSession() }
        _state.value = AuthState.Unauthenticated
        val failure = anonymousClear.exceptionOrNull() ?: sessionClear.exceptionOrNull()
        val cancellation = sessionClear.exceptionOrNull() as? CancellationException
        if (cancellation != null) throw cancellation
        return if (failure == null) Result.success(Unit) else Result.failure(failure)
    }

    fun reinitialize() {
        sessionStatusJob?.cancel()
        sessionStatusJob = null
        initialized = false
        validatedRemoteUserId = null
        _state.value = AuthState.Loading
        scope.launch {
            SupabaseProvider.reset()
            initialize()
        }
    }

    suspend fun signOutIfSessionInvalid(error: Throwable, source: String): Boolean {
        val tokenBefore = runCatching { SupabaseProvider.client.auth.currentSessionOrNull()?.accessToken }.getOrNull()
        val invalid = if (error.isJwtExpiredError() || error.findCause<RestException>()?.statusCode == 401) {
            refreshRejected(tokenBefore)
        } else {
            error.isDeletedAccountError()
        }
        if (!invalid) return false

        log.w(error) { "$source failed because the current Supabase account/session is no longer valid; clearing local auth" }
        clearLocalSessionAfterRemoteInvalidation()
        return true
    }

    private suspend fun refreshRejected(tokenBefore: String? = null): Boolean = refreshMutex.withLock {
        val currentToken = runCatching { SupabaseProvider.client.auth.currentSessionOrNull()?.accessToken }.getOrNull()
        if (tokenBefore != null && currentToken != null && currentToken != tokenBefore) {
            return@withLock false
        }
        try {
            SupabaseProvider.client.auth.refreshCurrentSession()
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            log.w(e) { "Supabase session refresh failed" }
            e.isInvalidRefreshError() || e.isDeletedAccountError()
        }
    }

    private suspend fun clearLocalSessionAfterRemoteInvalidation() {
        AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, false)
        clearCachedAccount()
        runCatching {
            SupabaseProvider.client.auth.clearSession()
        }.onFailure { e ->
            log.w(e) { "Failed to clear Supabase session after remote invalidation; continuing local reset" }
        }
        resetAfterLostSession()
    }

    private suspend fun resetAfterLostSession() {
        val notice = runCatching { getString(Res.string.auth_notice_signed_out) }.getOrNull()
        AuthStorage.clearAnonymousUserId()
        clearCachedAccount()
        validatedRemoteUserId = null
        val localCleanup = runCatching { LocalAccountDataCleaner.wipe() }
        AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, false)
        AuthStorage.saveFlag(KEY_SIGNED_OUT_NOTICE, true)
        _error.value = notice
        _state.value = AuthState.Unauthenticated
        localCleanup.onFailure { error ->
            log.e(error) { "Local account cleanup failed after losing the session" }
        }
    }

    suspend fun deleteAccount(): Result<Unit> = runCatching {
        _error.value = null
        SupabaseProvider.client.functions.invoke("delete-account")
        AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, false)
        clearCachedAccount()
        SupabaseProvider.client.auth.signOut()
        validatedRemoteUserId = null
        try {
            LocalAccountDataCleaner.wipe()
        } finally {
            _state.value = AuthState.Unauthenticated
        }
    }.onFailure { e ->
        log.e(e) { "Account deletion failed" }
        _error.value = e.message ?: getString(Res.string.auth_account_deletion_failed)
    }

    fun clearError() {
        _error.value = null
    }

    fun clearNotice() {
        _notice.value = null
    }

    suspend fun handleAuthDeepLink(url: String): Boolean {
        val normalized = url.trim()
        if (!normalized.contains("auth/callback", ignoreCase = true) &&
            !normalized.contains("access_token=", ignoreCase = true) &&
            !normalized.contains("code=", ignoreCase = true)
        ) {
            return false
        }

        val params = parseUrlParams(normalized)
        val errorDesc = params["error_description"] ?: params["error"]
        if (!errorDesc.isNullOrBlank()) {
            _error.value = errorDesc.replace('+', ' ')
            return true
        }

        return runCatching {
            val code = params["code"]
            val accessToken = params["access_token"]
            val refreshToken = params["refresh_token"]
            when {
                !code.isNullOrBlank() -> {
                    SupabaseProvider.client.auth.exchangeCodeForSession(code)
                }
                !accessToken.isNullOrBlank() -> {
                    SupabaseProvider.client.auth.importAuthToken(
                        accessToken = accessToken,
                        refreshToken = refreshToken.orEmpty(),
                    )
                }
                else -> return false
            }
            AuthStorage.clearAnonymousUserId()
            AuthStorage.saveFlag(KEY_HAD_ACCOUNT_SESSION, true)
            AuthStorage.saveFlag(KEY_SIGNED_OUT_NOTICE, false)
            val user = SupabaseProvider.client.auth.currentSessionOrNull()?.user
            if (user != null) {
                validatedRemoteUserId = user.id
                saveCachedAccount(user.id, user.email)
                _state.value = AuthState.Authenticated(
                    userId = user.id,
                    email = user.email,
                    isAnonymous = false,
                )
            }
            _error.value = null
            _notice.value = "Email verified and signed in!"
            true
        }.getOrElse { e ->
            log.e(e) { "Failed to complete email verification deep link" }
            _error.value = e.safeAuthErrorDescription() ?: "Email verification failed."
            true
        }
    }

    private fun parseUrlParams(url: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val queryPart = url.substringAfter('?', "").substringBefore('#')
        val fragmentPart = url.substringAfter('#', "")
        listOf(queryPart, fragmentPart).forEach { part ->
            if (part.isNotBlank()) {
                part.split('&').forEach { pair ->
                    val idx = pair.indexOf('=')
                    if (idx > 0) {
                        val key = pair.substring(0, idx)
                        val value = pair.substring(idx + 1)
                        result[key] = value
                    }
                }
            }
        }
        return result
    }

    private const val AUTH_CALLBACK_URL = "navplay://auth/callback"

    private fun Throwable.safeAuthErrorDescription(): String? =
        findCause<AuthRestException>()
            ?.errorDescription
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: findCause<RestException>()
                ?.description
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: message?.trim()?.takeIf { it.isNotEmpty() }
}
