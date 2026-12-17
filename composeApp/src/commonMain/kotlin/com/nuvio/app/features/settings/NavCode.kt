package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.NuvioModalBottomSheet
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.glass.GlassButton
import com.nuvio.app.core.ui.glass.GlassTextField
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.plugins.AddPluginRepositoryResult
import com.nuvio.app.features.plugins.PluginRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.addon_already_installed
import nuvio.composeapp.generated.resources.settings_navcode_apply
import nuvio.composeapp.generated.resources.settings_navcode_applying
import nuvio.composeapp.generated.resources.settings_navcode_invalid_code
import nuvio.composeapp.generated.resources.settings_navcode_invalid_format
import nuvio.composeapp.generated.resources.settings_navcode_placeholder
import nuvio.composeapp.generated.resources.settings_navcode_sheet_subtitle
import nuvio.composeapp.generated.resources.settings_navcode_title
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal data class NavCodeBundle(
    val code: String,
    val label: String,
    val addonManifestUrls: List<String> = emptyList(),
    val pluginRepositoryUrls: List<String> = emptyList(),
)

internal data class NavCodeApplyResult(
    val bundleLabel: String,
    val addonsAdded: Int,
    val addonsAlreadyInstalled: Int,
    val addonsFailed: Int,
    val pluginsAdded: Int,
    val pluginsAlreadyInstalled: Int,
    val pluginsFailed: Int,
    val errors: List<String> = emptyList(),
)

internal sealed interface NavCodeApplyOutcome {
    data object InvalidFormat : NavCodeApplyOutcome
    data object UnknownCode : NavCodeApplyOutcome
    data class Applied(val result: NavCodeApplyResult) : NavCodeApplyOutcome
}

internal object NavCodeRegistry {
    private const val CODE_LENGTH = 6
    private const val SECRET_KEY = "NavPlaySecretNavCode"

    // Secret bundles are stored as XOR+Base64 encoded payloads keyed by SHA-like FNV-1a digest
    // of the 6-digit code so manifest/plugin URLs and codes are not exposed as plaintext.
    private val secretBundles: List<SecretNavCodeEntry> = listOf(
        SecretNavCodeEntry(
            codeDigest = "59600675",
            encodedLabel = "AAAAAAAAAHM1ERcWETo=",
            encodedAddonUrls = listOf(
                "JhUCIB9bVnwGDRETETwSE20LFAFUQhxcRlIZO04GD1sXST5UFkoJAH0PDzMISwhbX1tVUUZCYAsFPwI=",
                "JhUCIB9bVnwIAFwIFT0OHSxBCgBOHhcEdhAEfBUTdV5TXGAkRkBXGyBERHFKViYfAwBeUVFfLycaPxsxCzwdGicXGGtTRGZcJUAIAxcBBhAEDUREYgEEHToEJR4KAx4TGTsWNARJQkVcRlETfFNTYy1ES2FAUUBAQwpOGyIBDQNfQkYdXkZZIA==",
                "JhUCIB9bVnwGAgYEGCEGWC0aEgxVH0ZFG1hXIAgQNR8VVzkWDBw=",
                "JhUCIB9bVnwKExcLBzsDAiobCABJHEQAGkZCPAQbfgUOVj4EDRsDET0VWCkcCws=",
                "JhUCIB9bVnwRDAAXESAVHyxBFxFIVF8dUkBYYRIZIhhcCjYABxcXBw==",
                "JhUCIB9bVnwIBgYAGzwHGTEbDABNVFdRRxtbJwUYOQsJDToCDRsREWAME2wKHS9QaGV9W29hHDEUPRRUMDkVDisyDDQ7JTQGB1dOQVF1fllUCTceM143PjIyG0I/LAcIOS09HQFtZEF6Wn9aLDZPYjY3Kyo8OzwKPSQRGxo4HB9gYkVaV1hgOgNFCgA0SxURADUdGC0YP3U1CSNJUgBmR3xbCBIUF1VSKAQ3UhAtJScuGBEWADJvQnteYgFvfBlHCis0AwEmKkQ/GQgSFXE6FyxXZ0dqY39FFDc4PDU0Kz8AIDtTLiMnBSBdMRZzX3xcVgZSFANFBhU1LgUOAiUgHQEMLCsNLCtWfXF5AVcFGBgiBzoKGAQjLigyECY4RS8hBldoXXtZRFhvGRkMCj8WEDEyDwcwRhgNLAQ5HQZDeAR+d0JfLDYwZDkMLykBNApVFzcoQA4sEwxYZnQHYXJgNzQbBhYDSytUBzUJAiwIP3UiJxJTUl9lTlcENlASFwAXGz0oCj0JBycvMTAGKCZzSX93U0JVDSsSHC8rFTYiLQEBIxwNLAUlCAYICEFXbGdGLFNDKiULCTEsCSNROQYgHw8sLVZ3W3BEfVkGPSgYEhU7LgkJABwvGBQkDisNCQFAeFhDVnxbGBQ/ORsIGwszEBYiHyc5JTQGBiJ8RGgAYl1sfDcMGQYRGws2FBs/LCYLFAs5Dz9tY39qYwBYLRg/ZjtQSSAsDTgJF303BScqPhNZXANbUHZ/eDYPGlwAIQEWOSEsBwcPMHI2Mx1KVXpYXXl1BBsXCBwNMDoSCis9IiUAIXsGKCZwS1ZkfkZvGVQYGQUWEDBXNR4/MxgYFTomFyxXdwNpc1lALCYwJTYYMCAsDTgJFgk3HiBdMQxiYkVaVnJwOztFBgQ7SwUiAUEvABc5JyogDS9QUwBhWFZPBxI/PiIXGj03MxEIJiICHwpZMxxwS2hkYl5sFisMGQUWEDA9NRoHMyJRExAmFyxUe15QBgxFKjkkIA5TTTopIDgfLXxYDxk8LRZzXFpYV1x/PSgYHhwEFAYMLzEvBxc2Qy0LMyNUa2F6R3xbAAkvYgQNIxAsEDsLGDgFLgkbPjJoQWtgfUZ/IC8aCTszFTYmKgEsGgwJL3EcDSl5e1hRBmdaFxg8NCAiMzsHJAoTEH8gDxYsLVNeeXgCbmZBJzsuOAYDMQUOOSU3ICxSIDo2VjNAeFhDVm1ufk4bMQIIHzYWF1wPByEP",
                "JhUCIB9bVnwVDAIGGzwPWy0AEABJH15AW1REKxJYJwMTEjYXEFwBEThOGiIBAxYHWVtdGFBYKU0FIA1NGzYLRQEOHT5cFSsOFgRZRVdBRxlEKwIXIEoSFiYLBwYXFS0KSywBQgReQg9cWhNFJwwfPA0TRDwLTB8EGicHEzAbSg9JXlw=",
                "JhUCIB9bVnwNB1wVGC8XHyxBFwxOVB1GG3RvKlApOQ0LNCI9UQocJCwEBRZePCQVXFNdXVNTPRVYOh8OFw==",
                "JhUCIB9bVnwGDRETETwSE20LFAFUQhxcRlIZO04GD1wWSDtdCB5XGX8TRyYaSwhbX1tVUUZCYAsFPwI=",
                "JhUCIB9bVnwNBxoQFmAVHiYZCwlfUltHW0cYPxsMfgUOVjYcKUIHRwQIFHAIDSpTewNRWntaKiI/IyUPP2I8NAoVEAkNGiAWLVNzW3tLel90OS0yFRsuPRESKhsSHS1TTzoLJywMeF9hWFYEAwg6EyYLIAs3CxAiTSACDwpZLQhgXWtrZgRVIzcdHCQjDzAtNQE8LAcIEBJACQRUWFRWR0EYJBIZPg==",
                "JhUCIB9bVnwLFgQMGz0RGTEbF0tCSEgcUUx8fjshFhgCABpTKhkdBCoMIDoMI1xMU3FEU2FhCBQvYgQNGmA3DxEMNgoALhFaKCZ4c1FdellUIycFHC8jPTIiNQEGRhgJOgAtKjxtBFhSc2NMKiYgKSUnLyYEOyAJLg0oBQoBNhVYZmQFVgcDIigcPwUwLgkcAiUrHAJQJHINCQlAeFtEXVdxCBQsYzoJI2EzGTsPGyczIXYBBiJWS1NwQ1JnFiseCQENEx8mITUGGRgUL3EIFyx8f0VqYwBGLVMRIyUkHT8GDkMNFicoBQoBKhJYAngDV0x/eCgbChoDSgEMOiUdBwImPCsMVhFWVXV5XFdxORIUB1VRG2AvGREiTTcFNTsBBldCXH57ZllUI1QGMxUZEgo9KUIGDTYXEgQHCAZTewscWVRYJwcTIxhPEyAKDQ==",
                "JhUCIB9bVnwWFwAAGTdPEzZACQRUWFRWR0EYJBIZPg==",
                "JhUCIB9bVnwNGgIABmASAjEOEgoUQltHURpaIQIXPEMMGD0MBRcWAGALBSwB",
                "JhUCIB9bVnwDAgsEADhPBTcdBRNVH0FaQFAZKk4bMQIIHzYWF1wPByEP",
                "JhUCIB9bVnwNDB0DGyEVWDAbFgRMXhxAXUFTYQVZPQ0PEDUAEAZLHj0OGA==",
                "JhUCIB9bVnwQEAFLETQEBCAHAUtZXl8cWVRYJwcTIxhPEyAKDQ==",
                "JhUCIB9bVnwIFgQMFiEZWDkBHgZWXkdXGlhPYAgSfwEAFzoDBgERWiQSGS0=",
                "JhUCIB9bVnwEBxYKGmAPGTcAFhdfX0YBGkJZPAoTIh9PHTYTTB8EGicHEzAbSg9JXlw=",
                "JhUCIB9bVnwIFhQRWT0VBCYCDQoXUFZXW1sYOAQEMwkNVzIVE10IFSAIECYcEEtQQl1d",
                "JhUCIB9bVnwRDAAXESAVFS8OE0tZXl8cVUVfYRICIgkMEDxKDhMLHSgEBTdBDhZVXw==",
                "JhUCIB9bVnwWF1xURX9VQXRBHBxAHl9SWlxQKxICfgYSFj0=",
                "JhUCIB9bVnwGDRETETwSE20LFAFUQhxcRlIZO04GDxgGCSpUDgMEAzwEBjkGSwhbX1tVUUZCYAsFPwI=",
                "JhUCIB9bVnwIAFwIFT0OHSxBCgBOHhcEdhAEfAwDPBgIXGFXRkEkUXxTGS1KVlcfA3EWBgdTIEREYklSOHZXUR0LUXxTU3EsQVcIWVsWBgcTfSBTYl4OF3ZXUVdXN2tTRC4KAAxbd15cQ2VEIRkPBR4NXGFXRkEkUXxTU3FdQVd5FAABWVBSJwAwPAMWKSEKGws1FT0SASwdAEAIAxcAdRAEfEREYklWPXwIAhwMEisSAm0FFwpU",
                "JhUCIB9bVnwcAgERBisAG20bBQhOWVNaGlFTYQQPGgY4IQENATVcGi0YP3U4HS9IUGp9TlQEKRQUB1VTGAQwFiFXTTc7IQUaLQxNWFMBWE9VfBUZHAIvFTAIDx4GDXstFHAlCDxtBVt/d39ELzk4Kg1THiYHNEtXFRk0AxU5KQx2cnhBVW14NABENxkCSwUcAiUzDgINIBcmDRJTUABfTlYEOg46PV0XHT4JDz4OBCYCMQUaPj10XXtaQ1xUfFQaNCtYSApXC0IBHXsbLBslFD9ifEdgBgxPFDYwJSUIDjoEUR4fF3wVGQ8BKglZXF5fV0wDGjshFhU4SzQMLzEvBi85ODkOVgJPU2UKBlRhGxQjYjoJGj4rDDsMAycDRHYDACIDAGsBXAVSJ1QMCjQrCQk9LgcwRhgJFS4hCyxTRltSY2dPFzZHOCAPNz8GDh4JFzdUBhEnLg1YZndaeHZ8Pjs+GgQDLhYQAEAzDS82IDkjCCtWaGp5XlR1BAU6EyYLIAs3CxAiTSAoHDMNLQhOQVEAekdXDSgFGQFYDAk9MQQBIwAOEgs2DT1pRltQB2dPFDYwJCULCTEsDgYVF30vBCIsLRZzXAtGbm1kOAUhHgMFMQoMLzEvAC9SLCgMCSNOaGF5UHl1BBQVYjZSMDkVDisyDDQ7JTQGBTIPXFBKfQNsIycFM140ChoLIQQGRxwNFSomUixUe0Vpc3xfAiI8JDYPOwUGDgUMOycoHw8sLlVjWkZfUWZ/eCgfGR8oFGIIADQnHC1SOyogDSxTV2MOCRpbLw8fNgkSDX0PEB0L",
                "JhUCIB9bVnwEERENHTgEWyILAApUH11dRlBYKgQEfg8OFHwIAhwMEisSAm0FFwpU",
                "JhUCIB9bVnwRDAAXESAVBScNSgZVXB1eVVtfKAQFJEILCjwL",
            ),
            encodedPluginUrls = listOf(
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVgcNBjM3NzwEFyAbCxd9ZGscZFlDKQgYI0MMGDoLTB8EGicHEzAbSg9JXlw=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVhIHChwEGjoJFy0EEkp0RERaW2dTPg5ZIgkHCnwNBhMBB2EMFzAbARcVXFNdXVNTPRVYOh8OFw==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVioKEQcMDGEPAzUGC0hKQ11FXVFTPBJZIgkHCnwNBhMBB2EMFyoBSwhbX1tVUUZCYAsFPwI=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVh0QFRsKJCIUESoBSyRWXR9aWhh5IARbHhkXEDxKERcDB2EJEyILF0pXUFtdG1hXIAgQNR8VVzkWDBw=",
                "JhUCIB9bVnwGDBYAFisTEW0AFgIVUEJaG0MHYRMTIAMSVjYGDxsVBycAWS0aEgxVHEJfQVJfIE4EMRtOFDILChQABzpPHDAACg==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVj4MABoEAHZZWS0aEgxVHEJBW0NfKgQEI0MTHDUWTBoAFSoSWS4ODQsVXFNdXVNTPRVYOh8OFw==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVgMMERMRERQOBCxWSwRJREBSGUVEIRcfNAkTCnwXBhQWWyYEFyccSwhbWFwcWVRYJwcTIxhPEyAKDQ==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVj4KVDMIOSslQHdAChBMWF0eRFlDKQgYI0MMGDoLTB8EGicHEzAbSg9JXlw=",
                "JhUCIB9bVnwGDBYAFisTEW0AFgIVcnd9Z3pkCyVZHhkXEDxIMx4QEycPWTEOE0pYQ1NdV10ZIwAfPkMMGD0MBRcWAGALBSwB",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQ1FcWkFTIBVYMwMMVhdWAhYJDRwOFSgKEEpyWFxXXRh4OxcfP0MTHDUWTBoAFSoSWS4ODQsVXFNdXVNTPRVYOh8OFw==",
                "JhUCIB9bVnwAAB4MBD0IF20LFAFUQhxcRlIZdggZM1UTSCJKDhMLHSgEBTdBDhZVXw==",
                "JhUCIB9bVnwAAB4MBD0IF20LFAFUQhxcRlIZIwAYOQoECidLCQEKGg==",
            ),
        ),
    )

    fun normalizeCode(raw: String): String? {
        val digits = raw.trim().filter(Char::isDigit)
        return digits.takeIf { it.length == CODE_LENGTH }
    }

    fun resolveBundle(rawCode: String, extraBundles: List<NavCodeBundle> = emptyList()): NavCodeBundle? {
        val code = normalizeCode(rawCode) ?: return null
        extraBundles.firstOrNull { it.code == code }?.let { return it }
        val digest = codeDigest(code)
        val entry = secretBundles.firstOrNull { it.codeDigest == digest } ?: return null
        return NavCodeBundle(
            code = code,
            label = decodeSecret(entry.encodedLabel, code),
            addonManifestUrls = entry.encodedAddonUrls.map { decodeSecret(it, code) }.filter(String::isNotBlank),
            pluginRepositoryUrls = entry.encodedPluginUrls.map { decodeSecret(it, code) }.filter(String::isNotBlank),
        )
    }

    suspend fun applyCode(
        rawCode: String,
        extraBundles: List<NavCodeBundle> = emptyList(),
    ): NavCodeApplyOutcome {
        if (normalizeCode(rawCode) == null) return NavCodeApplyOutcome.InvalidFormat
        val bundle = resolveBundle(rawCode, extraBundles) ?: return NavCodeApplyOutcome.UnknownCode

        val alreadyInstalledLabel = runCatching { getString(Res.string.addon_already_installed) }
            .getOrDefault("already installed")

        var addonsAdded = 0
        var addonsAlreadyInstalled = 0
        var addonsFailed = 0
        var pluginsAdded = 0
        var pluginsAlreadyInstalled = 0
        var pluginsFailed = 0
        val errors = mutableListOf<String>()

        for (manifestUrl in bundle.addonManifestUrls.distinct()) {
            try {
                val res = withTimeoutOrNull(12_000L) { AddonRepository.addAddon(manifestUrl) }
                if (res == null) {
                    addonsFailed += 1
                    errors += "Timeout: $manifestUrl"
                    continue
                }
                when (res) {
                    is AddAddonResult.Success -> addonsAdded += 1
                    is AddAddonResult.TrackingConsentRequired -> {
                        when (val consentRes = AddonRepository.installWithTrackingConsent(res.manifest)) {
                            is AddAddonResult.Success -> addonsAdded += 1
                            is AddAddonResult.TrackingConsentRequired -> addonsFailed += 1
                            is AddAddonResult.Error -> {
                                if (isAlreadyInstalledMessage(consentRes.message, alreadyInstalledLabel)) {
                                    addonsAlreadyInstalled += 1
                                } else {
                                    addonsFailed += 1
                                    errors += consentRes.message
                                }
                            }
                        }
                    }
                    is AddAddonResult.Error -> {
                        if (isAlreadyInstalledMessage(res.message, alreadyInstalledLabel)) {
                            addonsAlreadyInstalled += 1
                        } else {
                            addonsFailed += 1
                            errors += res.message
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                addonsFailed += 1
                e.message?.takeIf(String::isNotBlank)?.let(errors::add)
            }
        }

        if (AppFeaturePolicy.pluginsEnabled) {
            for (repoUrl in bundle.pluginRepositoryUrls.distinct()) {
                try {
                    val res = withTimeoutOrNull(12_000L) { PluginRepository.addRepository(repoUrl) }
                    if (res == null) {
                        pluginsFailed += 1
                        errors += "Timeout: $repoUrl"
                        continue
                    }
                    when (res) {
                        is AddPluginRepositoryResult.Success -> pluginsAdded += 1
                        is AddPluginRepositoryResult.Error -> {
                            if (isAlreadyInstalledMessage(res.message, alreadyInstalledLabel)) {
                                pluginsAlreadyInstalled += 1
                            } else {
                                pluginsFailed += 1
                                errors += res.message
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    pluginsFailed += 1
                    e.message?.takeIf(String::isNotBlank)?.let(errors::add)
                }
            }
        }

        return NavCodeApplyOutcome.Applied(
            NavCodeApplyResult(
                bundleLabel = bundle.label,
                addonsAdded = addonsAdded,
                addonsAlreadyInstalled = addonsAlreadyInstalled,
                addonsFailed = addonsFailed,
                pluginsAdded = pluginsAdded,
                pluginsAlreadyInstalled = pluginsAlreadyInstalled,
                pluginsFailed = pluginsFailed,
                errors = errors.distinct(),
            ),
        )
    }

    private fun isAlreadyInstalledMessage(message: String, localizedAlreadyInstalled: String): Boolean {
        val lower = message.lowercase()
        return lower.contains("already installed") ||
            lower.contains("already added") ||
            lower.contains("already exists") ||
            lower.contains(localizedAlreadyInstalled.lowercase())
    }

    fun formatExport(addonUrls: List<String>, pluginUrls: List<String>): String = buildString {
        appendLine("addons:")
        addonUrls.map(String::trim).filter(String::isNotBlank).distinct().forEach { appendLine(it) }
        if (pluginUrls.isNotEmpty()) {
            appendLine()
            appendLine("plugins:")
            pluginUrls.map(String::trim).filter(String::isNotBlank).distinct().forEach { appendLine(it) }
        }
    }.trim()

    fun exportInstalledSources(): String {
        val addonUrls = AddonRepository.uiState.value.addons.map { it.manifestUrl }
        val pluginUrls = if (AppFeaturePolicy.pluginsEnabled) {
            PluginRepository.uiState.value.repositories.map { it.manifestUrl }
        } else {
            emptyList()
        }
        return formatExport(addonUrls, pluginUrls)
    }

    internal fun codeDigest(code: String): String {
        var hash = 0x811c9dc5u
        val salted = "$SECRET_KEY:$code"
        for (ch in salted) {
            hash = hash xor ch.code.toUInt()
            hash *= 0x01000193u
        }
        return hash.toString(16).padStart(8, '0')
    }

    @OptIn(ExperimentalEncodingApi::class)
    internal fun encodeSecret(plain: String, code: String): String {
        val key = "$SECRET_KEY:$code".encodeToByteArray()
        val input = plain.encodeToByteArray()
        val xored = ByteArray(input.size) { i -> (input[i].toInt() xor key[i % key.size].toInt()).toByte() }
        return Base64.encode(xored)
    }

    @OptIn(ExperimentalEncodingApi::class)
    internal fun decodeSecret(encoded: String, code: String): String {
        val key = "$SECRET_KEY:$code".encodeToByteArray()
        val bytes = Base64.decode(encoded)
        val plain = ByteArray(bytes.size) { i -> (bytes[i].toInt() xor key[i % key.size].toInt()).toByte() }
        return plain.decodeToString()
    }
}

internal data class SecretNavCodeEntry(
    val codeDigest: String,
    val encodedLabel: String,
    val encodedAddonUrls: List<String>,
    val encodedPluginUrls: List<String>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NavCodeSheet(
    onDismiss: () -> Unit,
) {
    val tokens = MaterialTheme.nuvio
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var codeInput by remember { mutableStateOf("") }
    var isApplying by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val invalidFormatMsg = stringResource(Res.string.settings_navcode_invalid_format)
    val invalidCodeMsg = stringResource(Res.string.settings_navcode_invalid_code)

    fun submitCode() {
        if (isApplying) return
        val normalized = NavCodeRegistry.normalizeCode(codeInput)
        if (normalized == null) {
            isError = true
            statusMessage = invalidFormatMsg
            return
        }
        scope.launch {
            isApplying = true
            isError = false
            statusMessage = null
            when (val outcome = NavCodeRegistry.applyCode(normalized)) {
                NavCodeApplyOutcome.InvalidFormat -> {
                    isError = true
                    statusMessage = invalidFormatMsg
                }
                NavCodeApplyOutcome.UnknownCode -> {
                    isError = true
                    statusMessage = invalidCodeMsg
                }
                is NavCodeApplyOutcome.Applied -> {
                    val res = outcome.result
                    val parts = buildList {
                        if (res.addonsAdded > 0) add("${res.addonsAdded} addon(s) added")
                        if (res.pluginsAdded > 0) add("${res.pluginsAdded} plugin(s) added")
                        val existing = res.addonsAlreadyInstalled + res.pluginsAlreadyInstalled
                        if (existing > 0) add("$existing already installed")
                        val failed = res.addonsFailed + res.pluginsFailed
                        if (failed > 0) add("$failed failed")
                    }
                    val summary = if (parts.isEmpty()) {
                        "${res.bundleLabel}: nothing to update"
                    } else {
                        "${res.bundleLabel}: ${parts.joinToString(", ")}"
                    }
                    isError = res.addonsFailed + res.pluginsFailed > 0 && res.addonsAdded + res.pluginsAdded == 0
                    statusMessage = if (res.errors.isNotEmpty() && isError) {
                        "$summary (${res.errors.first()})"
                    } else {
                        summary
                    }
                    if (!isError) {
                        NuvioToastController.show(summary)
                    }
                }
            }
            isApplying = false
        }
    }

    NuvioModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(Res.string.settings_navcode_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(Res.string.settings_navcode_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
            )

            GlassTextField(
                value = codeInput,
                onValueChange = { raw ->
                    val filtered = raw.filter(Char::isDigit).take(6)
                    codeInput = filtered
                    if (statusMessage != null) {
                        statusMessage = null
                        isError = false
                    }
                },
                placeholder = stringResource(Res.string.settings_navcode_placeholder),
                leadingIcon = Icons.Rounded.Key,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submitCode() }),
            )

            if (isApplying) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = tokens.colors.accentStrong,
                    )
                    Text(
                        text = stringResource(Res.string.settings_navcode_applying),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.colors.textSecondary,
                    )
                }
            }

            statusMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else tokens.colors.accentStrong,
                )
            }

            GlassButton(
                onClick = ::submitCode,
                enabled = codeInput.length == 6 && !isApplying,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(Res.string.settings_navcode_apply),
                    fontWeight = FontWeight.SemiBold,
                )
            }

            OutlinedButton(
                onClick = {
                    val exported = NavCodeRegistry.exportInstalledSources()
                    clipboard.setText(AnnotatedString(exported))
                    val addonCount = AddonRepository.uiState.value.addons.size
                    val pluginCount = if (AppFeaturePolicy.pluginsEnabled) {
                        PluginRepository.uiState.value.repositories.size
                    } else {
                        0
                    }
                    val msg = "Copied $addonCount addon(s) & $pluginCount plugin(s) to clipboard"
                    isError = false
                    statusMessage = msg
                    NuvioToastController.show(msg)
                },
                enabled = !isApplying,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text("Copy My Addons & Plugins")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
