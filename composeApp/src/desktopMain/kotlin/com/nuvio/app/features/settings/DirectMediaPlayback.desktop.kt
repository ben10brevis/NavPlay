package com.nuvio.app.features.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
internal actual fun rememberLocalVideoPicker(
    onPicked: (PickedLocalVideo) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val scope = rememberCoroutineScope()
    val latestOnPicked = rememberUpdatedState(onPicked)
    val latestOnError = rememberUpdatedState(onError)

    return {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dialog = FileDialog(null as Frame?, "Select Video", FileDialog.LOAD)
                    dialog.isVisible = true
                    val directory = dialog.directory ?: return@runCatching null
                    val fileName = dialog.file ?: return@runCatching null
                    val file = File(directory, fileName)
                    PickedLocalVideo(
                        uri = file.toURI().toString(),
                        displayName = file.name,
                    )
                }
            }
            result.onSuccess { picked ->
                if (picked != null) latestOnPicked.value(picked)
            }.onFailure { error ->
                latestOnError.value(error.message ?: "Unable to open selected video")
            }
        }
    }
}
