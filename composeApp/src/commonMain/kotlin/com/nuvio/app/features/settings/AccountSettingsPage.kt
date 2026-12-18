package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.auth.AuthRepository
import com.nuvio.app.core.auth.AuthState
import com.nuvio.app.core.auth.TvLinkCoordinator
import com.nuvio.app.core.auth.rememberTvQrScannerLauncher
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.NuvioPrimaryButton
import com.nuvio.app.core.ui.NuvioStatusModal
import com.nuvio.app.core.ui.NuvioSurfaceCard
import com.nuvio.app.core.ui.NuvioTokens
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassCard
import com.nuvio.app.core.ui.glass.GlassChip
import com.nuvio.app.core.ui.nuvio
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_cancel
import nuvio.composeapp.generated.resources.compose_settings_page_account
import nuvio.composeapp.generated.resources.auth_account_deletion_failed
import nuvio.composeapp.generated.resources.settings_account_delete_account
import nuvio.composeapp.generated.resources.settings_account_delete_account_description
import nuvio.composeapp.generated.resources.settings_account_delete_confirm_message
import nuvio.composeapp.generated.resources.settings_account_delete_confirm_title
import nuvio.composeapp.generated.resources.settings_account_email
import nuvio.composeapp.generated.resources.settings_account_not_signed_in
import nuvio.composeapp.generated.resources.settings_account_sign_out
import nuvio.composeapp.generated.resources.settings_account_sign_out_confirm_message
import nuvio.composeapp.generated.resources.settings_account_sign_out_confirm_title
import nuvio.composeapp.generated.resources.settings_account_status
import nuvio.composeapp.generated.resources.settings_account_status_anonymous
import nuvio.composeapp.generated.resources.settings_account_status_signed_in
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.accountSettingsContent(
    isTablet: Boolean,
) {
    item {
        AccountSettingsBody(isTablet = isTablet)
    }
}

@Composable
private fun AccountSettingsBody(
    isTablet: Boolean,
) {
    val authState by AuthRepository.state.collectAsStateWithLifecycle()
    val authError by AuthRepository.error.collectAsStateWithLifecycle()
    val authNotice by AuthRepository.notice.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteErrorMessage by remember { mutableStateOf<String?>(null) }
    val deleteAccountFallbackMessage = stringResource(Res.string.auth_account_deletion_failed)
    val canDeleteAccount = AppFeaturePolicy.accountDeletionEnabled &&
        authState is AuthState.Authenticated &&
        (authState as? AuthState.Authenticated)?.isAnonymous != true
    val needsAccountSetup = authState !is AuthState.Authenticated || (authState as? AuthState.Authenticated)?.isAnonymous == true

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NuvioSurfaceCard {
            Text(
                text = stringResource(Res.string.compose_settings_page_account),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(14.dp))

            when (val state = authState) {
                is AuthState.Authenticated -> {
                    AccountInfoRow(
                        label = stringResource(Res.string.settings_account_status),
                        value = if (state.isAnonymous) {
                            stringResource(Res.string.settings_account_status_anonymous)
                        } else {
                            stringResource(Res.string.settings_account_status_signed_in)
                        },
                        valueColor = MaterialTheme.colorScheme.primary,
                    )
                    state.email?.takeUnless { state.isAnonymous }?.let { email ->
                        Spacer(modifier = Modifier.height(8.dp))
                        AccountInfoRow(
                            label = stringResource(Res.string.settings_account_email),
                            value = email,
                        )
                    }
                }
                else -> {
                    Text(
                        text = stringResource(Res.string.settings_account_not_signed_in),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (needsAccountSetup) {
            AccountGoogleSignInCard(
                authError = authError,
                authNotice = authNotice,
            )
        } else {
            val signedInUserId = (authState as? AuthState.Authenticated)?.userId.orEmpty()
            if (signedInUserId.isNotBlank()) {
                AccountTvLinkCard(userId = signedInUserId)
            }
        }

        NuvioPrimaryButton(
            text = stringResource(Res.string.settings_account_sign_out),
            onClick = { showSignOutConfirm = true },
        )

        if (canDeleteAccount) {
            DeleteAccountCard(
                errorMessage = deleteErrorMessage,
                onDeleteClick = {
                    deleteErrorMessage = null
                    showDeleteConfirm = true
                },
            )
        }
    }

    NuvioStatusModal(
        title = stringResource(Res.string.settings_account_sign_out_confirm_title),
        message = stringResource(Res.string.settings_account_sign_out_confirm_message),
        isVisible = showSignOutConfirm,
        confirmText = stringResource(Res.string.settings_account_sign_out),
        dismissText = stringResource(Res.string.action_cancel),
        onConfirm = {
            showSignOutConfirm = false
            scope.launch { AuthRepository.signOut() }
        },
        onDismiss = { showSignOutConfirm = false },
    )

    NuvioStatusModal(
        title = stringResource(Res.string.settings_account_delete_confirm_title),
        message = stringResource(Res.string.settings_account_delete_confirm_message),
        isVisible = showDeleteConfirm,
        isBusy = isDeletingAccount,
        destructive = true,
        confirmText = stringResource(Res.string.settings_account_delete_account),
        dismissText = stringResource(Res.string.action_cancel),
        onConfirm = {
            if (isDeletingAccount) return@NuvioStatusModal
            isDeletingAccount = true
            scope.launch {
                val result = AuthRepository.deleteAccount()
                isDeletingAccount = false
                showDeleteConfirm = false
                deleteErrorMessage = if (result.isSuccess) {
                    null
                } else {
                    AuthRepository.error.value
                        ?: result.exceptionOrNull()?.message
                        ?: deleteAccountFallbackMessage
                }
            }
        },
        onDismiss = {
            if (!isDeletingAccount) {
                showDeleteConfirm = false
            }
        },
    )
}

@Composable
private fun DeleteAccountCard(
    errorMessage: String?,
    onDeleteClick: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio

    NuvioSurfaceCard {
        Text(
            text = stringResource(Res.string.settings_account_delete_account),
            style = MaterialTheme.typography.titleMedium,
            color = tokens.colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(Res.string.settings_account_delete_account_description),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.textMuted,
        )
        errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.danger,
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onDeleteClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(NuvioTokens.Space.s48 + NuvioTokens.Space.s4),
            shape = tokens.shapes.button,
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.colors.danger,
                contentColor = tokens.colors.textInverse,
            ),
        ) {
            Text(
                text = stringResource(Res.string.settings_account_delete_account),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AccountInfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = valueColor,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccountGoogleSignInCard(
    authError: String?,
    authNotice: String?,
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var isSubmitting by remember { mutableStateOf(false) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val activeServer by com.nuvio.app.core.network.ServerConfigurationRepository.active.collectAsStateWithLifecycle()
    val cloudConfigured = AuthRepository.isCloudAuthConfigured()
    var showServerSetup by rememberSaveable(cloudConfigured) { mutableStateOf(!cloudConfigured) }
    var supabaseUrl by rememberSaveable { mutableStateOf(activeServer.backendUrl) }
    var supabaseAnonKey by rememberSaveable { mutableStateOf(activeServer.publishableKey) }
    var serverMessage by rememberSaveable { mutableStateOf<String?>(null) }

    fun signInWithGoogle() {
        if (isSubmitting) return
        localError = null
        AuthRepository.clearError()
        AuthRepository.clearNotice()
        isSubmitting = true
        scope.launch {
            AuthRepository.getGoogleSignInUrl()
                .onSuccess { url ->
                    runCatching { uriHandler.openUri(url) }
                        .onFailure { err ->
                            localError = err.message ?: "Unable to open Google sign-in."
                        }
                }
            isSubmitting = false
        }
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Sign In with Google",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Link your Google account to save and sync your addons, plugins, settings, profiles, and watch progress across devices.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val displayError = localError ?: authError
            if (displayError != null) {
                Text(
                    text = displayError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (authNotice != null) {
                Text(
                    text = authNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            GlassButton(
                onClick = ::signInWithGoogle,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isSubmitting) "Opening Google..." else "Continue with Google",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            val allowServerSetup = AppFeaturePolicy.customServerConnectionsEnabled || !cloudConfigured
            if (allowServerSetup) {
                GlassChip(
                    label = if (showServerSetup) "Hide Supabase Server Setup" else "Supabase Server Credentials",
                    selected = showServerSetup,
                    onClick = { showServerSetup = !showServerSetup },
                )
            }

            if (allowServerSetup && showServerSetup) {
                Text(
                    text = if (cloudConfigured) {
                        "Connected Supabase: ${activeServer.backendUrl}"
                    } else {
                        "Supabase URL & Anon Key are required for Google Sign-In."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = supabaseUrl,
                    onValueChange = {
                        supabaseUrl = it
                        serverMessage = null
                    },
                    label = { Text("Supabase URL (https://xxx.supabase.co)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = supabaseAnonKey,
                    onValueChange = {
                        supabaseAnonKey = it
                        serverMessage = null
                    },
                    label = { Text("Supabase Anon / Publishable Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                serverMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                GlassButton(
                    onClick = {
                        val url = supabaseUrl.trim().trimEnd('/')
                        val key = supabaseAnonKey.trim()
                        if (!url.startsWith("https://") || key.isBlank()) {
                            localError = "Enter a valid https:// Supabase URL and Anon Key."
                            return@GlassButton
                        }
                        val saved = com.nuvio.app.core.network.ServerConfigurationRepository.saveCustom(
                            com.nuvio.app.core.network.ServerConfiguration(
                                backendUrl = url,
                                publishableKey = key,
                                capabilities = com.nuvio.app.core.network.ServerCapabilities(
                                    emailPasswordAuth = false,
                                    tvLogin = true,
                                    watchParty = true,
                                ),
                                isCustom = true,
                            ),
                        )
                        if (saved) {
                            scope.launch {
                                AuthRepository.prepareForServerSwitch()
                                AuthRepository.reinitialize()
                            }
                            localError = null
                            serverMessage = "Supabase server saved! You can now sign in with Google."
                            com.nuvio.app.core.ui.NuvioToastController.show("Supabase server connected")
                        } else {
                            localError = "Could not save server configuration."
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Save & Connect Supabase", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AccountTvLinkCard(userId: String) {
    val accountCode = remember(userId) { TvLinkCoordinator.uniqueAccountCode(userId) }
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var tvLinkStatus by remember { mutableStateOf<String?>("Ready — enter this code on NavPlay TV or scan its QR") }
    var isLinking by remember { mutableStateOf(false) }

    LaunchedEffect(accountCode) {
        runCatching {
            TvLinkCoordinator.listenForAccountCodeRequests(accountCode) { status ->
                tvLinkStatus = status
            }
        }
    }

    val scanQr = rememberTvQrScannerLauncher { scannedRaw ->
        val parsed = TvLinkCoordinator.parseTvQrPayload(scannedRaw)
        if (parsed == null) {
            tvLinkStatus = "Invalid NavPlay TV QR code."
            return@rememberTvQrScannerLauncher
        }
        isLinking = true
        tvLinkStatus = "Linking TV..."
        scope.launch {
            val result = TvLinkCoordinator.approveTvSession(parsed.first, parsed.second)
            isLinking = false
            tvLinkStatus = if (result.isSuccess) {
                com.nuvio.app.core.ui.NuvioToastController.show("NavPlay TV signed in!")
                "NavPlay TV linked successfully!"
            } else {
                result.exceptionOrNull()?.message ?: "Failed to link TV."
            }
        }
    }

    NuvioSurfaceCard {
        Text(
            text = "Link NavPlay TV",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Use this unique account code on NavPlay TV (keep this screen open) or scan the QR code displayed on your TV.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "UNIQUE TV CODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = accountCode,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            GlassButton(
                onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(accountCode))
                    com.nuvio.app.core.ui.NuvioToastController.show("Copied $accountCode")
                },
            ) {
                Text("Copy Code")
            }
        }
        if (scanQr != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = scanQr,
                enabled = !isLinking,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isLinking) "Linking TV..." else "Scan TV QR Code",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        tvLinkStatus?.let { status ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
