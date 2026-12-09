package com.vanta.live.remote

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vanta.live.remote.PairingViewModel
import kotlinx.coroutines.launch

/**
 * Host pairing screen showing QR code, PIN, and connected guests.
 *
 * This is the main screen for the host device - it displays:
 * - Large QR code for easy scanning
 * - 4-digit PIN for manual entry
 * - Live list of connected guests with status
 * - Connection controls (start/stop hosting)
 */
@Composable
fun PairingHostScreen(
    viewModel: PairingViewModel = viewModel(),
    onClose: () -> Unit = {},
) {
    var showPin by remember { mutableStateOf(false) }
    var showRegenerateDialog by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(viewModel.isHosting) {
        if (viewModel.isHosting) {
            // Auto-start hosting when screen appears
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top App Bar
        TopAppBar(
            title = { Text("Remote Camera") },
            navigationIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        painterResource(id = androidx.compose.ui.R.drawable.ic_menu_close),
                        contentDescription = "Close",
                    )
                }
            },
            actions = {
                if (viewModel.isHosting) {
                    IconButton(onClick = { viewModel.stopHosting() }) {
                        Icon(
                            painterResource(id = androidx.compose.ui.R.drawable.ic_media_pause),
                            contentDescription = "Stop hosting",
                        )
                    }
                } else {
                    IconButton(onClick = { viewModel.startHosting() }) {
                        Icon(
                            painterResource(id = androidx.compose.ui.R.drawable.ic_media_play),
                            contentDescription = "Start hosting",
                        )
                    }
                }
                IconButton(onClick = { showRegenerateDialog = true }) {
                    Icon(
                        painterResource(id = androidx.compose.ui.R.drawable.ic_menu_refresh),
                        contentDescription = "Regenerate session",
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh
            ),
        )

        // QR Code Section
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer
            ),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Scan to Join",
                    fontSize = 20.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))

                // QR Code Image
                viewModel.qrBitmap?.let { bitmap ->
                    val imageBitmap = bitmap.asImageBitmap()
                    androidx.compose.foundation.Image(
                        bitmap = imageBitmap,
                        contentDescription = "QR code for session ${viewModel.sessionId}",
                        modifier = Modifier.size(280.dp),
                        contentScale = ContentScale.Fit,
                    )
                } ?: Box(
                    modifier = Modifier.size(280.dp)
                        .background(Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(16.dp))

                // Session ID
                Text(
                    "Session: ${viewModel.sessionId}",
                    fontSize = 14.sp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                )

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))

                // PIN Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "PIN: ",
                        fontSize = 16.sp,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (showPin) viewModel.pin else "••••",
                        fontSize = 24.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        letterSpacing = 8.sp,
                    )
                    IconButton(onClick = { showPin = !showPin }) {
                        Icon(
                            painterResource(
                                id = if (showPin) androidx.compose.ui.R.drawable.ic_menu_close else androidx.compose.ui.R.drawable.ic_menu_visibility
                            ),
                            contentDescription = if (showPin) "Hide PIN" else "Show PIN",
                        )
                    }
                }

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))

                // Signaling URL (small)
                Text(
                    "Server: ${viewModel.signalingUrl}",
                    fontSize = 12.sp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.overflow.TextOverflow.Ellipsis,
                )
            }
        }

        // Connected Guests Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Connected Guests (${viewModel.connectedGuests.size})",
                        fontSize = 18.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    )
                    if (viewModel.connectedGuests.isEmpty() && viewModel.isHosting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }

                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(12.dp))

                if (viewModel.connectedGuests.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                painterResource(id = androidx.compose.ui.R.drawable.ic_menu_camera),
                                contentDescription = "",
                                tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(48.dp),
                            )
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                viewModel.isHosting
                                    ? "Waiting for guests to join…"
                                    : "Start hosting to accept connections",
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 16.sp,
                            )
                        }
                    }
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(viewModel.connectedGuests) { guest ->
                            GuestListItem(guest = guest)
                        }
                    }
                }
            }
        }

        // Error Banner
        viewModel.error?.let { error ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = androidx.compose.material3.MaterialTheme.colorScheme.errorContainer
                ),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(id = androidx.compose.ui.R.drawable.ic_dialog_alert),
                        contentDescription = "",
                        tint = androidx.compose.material3.MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(24.dp).padding(end = 12.dp),
                    )
                    Text(
                        error,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.clearError() }) {
                        Icon(
                            painterResource(id = androidx.compose.ui.R.drawable.ic_menu_close),
                            contentDescription = "Dismiss",
                            tint = androidx.compose.material3.MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Individual guest item in the connected guests list.
 */
@Composable
fun GuestListItem(guest: GuestInfo) {
    val connectionColor = when (guest.connectionState) {
        GuestInfo.ConnectionState.CONNECTED -> androidx.compose.material3.MaterialTheme.colorScheme.primary
        GuestInfo.ConnectionState.CONNECTING -> androidx.compose.material3.MaterialTheme.colorScheme.secondary
        GuestInfo.ConnectionState.DISCONNECTED -> androidx.compose.material3.MaterialTheme.colorScheme.error
        GuestInfo.ConnectionState.FAILED -> androidx.compose.material3.MaterialTheme.colorScheme.error
        GuestInfo.ConnectionState.CLOSED -> androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Status indicator
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(connectionColor, androidx.compose.foundation.shape.CircleShape)
            )

            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(12.dp))

            // Guest info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    guest.name,
                    fontSize = 16.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                )
                Text(
                    "${guest.statusText} • ${guest.capabilities.maxVideoWidth}x${guest.capabilities.maxVideoHeight} @ ${guest.capabilities.maxBitrateKbps}kbps",
                    fontSize = 12.sp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Video/Audio indicators
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (guest.cameraTrack != null) {
                    Icon(
                        painterResource(id = androidx.compose.ui.R.drawable.ic_menu_camera),
                        contentDescription = "Video active",
                        tint = if (guest.isVideoHidden) androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else androidx.compose.material3.MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp).padding(end = 8.dp),
                    )
                }
                if (guest.audioTrack != null) {
                    Icon(
                        painterResource(id = androidx.compose.ui.R.drawable.ic_btn_speak_now),
                        contentDescription = if (guest.isAudioMuted) "Audio muted" : "Audio active",
                        tint = if (guest.isAudioMuted) androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f) else androidx.compose.material3.MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp).padding(end = 8.dp),
                    )
                }
            }
        }
    }
}

/**
 * Preview composable for design-time preview.
 */
@Preview(
    name = "PairingHostScreen - Hosting",
    showBackground = true,
    widthDp = 360,
    heightDp = 640,
)
@Composable
fun PairingHostScreenPreviewHosting() {
    val viewModel = PairingViewModel().apply {
        isHosting = true
        connectedGuests.addAll(listOf(
            GuestInfo(
                peerId = "guest-1",
                name = "Alice's iPhone",
                connectionState = GuestInfo.ConnectionState.CONNECTED,
                capabilities = GuestInfo.GuestCapabilities(maxVideoWidth = 1920, maxVideoHeight = 1080),
            ),
            GuestInfo(
                peerId = "guest-2",
                name = "Bob's Pixel",
                connectionState = GuestInfo.ConnectionState.CONNECTING,
            ),
        ))
    }
    PairingHostScreen(viewModel = viewModel)
}

@Preview(
    name = "PairingHostScreen - Waiting",
    showBackground = true,
    widthDp = 360,
    heightDp = 640,
)
@Composable
fun PairingHostScreenPreviewWaiting() {
    val viewModel = PairingViewModel().apply {
        isHosting = true
    }
    PairingHostScreen(viewModel = viewModel)
}

@Preview(
    name = "PairingHostScreen - Not Hosting",
    showBackground = true,
    widthDp = 360,
    heightDp = 640,
)
@Composable
fun PairingHostScreenPreviewNotHosting() {
    val viewModel = PairingViewModel().apply {
        isHosting = false
    }
    PairingHostScreen(viewModel = viewModel)
}