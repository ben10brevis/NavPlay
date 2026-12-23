package com.nuvio.app.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerMode
import platform.UIKit.UIDocumentPickerViewController
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
@Composable
internal actual fun rememberLocalVideoPicker(
    onPicked: (PickedLocalVideo) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val presenter = LocalUIViewController.current
    val latestOnPicked = rememberUpdatedState(onPicked)
    val latestOnError = rememberUpdatedState(onError)

    val delegate = remember {
        object : NSObject(), UIDocumentPickerDelegateProtocol {
            override fun documentPicker(
                controller: UIDocumentPickerViewController,
                didPickDocumentsAtURLs: List<*>,
            ) {
                val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
                if (url == null) {
                    latestOnError.value("Unable to open selected video")
                    return
                }
                val uriString = url.absoluteString ?: url.path?.let { "file://$it" }
                if (uriString.isNullOrBlank()) {
                    latestOnError.value("Unable to resolve selected video path")
                    return
                }
                val displayName = url.lastPathComponent?.takeIf { it.isNotBlank() } ?: "Local Video"
                latestOnPicked.value(
                    PickedLocalVideo(
                        uri = uriString,
                        displayName = displayName,
                    ),
                )
            }
        }
    }

    return {
        val picker = UIDocumentPickerViewController(
            documentTypes = listOf(
                "public.movie",
                "public.video",
                "public.audiovisual-content",
                "public.data",
            ),
            inMode = UIDocumentPickerMode.UIDocumentPickerModeImport,
        )
        picker.delegate = delegate
        picker.allowsMultipleSelection = false
        presenter.presentViewController(picker, true, null)
    }
}
