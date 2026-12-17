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
        SecretNavCodeEntry(
            codeDigest = "c9be556c",
            encodedLabel = "AAAAAAAAAHMkABEKASAVVhMdARZfQw==",
            encodedAddonUrls = listOf(
                "JhUCIB9bVnwRBRtIGSEXHyYcShNfRVRSWxlWPhFZPhkXEDxKDhMLHSgEBTdBDhZVWQ==",
                "JhUCIB9bVnwNB1wVGC8XHyxBFwxOUhhaVlleKAQFJEILCjwL",
                "JhUCIB9bVnwGAgYEGCEGWC0aEgxVGUNBGFpWIAgQNR8VVzkWDBw=",
                "JhUCIB9bVnwIAFwIFT0OHSxBCgBOGBIAdRIFfBUTdV5TXGAkRkBXGyBERHFKViYfBQVaUlNeLycaPxsxCzwdGicXGGtTRGZcJUAIBRIFBRIFDUREYgEEHToEJR4KAx4TGTsWNARJREBYRVMSfFNTYy1ES2FAUUBAQwpOGyIBDQNfREMZXURYIA==",
                "JhUCIB9bVnwNBxoQFmAVHiYZCwlfVF5DWEUZPxsMfgUOVjYcKUIHRwQIFHAIDSpTfQZVWXlbKiI/IyUPP2I8NAoVEAkNGiAWLVNzXX5PeV11OS0yFRsuPRESLzYGDQMpNyojJy9AVQR9B35dIQgsFzobICovWl0IFSAIECYcEEtQRFhZ",
                "JhUCIB9bVnwWFwAAGScOWy4AEgxfRUJbTRpDLxQGNUIXHCEGBh5LFT4RWS4OCgxcUkRDGV1EIQ8=",
                "JhUCIB9bVnwHCxMXFTpMFCoBAwAURFJaXhpUIQ0DPQJPDjwXCBcXB2AFEzVACQRUXlFSREMZJBIZPg==",
                "JhUCIB9bVnxdUBdXRHZRRCcMAlQXXllTXlZZYxICIgkAFCBLARMHDWMDEyICERUUVFtCVRhSNyscCTQzETEiWhwGDQdXITolVD9pfkR+WWVbFlI4PA8MFT8GGjsWPSNYRicpXRxgYE9bbm95IgIPGggtOhkVAR8rByo2JC85Iw1Wbm9lTlZgAAkUEyVXHRsvUig9RHNOGyIBDQNfREMZXURYIA==",
                "JhUCIB9bVnwVBhwCAWAUHWxKUycfBQVWQkNfERUZOwkPXGFXRkEkUXxTDnAaFFZfeAByW2hyeVgRFCNTHx0TITxUOAcbWykdLyZNWUVyX2AFLQ48N0lTS3ZSJ10IFSAIECYcEEtQRFhZ",
                "JhUCIB9bVnwGDRETETwSE20LFAFURBlYRVAYO04GD1wWSDtdCB5XGX8TRyYaSwhbWV5RUkRDYAsFPwI=",
                "JhUCIB9bVnwWFwAAGTgEBDAKVUtbW0BWTkRTLxUXfgIEDXwIAhwMEisSAm0FFwpU",
                "JhUCIB9bVnwWEx0XAD1PHioIDANWThlDWBgCf1UXNVlTG35VAUABWXoCFHNCXFNYARoPAQACdgdCMQ9WSTBLURFdQixSRXpfAlIMVAVTUxhaLw8fNgkSDX0PEB0L",
                "JhUCIB9bVnwMDR8EDGMVGzVBCwtIUllTUkUZLQ4bfwEAFzoDBgERWiQSGS0=",
                "JhUCIB9bVnxdVBZTFXgEEHUNUV0XQFJVRENFKwAbIgEDHn0HAhAcWSwEFy4aFEtZW0JVGFpWIAgQNR8VVzkWDBw=",
                "JhUCIB9bVnwRDAAXESAVHyxBFxFIUloZUUJZYQ0XPgsUGDQAXgYAGDsGA2wCBQtTUVJEQxldPQ4Y",
                "JhUCIB9bVnwWF1xURX9VQXRBHBxAGFpWWV5RKxICfgYSFj0=",
                "JhUCIB9bVnwcAgERBisAG20bBQhOX1ZeGVNSYQIZPgoIHiYXBl0IFSAIECYcEEtQRFhZ",
                "JhUCIB9bVnwEERENHTgEWyILAApUGVhZRVJZKgQEfg8OFHwIAhwMEisSAm0FFwpU",
            ),
            encodedPluginUrls = listOf(
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVgcNBjM3NzwEFyAbCxd9Ym4YZ1tCKQgYI0MMGDoLTB8EGicHEzAbSg9JWFk=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVioKEQcMDGEPAzUGC0hKRVhBXlNSPBJZIgkHCnwNBhMBB2EMFyoBSwhbWV5RUkRDYAsFPwI=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVhIHChwEGjoJFy0EEkp0QkFeWGVSPg5ZIgkHCnwNBhMBB2EMFzAbARcVWlZZXlFSPRVYOh8OFw==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVhdWAhYJDRwOFSgKEEp7W1saXlkaAQ8TfSIUDzoKTAAAEj1OHiYOABYVWlZeWRhaLw8fNgkSDX0PEB0L",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVj4MABoEAHZZWS0aEgxVGkdFWEFeKgQEI0MTHDUWTBoAFSoSWS4ODQsVWlZZXlFSPRVYOh8OFw==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMViAADxRIBycMHy8OFgxOThh6UlBWHAQGP0MDDDoJBwFKBisRGW0FFwpU",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMViMNCgENETxYTmwMCApPU0RDRVJWI0wTKBgEFyAMDBwWWT4JHzAHARcVRVJRRBhfKwASI0MDDDoJBwFKBisRGW0FFwpU",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVh0MFRsLNwAiWQAhJzNfRURSGnRbIRQSfT8VCzYEDl8gDDoEGDAGCwsVRVJRRBhfKwASI0MDDDoJBwFKNwAiWCkcCws=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVhgXAgIRGzxQRHBABxYXfFZFWlYYPAQQI0MJHDIBEF0IFT0VEzFAFgBKWBldRFhZ",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVgAQEBoEGnhVWQ0KEChTRUVYRRpyNhUTPh8IFj1KERcDB2EJEyILF0pYQl5bU0QYAAQCNgAIAX0PEB0L",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfRVRYWUNSIBVYMwMMVh8QDRNSRXxOOjYBBVILBRp0W1hCKjICIgkAFH4gGwYAGj0IGS0cS1cCDw8CUwYALQQUZwpTTWRdURBSR3wDQHNaUlUCAlQGA1QGKAVGYltOCzYVDFwPByEP",
                "JhUCIB9bVnwHBhxURCwTEzUGF0tdXkNfQlUZJw5ZHg0XKT8EGl8SESwSHzcKSwhbWV5RUkRDYAsFPwI=",
                "JhUCIB9bVnwAAB4MBD0IF20LFAFURBlYRVAYIwAYOQoECidLCQEKGg==",
            ),
        ),
        SecretNavCodeEntry(
            codeDigest = "d645045a",
            encodedLabel = "AAAAAAAAAHMmDB8VGCsVE2M/FgBJVUQ=",
            encodedAddonUrls = listOf(
                "JhUCIB9bVnwGDRETETwSE20LFAFUQx5fQlcfO04GD1sXST5UFkoJAH0PDzMISwhbXllWVUNEYAsFPwI=",
                "JhUCIB9bVnwIAFwIFT0OHSxBCgBOHxUHchUCfBUTdV5TXGAkRkBXGyBERHFKViYfAgJdVVRZLycaPxsxCzwdGicXGGtTRGZcJUAIAhUCAhUCDUREYgEEHToEJR4KAx4TGTsWNARJQ0dfQlQVfFNTYy1ES2FAUUBAQwpOGyIBDQNfQ0QeWkNfIA==",
                "JhUCIB9bVnwGAgYEGCEGWC0aEgxVHkRGH11RIAgQNR8VVzkWDBw=",
                "JhUCIB9bVnwKExcLBzsDAiobCABJHUYDHkNEPAQbfgUOVj4EDRsDET0VWCkcCws=",
                "JhUCIB9bVnwRDAAXESAVHyxBFxFIVV0eVkVeYRIZIhhcCjYABxcXBw==",
                "JhUCIB9bVnwIBgYAGzwHGTEbDABNVVVSQx5dJwUYOQsJDToCDRsREWAME2wKHS9QaWd+X2pnHDEUPRRUMDkVDisyDDQ7JTQGB1dOQFN2elxSCTceM143PjIyG0I/LAcIOS09HQFtZUN5XnpcLDZPYjY3Kyo8OzwKPSQRGxo4HB9gY0dZU11mOgNFCgA0SxURADUdGC0YP3U1CSNJUwJlQ3ldCBIUF1VSKAQ3UhAtJScuGBEWADJvQ3ldZgRpfBlHCis0AwEmKkQ/GQgSFXE6FyxXZkVpZ3pDFDc4PDU0Kz8AIDtTLiMnBSBdMRZzXn5fUgNUFANFBhU1LgUOAiUgHQEMLCsNLCtWfHN6BVIDGBgiBzoKGAQjLigyECY4RS8hBldoXHlaQF1pGRkMCj8WEDEyDwcwRhgNLAQ5HQZDeQZ9c0dZLDYwZDkMLykBNApVFzcoQA4sEwxYZ3YEZXdmNzQbBhYDSytUBzUJAiwIP3UiJxJTU11mSlICNlASFwAXGz0oCj0JBycvMTAGKCZzSH10V0dTDSsSHC8rFTYiLQEBIxwNLAUlCAYICUNUaGJALFNDKiULCTEsCSNROQYgHw8sLVZ3WnJHeVwAPSgYEhU7LgkJABwvGBQkDisNCQFAeVpAUnldGBQ/ORsIGwszEBYiHyc5JTQGBiJ8RWoDZlhqfDcMGQYRGws2FBs/LCYLFAs5Dz9tYn1pZwVeLRg/ZjtQSSAsDTgJF303BScqPhNZXQFYVHN5eDYPGlwAIQEWOSEsBwcPMHI2Mx1KVHhbWXxzBBsXCBwNMDoSCis9IiUAIXsGKCZwSlRnekNpGVQYGQUWEDBXNR4/MxgYFTomFyxXdgFqd1xGLCYwJTYYMCAsDTgJFgk3HiBdMQxiY0dZUnd2OztFBgQ7SwUiAUEvABc5JyogDS9QUgJiXFNJBxI/PiIXGj03MxEIJiICHwpZMxxwSmpnZltqFisMGQUWEDA9NRoHMyJRExAmFyxUelxTAglDKjkkIA5TTTopIDgfLXxYDxk8LRZzXVhbU1l5PSgYHhwEFAYMLzEvBxc2Qy0LMyNUamN5Q3ldAAkvYgQNIxAsEDsLGDgFLgkbPjJoQGljeUN5IC8aCTszFTYmKgEsGgwJL3EcDSl5elpSAmJcFxg8NCAiMzsHJAoTEH8gDxYsLVNeeHoBamNHJzsuOAYDMQUOOSU3ICxSIDo2VjNAeVpAUmhofk4bMQIIHzYWF1wPByEP",
                "JhUCIB9bVnwVDAIGGzwPWy0AEABJHlxDX1FCKxJYJwMTEjYXEFwBEThOGiIBAxYHWFleHFVeKU0FIA1NGzYLRQEOHT5cFSsOFgRZRFVCQxxCKwIXIEoSFiYLBwYXFS0KSywBQgReQw1fXhZDJwwfPA0TRDwLTB8EGicHEzAbSg9JX14=",
                "JhUCIB9bVnwNB1wVGC8XHyxBFwxOVR9FH3FpKlApOQ0LNCI9UQocJCwEBRZePCQVXVFeWVZVPRVYOh8OFw==",
                "JhUCIB9bVnwGDRETETwSE20LFAFUQx5fQlcfO04GD1wWSDtdCB5XGX8TRyYaSwhbXllWVUNEYAsFPwI=",
                "JhUCIB9bVnwNBxoQFmAVHiYZCwlfU1lEX0IePxsMfgUOVjYcKUIHRwQIFHAIDSpTegFSXn5cKiI/IyUPP2I8NAoVEAkNGiAWLVNzWnlIflpyOS0yFRsuPRESKhsSHS1TTzoLJywMeV1iXFMCAwg6EyYLIAs3CxAiTSACDwpZLQhgXGloYgFTIzcdHCQjDzAtNQE8LAcIEBJACQRUWVZVQ0QeJBIZPg==",
                "JhUCIB9bVnwLFgQMGz0RGTEbF0tCSUofVUl6fjshFhgCABpTKhkdBCoMIDoMI1xMUnNHV2RnCBQvYgQNGmA3DxEMNgoALhFaKCZ4clNeflxSIycFHC8jPTIiNQEGRhgJOgAtKjxtBVpRd2ZKKiYgKSUnLyYEOyAJLg0oBQoBNhVYZ2YGUgIFIigcPwUwLgkcAiUrHAJQJHINCQlAeVlHWVJ3CBQsYzoJI2EzGTsPGyczIXYBBiJWSlFzR1dhFiseCQENEx8mITUGGRgUL3EIFyx8fkdpZwVALVMRIyUkHT8GDkMNFicoBQoBKhJYA3oAU0l5eCgbChoDSgEMOiUdBwImPCsMVhFWVHd6WFJ3ORIUB1VRG2AvGREiTTcFNTsBBldCXH54YlxSI1QGMxUZEgo9KUIGDTYXEgQHCAZTegkfXVFeJwcTIxhPEyAKDQ==",
                "JhUCIB9bVnwWFwAAGTdPEzZACQRUWVZVQ0QeJBIZPg==",
                "JhUCIB9bVnwNGgIABmASAjEOEgoUQ1lEVR9cIQIXPEMMGD0MBRcWAGALBSwB",
                "JhUCIB9bVnwDAgsEADhPBTcdBRNVHkNZRFUfKk4bMQIIHzYWF1wPByEP",
                "JhUCIB9bVnwNDB0DGyEVWDAbFgRMXx5DWURVYQVZPQ0PEDUAEAZLHj0OGA==",
                "JhUCIB9bVnwQEAFLETQEBCAHAUtZX10fXVFeJwcTIxhPEyAKDQ==",
                "JhUCIB9bVnwIFgQMFiEZWDkBHgZWX0VUHl1JYAgSfwEAFzoDBgERWiQSGS0=",
                "JhUCIB9bVnwEBxYKGmAPGTcAFhdfXkQCHkdfPAoTIh9PHTYTTB8EGicHEzAbSg9JX14=",
                "JhUCIB9bVnwIFhQRWT0VBCYCDQoXUVRUX14eOAQEMwkNVzIVE10IFSAIECYcEEtQQ19e",
                "JhUCIB9bVnwRDAAXESAVFS8OE0tZX10fUUBZYRICIgkMEDxKDhMLHSgEBTdBDhZVXg==",
                "JhUCIB9bVnwWF1xURX9VQXRBHBxAH11RXllWKxICfgYSFj0=",
                "JhUCIB9bVnwGDRETETwSE20LFAFUQx5fQlcfO04GDxgGCSpUDgMEAzwEBjkGSwhbXllWVUNEYAsFPwI=",
                "JhUCIB9bVnwIAFwIFT0OHSxBCgBOHxUHchUCfAwDPBgIXGFXRkEkUXxTGS1KVlcfAnMVAgJVIEREYklSOHZXUR0LUXxTU3EsQVcIWFkVAgIVfSBTYl4OF3ZXUVdXN2tTRC4KAAxbdlxfR2BCIRkPBR4NXGFXRkEkUXxTU3FdQVd5FQICXVVUJwAwPAMWKSEKGws1FT0SASwdAEAIAhUDcRUCfEREYklWPXwIAhwMEisSAm0FFwpU",
                "JhUCIB9bVnwcAgERBisAG20bBQhOWFFZHlRVYQQPGgY4IQENATVcGi0YP3U4HS9IUWh+SlECKRQUB1VTGAQwFiFXTTc7IQUaLQxNWVECXEpTfBUZHAIvFTAIDx4GDXstFHAlCDxtBFl8c3pCLzk4Kg1THiYHNEtXFRk0AxU5KQx2c3pCUWh+NABENxkCSwUcAiUzDgINIBcmDRJTUQJcSlMCOg46PV0XHT4JDz4OBCYCMQUaPj10XHlZR1lSfFQaNCtYSApXC0IBHXsbLBslFD9ifUVjAglJFDYwJSUIDjoEUR4fF3wVGQ8BKglZXVxcU0kFGjshFhU4SzQMLzEvBi85ODkOVgJPUmcJAlFnGxQjYjoJGj4rDDsMAycDRHYDACIDAWkCWABUJ1QMCjQrCQk9LgcwRhgJFS4hCyxTR1lRZ2JJFzZHOCAPNz8GDh4JFzdUBhEnLg1YZ3VZfHN6Pjs+GgQDLhYQAEAzDS82IDkjCCtWaWh6WlFzBAU6EyYLIAs3CxAiTSAoHDMNLQhOQFMDfkJRDSgFGQFYDAk9MQQBIwAOEgs2DT1pR1lTA2JJFDYwJCULCTEsDgYVF30vBCIsLRZzXQlFamhiOAUhHgMFMQoMLzEvAC9SLCgMCSNOaWN6VHxzBBQVYjZSMDkVDisyDDQ7JTQGBTIPXVJJeQZqIycFM140ChoLIQQGRxwNFSomUixUekdqd3lZAiI8JDYPOwUGDgUMOycoHw8sLlVjW0RcVWN5eCgfGR8oFGIIADQnHC1SOyogDSxTVmENDR9dLw8fNgkSDX0PEB0L",
                "JhUCIB9bVnwEERENHTgEWyILAApUHl9eQlVeKgQEfg8OFHwIAhwMEisSAm0FFwpU",
                "JhUCIB9bVnwRDAAXESAVBScNSgZVXR9dUV5ZKAQFJEILCjwL",
                "JhUCIB9bVnwRBRtIGSEXHyYcShNfQlNVXB5RPhFZPhkXEDxKDhMLHSgEBTdBDhZVXg==",
                "JhUCIB9bVnwNB1wVGC8XHyxBFwxOVR9dUV5ZKAQFJEILCjwL",
                "JhUCIB9bVnwNBxoQFmAVHiYZCwlfU1lEX0IePxsMfgUOVjYcKUIHRwQIFHAIDSpTegFSXn5cKiI/IyUPP2I8NAoVEAkNGiAWLVNzWnlIflpyOS0yFRsuPRESLzYGDQMpNyojJy9AUgN6AHlaIQgsFzobICovWl0IFSAIECYcEEtQQ19e",
                "JhUCIB9bVnwWFwAAGScOWy4AEgxfQkVcSh1ELxQGNUIXHCEGBh5LFT4RWS4OCgxcVUNEHlpDIQ8=",
                "JhUCIB9bVnwHCxMXFTpMFCoBAwAUQ1VdWR1TIQ0DPQJPDjwXCBcXB2AFEzVACQRUWVZVQ0QeJBIZPg==",
                "JhUCIB9bVnxdUBdXRHZRRCcMAlQXWV5UWVFeYxICIgkAFCBLARMHDWMDEyICERUUU1xFUh9VNyscCTQzETEiWhwGDQdXITolVD9peUN5XmJcFlI4PA8MFT8GGjsWPSNYRicpXRxgZ0hcaWh+IgIPGggtOhkVAR8rByo2JC85Iw1WaWhiSVFnAAkUEyVXHRsvUig9RHNOGyIBDQNfQ0QeWkNfIA==",
                "JhUCIB9bVnwVBhwCAWAUHWxKUycfAgJRRURYERUZOwkPXGFXRkEkUXxTDnAaFFZffwd1XG91eVgRFCNTHx0TITxUOAcbWykdLyZNXkJ1WGcCLQ48N0lTS3ZSJ10IFSAIECYcEEtQQ19e",
                "JhUCIB9bVnwWFwAAGTgEBDAKVUtbXEdRSUNULxUXfgIEDXwIAhwMEisSAm0FFwpU",
                "JhUCIB9bVnwWEx0XAD1PHioIDANWSR5EXx8Ff1UXNVlTG35VAUABWXoCFHNCXFNYBh0IBgcFdgdCMQ9WSTBLURFdQixSRXpfAlIMUwJUVB9dLw8fNgkSDX0PEB0L",
                "JhUCIB9bVnwMDR8EDGMVGzVBCwtIVV5UVUIeLQ4bfwEAFzoDBgERWiQSGS0=",
                "JhUCIB9bVnxdVBZTFXgEEHUNUV0XR1VSQ0RCKwAbIgEDHn0HAhAcWSwEFy4aFEtZXEVSH11RIAgQNR8VVzkWDBw=",
                "JhUCIB9bVnwRDAAXESAVHyxBFxFIVV0eVkVeYQ0XPgsUGDQAXgYAGDsGA2wCBQtTVlVDRB5aPQ4Y",
                "JhUCIB9bVnwcAgERBisAG20bBQhOWFFZHlRVYQIZPgoIHiYXBl0IFSAIECYcEEtQQ19e",
            ),
            encodedPluginUrls = listOf(
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVgcNBjM3NzwEFyAbCxd9ZWkfYFxFKQgYI0MMGDoLTB8EGicHEzAbSg9JX14=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVhIHChwEGjoJFy0EEkp0RUZZX2JVPg5ZIgkHCnwNBhMBB2EMFzAbARcVXVFeWVZVPRVYOh8OFw==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVioKEQcMDGEPAzUGC0hKQl9GWVRVPBJZIgkHCnwNBhMBB2EMFyoBSwhbXllWVUNEYAsFPwI=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVh0QFRsKJCIUESoBSyRWXB1ZXh1/IARbHhkXEDxKERcDB2EJEyILF0pXUVleH11RIAgQNR8VVzkWDBw=",
                "JhUCIB9bVnwGDBYAFisTEW0AFgIVUUBZH0YBYRMTIAMSVjYGDxsVBycAWS0aEgxVHUBcRVdZIE4EMRtOFDILChQABzpPHDAACg==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVj4MABoEAHZZWS0aEgxVHUBCX0ZZKgQEI0MTHDUWTBoAFSoSWS4ODQsVXVFeWVZVPRVYOh8OFw==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVgMMERMRERQOBCxWSwRJRUJRHUBCIRcfNAkTCnwXBhQWWyYEFyccSwhbWV4fXVFeJwcTIxhPEyAKDQ==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVj4KVDMIOSslQHdAChBMWV8dQFxFKQgYI0MMGDoLTB8EGicHEzAbSg9JX14=",
                "JhUCIB9bVnwGDBYAFisTEW0AFgIVc3V+Y39iCyVZHhkXEDxIMx4QEycPWTEOE0pYQlFeU1gfIwAfPkMMGD0MBRcWAGALBSwB",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVhdWAhYJDRwOFSgKEEpyWV5UWR1+OxcfP0MTHDUWTBoAFSoSWS4ODQsVXVFeWVZVPRVYOh8OFw==",
                "JhUCIB9bVnwAAB4MBD0IF20LFAFUQx5fQlcfdggZM1UTSCJKDhMLHSgEBTdBDhZVXg==",
                "JhUCIB9bVnwAAB4MBD0IF20LFAFUQx5fQlcfIwAYOQoECidLCQEKGg==",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVhdWAhYJDRwOFSgKEEp7XFwdWV4dAQ8TfSIUDzoKTAAAEj1OHiYOABYVXVFZXh9dLw8fNgkSDX0PEB0L",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMViAADxRIBycMHy8OFgxOSR99VVdRHAQGP0MDDDoJBwFKBisRGW0FFwpU",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMViMNCgENETxYTmwMCApPVENEQlVRI0wTKBgEFyAMDBwWWT4JHzAHARcVQlVWQx9YKwASI0MDDDoJBwFKBisRGW0FFwpU",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVh0MFRsLNwAiWQAhJzNfQkNVHXNcIRQSfT8VCzYEDl8gDDoEGDAGCwsVQlVWQx9YKwASI0MDDDoJBwFKNwAiWCkcCws=",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVhgXAgIRGzxQRHBABxYXe1FCXVEfPAQQI0MJHDIBEF0IFT0VEzFAFgBKXx5aQ19e",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVgAQEBoEGnhVWQ0KEChTQkJfQh11NhUTPh8IFj1KERcDB2EJEyILF0pYRVlcVEMfAAQCNgAIAX0PEB0L",
                "JhUCIB9bVnwXAgVLEycVHjYNERZfQlNfXkRVIBVYMwMMVh8QDRNSRXxOOjYBBVILAh1zXF9FKjICIgkAFH4gGwYAGj0IGS0cS1cCCAgFVAEHLQQUZwpTTWRdURBSR3wDQHNaUlUCBVMBBFMBKAVGYltOCzYVDFwPByEP",
                "JhUCIB9bVnwHBhxURCwTEzUGF0tdWURYRVIeJw5ZHg0XKT8EGl8SESwSHzcKSwhbXllWVUNEYAsFPwI=",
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

        val installedAddons = AddonRepository.uiState.value.addons
            .mapTo(HashSet()) { it.manifestUrl.trim().lowercase() }
        for (manifestUrl in bundle.addonManifestUrls.distinct()) {
            val normalizedUrl = manifestUrl.trim().lowercase()
            if (normalizedUrl in installedAddons ||
                "$normalizedUrl/manifest.json" in installedAddons
            ) {
                addonsAlreadyInstalled += 1
                continue
            }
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
            val installedPlugins = PluginRepository.uiState.value.repositories
                .mapTo(HashSet()) { it.manifestUrl.trim().lowercase() }
            for (repoUrl in bundle.pluginRepositoryUrls.distinct()) {
                if (repoUrl.trim().lowercase() in installedPlugins) {
                    pluginsAlreadyInstalled += 1
                    continue
                }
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
