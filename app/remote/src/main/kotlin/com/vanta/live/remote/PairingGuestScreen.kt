package com.vanta.live.remote

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Guest pairing screen for joining a remote session.
 *
 * Shows:
 * - Camera preview (local camera)
 * - Join session button (scan QR or enter PIN)
 * - Permission requests for camera/microphone
 * - Connection status
 */
@Composable
fun PairingGuestScreen(
    viewModel: PairingGuestViewModel = viewModel(),
    onJoinSuccess: (RemoteCameraSource) -> Unit = {},
    onClose: () -> Unit = {},
) {
    val context = LocalContext.current
    var showPinEntry by remember { mutableStateOf(false) }
    var pinCode by remember { mutableStateOf("") }
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

    // Camera preview
    val previewView = remember { PreviewView(context).apply {
        layoutParams = android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )
        scaleType = PreviewView.ScaleType.FILL_CENTER
    } }

    // Request permissions on first composition
    androidx.compose.runtime.LaunchedEffect(Unit) {
        requestPermissionsIfNeeded()
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top App Bar
        TopAppBar(
            title = { Text("Join Session") },
            navigationIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        painterResource(id = androidx.compose.ui.R.drawable.ic_menu_close),
                        contentDescription = "Close",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh
            ),
        )

        // Camera Preview Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer
            ),
            shape = RoundedCornerShape(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                if (hasCameraPermission(context)) {
                    // Camera preview using AndroidView
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    // Permission request state
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            painterResource(id = androidx.compose.ui.R.drawable.ic_menu_camera),
                            contentDescription = "",
                            tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(64.dp),
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Camera permission required",
                            fontSize = 18.sp,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { requestPermissionsIfNeeded() }) {
                            Text("Grant Permission")
                        }
                    }
                }

                // Connection status overlay
                if (viewModel.isConnecting) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(48.dp),
                            )
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Connecting to session…",
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp,
                            )
                        }
                    }
                }
            }
        }

        // Join Controls Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer
            ),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    "Enter Session Details",
                    fontSize = 20.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))

                // Session ID / QR scan option
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            "Session ID",
                            fontSize = 14.sp,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            viewModel.sessionId ?: "Scan QR code",
                            fontSize = 16.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        )
                    }
                    IconButton(onClick = { /* TODO: Launch QR scanner */ }) {
                        Icon(
                            painterResource(id = androidx.compose.ui.R.drawable.ic_menu_camera),
                            contentDescription = "Scan QR code",
                        )
                    }
                }

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))

                // PIN Entry
                Text(
                    "PIN (4 digits)",
                    fontSize = 14.sp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (0..3).forEach { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .background(
                                    androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest,
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            val char = if (index < pinCode.length) pinCode[index].toString() else ""
                            Text(
                                text = if (char.isNotEmpty()) char else "•",
                                fontSize = 24.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = if (char.isNotEmpty()) androidx.compose.material3.MaterialTheme.colorScheme.onSurface else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            )
                        }
                    }
                }

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))

                // Hidden text field for PIN input (handles keyboard)
                TextField(
                    value = pinCode,
                    onValueChange = { newPin ->
                        pinCode = newPin.filter { it.isDigit() }.take(4)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .opacity(0f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = VisualTransformation { text ->
                        androidx.compose.ui.text.AnnotatedString("•".repeat(text.text.length))
                    },
                    singleLine = true,
                )

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(24.dp))

                // Join Button
                Button(
                    onClick = {
                        if (pinCode.length == 4 && viewModel.sessionId != null) {
                            viewModel.joinSession(pinCode, onJoinSuccess)
                        }
                    },
                    enabled = pinCode.length == 4 && viewModel.sessionId != null && !viewModel.isConnecting,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    if (viewModel.isConnecting) {
                        CircularProgressIndicator(
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        Text("Join Session", fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                    }
                }

                // Error message
                viewModel.error?.let { error ->
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        error,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                        fontSize = 14.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Help text
        Text(
            "Ask the host for the Session ID and PIN, or scan their QR code",
            fontSize = 12.sp,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, bottom = 16.dp),
        )
    }
}

/**
 * ViewModel for guest pairing flow.
 */
class PairingGuestViewModel : androidx.lifecycle.ViewModel() {
    var sessionId: String? by androidx.compose.runtime.mutableStateOf(null)
        private set
    var isConnecting: Boolean by androidx.compose.runtime.mutableStateOf(false)
        private set
    var error: String? by androidx.compose.runtime.mutableStateOf(null)
        private set

    private val remoteCameraManager: RemoteCameraManager? = null // TODO: inject

    fun setSessionFromUri(uri: android.net.Uri) {
        sessionId = uri.getQueryParameter("session")
        val pin = uri.getQueryParameter("pin")
        if (pin != null && pin.length == 4) {
            // Auto-fill PIN from URI
        }
    }

    fun joinSession(pin: String, onSuccess: (RemoteCameraSource) -> Unit) {
        if (sessionId == null) {
            error = "No session ID"
            return
        }

        isConnecting = true
        error = null

        // TODO: Use RemoteCameraManager to join
        // remoteCameraManager?.joinAsGuest(
        //     sessionId = sessionId!!,
        //     signalingUrl = PairingViewModel.DEFAULT_SIGNALING_URL,
        //     pin = pin,
        //     onConnected = { source ->
        //         isConnecting = false
        //         onSuccess(source)
        //     },
        //     onError = { err ->
        //         isConnecting = false
        //         error = err
        //     }
        // )
    }

    fun clearError() {
        error = null
    }
}

/**
 * Check if camera permission is granted.
 */
private fun hasCameraPermission(context: android.content.Context): Boolean = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/**
 * Request camera and microphone permissions.
 */
private suspend fun requestPermissionsIfNeeded() {
    // TODO: Use ActivityCompat.requestPermissions via rememberLauncherForActivityResult
    // This would need to be called from an Activity/Fragment context
}

/**
 * Preview composable for design-time preview.
 */
@Preview(
    name = "PairingGuestScreen - Camera Preview",
    showBackground = true,
    widthDp = 360,
    heightDp = 640,
)
@Composable
fun PairingGuestScreenPreview() {
    val viewModel = PairingGuestViewModel().apply {
        sessionId = "ABC12345"
    }
    PairingGuestScreen(viewModel = viewModel)
}

@Preview(
    name = "PairingGuestScreen - Connecting",
    showBackground = true,
    widthDp = 360,
    heightDp = 640,
)
@Composable
fun PairingGuestScreenPreviewConnecting() {
    val viewModel = PairingGuestViewModel().apply {
        sessionId = "ABC12345"
        isConnecting = true
    }
    PairingGuestScreen(viewModel = viewModel)
}

@Preview(
    name = "PairingGuestScreen - Error",
    showBackground = true,
    widthDp = 360,
    heightDp = 640,
)
@Composable
fun PairingGuestScreenPreviewError() {
    val viewModel = PairingGuestViewModel().apply {
        sessionId = "ABC12345"
        error = "Connection failed: Session not found"
    }
    PairingGuestScreen(viewModel = viewModel)
}