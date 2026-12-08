package com.vanta.live.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.InfoNote
import com.vanta.live.ui.components.LabelValue
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.ScreenHeader
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.StatusPill
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.components.VantaMark
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.theme.VantaBg
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaFaint
import com.vanta.live.ui.theme.VantaGradients
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaPurple
import com.vanta.live.ui.theme.VantaSurfaceElevated
import com.vanta.live.ui.theme.VantaText

@Composable
fun RemoteCameraScreen(onGoToStudio: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Remote Camera",
                subtitle = "Pair a second phone as a wireless camera",
                horizontalPadding = 0.dp,
            )
        }
        item {
            VantaPanel {
                PairingIllustration()
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Pairing session",
                            color = VantaText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "No host session is running",
                            color = VantaMuted,
                            fontSize = 10.sp,
                        )
                    }
                    StatusPill(text = "Offline", color = VantaFaint)
                }
                Spacer(Modifier.height(12.dp))
                QrPlaceholder()
                Spacer(Modifier.height(10.dp))
                InfoNote(
                    text = "A pairing QR code is only ever generated from a real pairing session. Because the WebRTC transport is not part of V1, VANTA deliberately shows no QR code instead of a fake one.",
                )
            }
        }
        item {
            VantaPanel {
                SectionLabel(
                    text = "Connection",
                    trailing = { MiniChip(text = "V1 • Planned", color = VantaMuted) },
                )
                Spacer(Modifier.height(8.dp))
                RoadmapRow(
                    title = "Transport",
                    detail = "Direct peer-to-peer over WebRTC",
                    value = "Not available",
                )
                RoadmapRow(
                    title = "Connection quality",
                    detail = "Live RTT, packet loss and bitrate",
                    value = "Planned",
                )
                RoadmapRow(
                    title = "Camera selection",
                    detail = "Switch front and rear camera on the guest phone",
                    value = "Planned",
                )
                RoadmapRow(
                    title = "Audio selection",
                    detail = "Guest microphone mixed into the program",
                    value = "Planned",
                )
                RoadmapRow(
                    title = "Reconnect",
                    detail = "Automatic resume after a network drop",
                    value = "Planned",
                )
                Spacer(Modifier.height(8.dp))
                LabelValue("This device", "Ready to host")
                LabelValue("Guest devices", "None paired")
            }
        }
        item {
            VantaPanel {
                SectionLabel(text = "How it will work")
                Spacer(Modifier.height(8.dp))
                StepRow(number = "1", text = "Open Remote Camera on this phone and start a pairing session.")
                StepRow(number = "2", text = "Scan the real QR code with the second phone, or enter the session PIN.")
                StepRow(number = "3", text = "The guest camera streams into a Remote Camera layer on your scene.")
                Spacer(Modifier.height(8.dp))
                InfoNote(
                    text = "Until that pipeline ships, screen capture, overlays, audio and MP4 recording all work locally. No meeting app or camera bridge is required.",
                )
            }
        }
        item {
            VantaPanel {
                SectionLabel(text = "Available today")
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VantaIcon(Glyph.CHECK, Modifier.size(16.dp), VantaCyan)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Local screen recording, scenes, overlays, mixer and library",
                        color = VantaText,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                VantaButton(
                    text = "Open Studio",
                    onClick = onGoToStudio,
                    glyph = Glyph.STUDIO,
                )
            }
        }
    }
}

@Composable
private fun PairingIllustration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(VantaGradients.screen))
            .border(1.dp, VantaBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceCard(
                glyph = Glyph.STUDIO,
                title = "This phone",
                subtitle = "Host",
                accent = VantaCyan,
            )
            LinkDots()
            DeviceCard(
                glyph = Glyph.CAMERA,
                title = "Second phone",
                subtitle = "Camera guest",
                accent = VantaPurple,
            )
        }
    }
}

@Composable
private fun DeviceCard(
    glyph: Glyph,
    title: String,
    subtitle: String,
    accent: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(width = 58.dp, height = 98.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(VantaSurfaceElevated)
                .border(1.5.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(VantaBg),
                contentAlignment = Alignment.Center,
            ) {
                if (glyph == Glyph.STUDIO) {
                    VantaMark(size = 24.dp, showSpark = false)
                } else {
                    VantaIcon(glyph, Modifier.size(22.dp), accent)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            color = VantaText,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            color = VantaFaint,
            fontSize = 8.sp,
        )
    }
}

@Composable
private fun LinkDots() {
    Row(
        modifier = Modifier.padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(0.25f, 0.45f, 0.7f, 0.45f, 0.25f).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(VantaCyan.copy(alpha = alpha)),
            )
        }
    }
}

@Composable
private fun QrPlaceholder() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(168.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(VantaBg),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = VantaBorder,
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    size = Size(size.width, size.height),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f)),
                    ),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                VantaIcon(Glyph.QR, Modifier.size(44.dp), VantaFaint)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "PAIRING OFFLINE",
                    color = VantaFaint,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "No real session to encode",
                    color = VantaMuted.copy(alpha = 0.7f),
                    fontSize = 8.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "The QR area stays empty until a genuine pairing session exists.",
            color = VantaFaint,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RoadmapRow(
    title: String,
    detail: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = VantaText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = detail,
                color = VantaMuted,
                fontSize = 9.sp,
            )
        }
        MiniChip(text = value, color = VantaFaint)
    }
}

@Composable
private fun StepRow(number: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(VantaPurple.copy(alpha = 0.18f))
                .border(1.dp, VantaPurple.copy(alpha = 0.45f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                color = VantaPurple,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            color = VantaMuted,
            fontSize = 10.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
