package com.vanta.live.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.vanta.live.data.ImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Returns a launcher that opens the system photo picker and imports the chosen
 * image into app storage before calling [onPicked] with a durable file path.
 */
@Composable
fun rememberImagePicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) { ImageStore.import(context, uri) }
            if (path != null) {
                onPicked(path)
            } else {
                Toast.makeText(context, "That image could not be imported.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    return {
        runCatching {
            launcher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }.onFailure {
            Toast.makeText(context, "No image picker is available.", Toast.LENGTH_SHORT).show()
        }
    }
}
