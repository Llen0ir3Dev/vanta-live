package com.vanta.live.ui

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
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*

@Composable
fun RemoteCameraScreen(onGoToStudio: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = screen,
            end = screen,
            top = inline,
            bottom = huge,
        ),
        verticalArrangement = Arrangement.spacedBy(section),
    ) {
        item {
            ScreenHeader(
                title = "Remote Camera",
                subtitle = "Pair a second phone as a wireless camera",
                horizontalPadding = 0.dp,
            )
        }

        item {
            VantaCard {
                PairingIllustration()
                Spacer(Modifier.height(group))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        VantaText(text = "Pairing Session", style = labelLarge, color = TextPrimary)
                        VantaText(text = "No host session is running", style = bodySmall, color = TextTertiary)
                    }
                    VantaStatusChip(text = "Offline", state = StatusState.Disconnected)
                }

                Spacer(Modifier.height(group))
                QrPlaceholder()
                Spacer(Modifier.height(group))
                InfoBanner(
                    message = "A pairing QR code is only ever generated from a real pairing session. Because the WebRTC transport is not part of V1, VANTA deliberately shows no QR code instead of a fake one.",
                    variant = InfoVariant.Info,
                )
            }
        }

        item {
            VantaSection(
                title = "Connection",
                trailing = { VantaChip(text = "V1 • Planned", variant = ChipVariant.Default) },
            ) {
                RoadmapRow(
                    title = "Transport",
                    detail = "Direct peer-to-peer over WebRTC",
                    value = "Not available",
                )
                RoadmapRow(
                    title = "Connection Quality",
                    detail = "Live RTT, packet loss and bitrate",
                    value = "Planned",
                )
                RoadmapRow(
                    title = "Camera Selection",
                    detail = "Switch front and rear camera on the guest phone",
                    value = "Planned",
                )
                RoadmapRow(
                    title = "Audio Selection",
                    detail = "Guest microphone mixed into the program",
                    value = "Planned",
                )
                RoadmapRow(
                    title = "Reconnect",
                    detail = "Automatic resume after a network drop",
                    value = "Planned",
                )
                Spacer(Modifier.height(group))
                VantaRow(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "This Device")
                        VantaText(text = "Ready to host", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Guest Devices")
                        VantaText(text = "None paired", style = labelMedium, color = TextTertiary)
                    }
                }
            }
        }

        item {
            VantaSection(title = "How It Will Work") {
                StepRow(number = "1", text = "Open Remote Camera on this phone and start a pairing session.")
                StepRow(number = "2", text = "Scan the real QR code with the second phone, or enter the session PIN.")
                StepRow(number = "3", text = "The guest camera streams into a Remote Camera layer on your scene.")
                Spacer(Modifier.height(group))
                InfoBanner(
                    message = "Until that pipeline ships, screen capture, overlays, audio and MP4 recording all work locally. No meeting app or camera bridge is required.",
                    variant = InfoVariant.Info,
                )
            }
        }

        item {
            VantaSection(title = "Available Today") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VantaIcon(Glyph.CHECK, Modifier.size(16.dp), Success)
                    Spacer(Modifier.width(inlineSm))
                    VantaText(
                        text = "Local screen recording, scenes, overlays, mixer and library",
                        style = bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(group))
                VantaButton(
                    text = "Open Studio",
                    onClick = onGoToStudio,
                    variant = ButtonVariant.Primary,
                    size = ButtonSize.Large,
                    leadingIcon = { VantaIcon(Glyph.STUDIO, Modifier.size(20.dp), TextInverse) },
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
            .clip(RoundedCornerShape(card))
            .background(Brush.linearGradient(listOf(BackgroundSecondary, Background)))
            .border(1.dp, Border, RoundedCornerShape(card))
            .padding(vertical = group),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeviceCard(
                glyph = Glyph.STUDIO,
                title = "This Phone",
                subtitle = "Host",
                accent = Cyan,
            )
            LinkDots()
            DeviceCard(
                glyph = Glyph.CAMERA,
                title = "Second Phone",
                subtitle = "Camera Guest",
                accent = Purple,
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 104.dp)
                .clip(RoundedCornerShape(card))
                .background(SurfaceElevated)
                .border(1.5.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(card))
                .padding(inline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(md))
                    .background(Background),
                contentAlignment = Alignment.Center,
            ) {
                if (glyph == Glyph.STUDIO) {
                    VantaMark(size = 28.dp, showSpark = false)
                } else {
                    VantaIcon(glyph, Modifier.size(24.dp), accent)
                }
            }
        }
        Spacer(Modifier.height(inline))
        VantaText(text = title, style = labelMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        VantaText(text = subtitle, style = labelSmall, color = TextTertiary)
    }
}

@Composable
private fun LinkDots() {
    Row(
        modifier = Modifier.padding(horizontal = group),
        horizontalArrangement = Arrangement.spacedBy(inlineSm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(0.25f, 0.45f, 0.7f, 0.45f, 0.25f).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(xs))
                    .background(Cyan.copy(alpha = alpha)),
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
                .size(180.dp)
                .clip(RoundedCornerShape(card))
                .background(Background),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val s = size.minDimension
                val stroke = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f)),
                )
                drawRoundRect(
                    color = Border,
                    cornerRadius = CornerRadius(card.toPx()),
                    size = Size(size.width, size.height),
                    style = stroke,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                VantaIcon(Glyph.QR, Modifier.size(48.dp), TextDisabled)
                Spacer(Modifier.height(group))
                VantaText(
                    text = "PAIRING OFFLINE",
                    style = monoSmall,
                    color = TextDisabled,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp,
                )
                Spacer(Modifier.height(xs))
                VantaText(
                    text = "No real session to encode",
                    style = labelSmall,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(group))
        VantaText(
            text = "The QR area stays empty until a genuine pairing session exists.",
            style = labelSmall,
            color = TextDisabled,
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
            .padding(vertical = xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            VantaText(text = title, style = labelMedium, color = TextPrimary, fontWeight = FontWeight.Medium)
            VantaText(text = detail, style = labelSmall, color = TextTertiary)
        }
        VantaChip(text = value, variant = ChipVariant.Default)
    }
}

@Composable
private fun StepRow(number: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = xs),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(md))
                .background(Purple.copy(alpha = 0.16f))
                .border(1.dp, Purple.copy(alpha = 0.4f), RoundedCornerShape(md)),
            contentAlignment = Alignment.Center,
        ) {
            VantaText(text = number, style = monoSmall, color = Purple, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(group))
        VantaText(
            text = text,
            style = labelSmall,
            color = TextTertiary,
            modifier = Modifier.weight(1f),
        )
    }
}