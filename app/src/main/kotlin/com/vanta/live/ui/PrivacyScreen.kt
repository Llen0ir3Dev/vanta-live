package com.vanta.live.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*

const val PRIVACY_URL = "https://github.com/Llen0ir3Dev/vanta-live/blob/main/docs/PRIVACY.md"

/**
 * Plain-language privacy policy, available offline inside the app. This is the
 * same text published in docs/PRIVACY.md and linked from the Play listing.
 */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current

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
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VantaIconButton(
                    onClick = onBack,
                    variant = IconButtonVariant.Standard,
                    contentDescription = "Back",
                ) {
                    VantaIcon(Glyph.CHEVRON_RIGHT, Modifier.size(20.dp).rotate(180f), TextSecondary)
                }
                Column(modifier = Modifier.weight(1f).padding(start = inline)) {
                    VantaText(text = "Privacy Policy", style = headlineSmall, color = TextPrimary)
                    VantaText(text = "Private by design, on-device by default", style = bodySmall, color = TextTertiary)
                }
                VantaChip(text = "No Network", variant = ChipVariant.Success)
            }
        }

        item {
            VantaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(inlineSm),
                ) {
                    VantaChip(text = "Offline", variant = ChipVariant.Info)
                    VantaChip(text = "No Account", variant = ChipVariant.Info)
                    VantaChip(text = "No Ads", variant = ChipVariant.Info)
                }
                Spacer(Modifier.height(group))
                VantaText(
                    text = "VANTA Live records your screen and audio locally on your device. This build has no internet permission and does not upload, sell or share any personal data.",
                    style = bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        item {
            PrivacySection(title = "1. What the App Accesses") {
                PrivacyPoint(
                    title = "Screen Capture",
                    body = "Only after Android shows its own consent dialog and you approve it. Capture starts when you tap record and stops when you stop the recording."
                )
                PrivacyPoint(
                    title = "Microphone",
                    body = "Only when the microphone source is selected and you grant RECORD_AUDIO. Audio is encoded into your local recording."
                )
                PrivacyPoint(
                    title = "Images You Pick",
                    body = "A photo chosen for a scene is copied into VANTA's private app storage so the scene keeps working after a restart."
                )
                PrivacyPoint(
                    title = "Recordings and Settings",
                    body = "MP4 files are written to Movies/VANTA Live through Android MediaStore. Scenes, sources and preferences stay in VANTA's private app storage."
                )
            }
        }

        item {
            PrivacySection(title = "2. What Is Never Collected") {
                VantaRow(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Account")
                        VantaText(text = "Not required", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Analytics / Telemetry")
                        VantaText(text = "None", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Advertising")
                        VantaText(text = "None", style = labelMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        VantaLabel(text = "Uploads")
                        VantaText(text = "None", style = labelMedium, color = TextPrimary)
                    }
                }
                Spacer(Modifier.height(group))
                InfoBanner(
                    message = "VANTA Live V1 declares no INTERNET permission. Every recording, scene and setting remains on your device.",
                    variant = InfoVariant.Success,
                )
            }
        }

        item {
            PrivacySection(title = "3. Storage and Deletion") {
                VantaText(
                    text = "Delete a clip from Library and VANTA removes the MediaStore item, which also removes it from your gallery. Uninstalling VANTA removes its scenes, preferences and recording index; MP4 files already saved to your gallery remain until you delete them.",
                    style = bodyMedium,
                    color = TextSecondary,
                    lineHeight = 22.sp,
                )
            }
        }

        item {
            PrivacySection(title = "4. Permissions Explained") {
                PrivacyPoint(
                    title = "RECORD_AUDIO",
                    body = "Captures the microphone for the audio track and the live input meter."
                )
                PrivacyPoint(
                    title = "POST_NOTIFICATIONS",
                    body = "Shows the required foreground-service notification and stop controls while a recording is running."
                )
                PrivacyPoint(
                    title = "Foreground Service",
                    body = "Keeps screen capture and encoding alive when you switch apps. Android always displays an ongoing notification."
                )
            }
        }

        item {
            PrivacySection(title = "5. Children and Contact") {
                VantaText(
                    text = "VANTA Live is a general-audience content-creation tool and is not directed at children under 13. Questions about this policy can be filed at github.com/Llen0ir3Dev/vanta-live/issues.",
                    style = bodyMedium,
                    color = TextSecondary,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(group))
                VantaButton(
                    text = "Open Published Policy",
                    onClick = { runCatching { uriHandler.openUri(PRIVACY_URL) } },
                    variant = ButtonVariant.Secondary,
                    size = ButtonSize.Medium,
                    leadingIcon = { VantaIcon(Glyph.LINK, Modifier.size(16.dp), TextPrimary) },
                )
            }
        }

        item {
            VantaText(
                text = "Effective 8 December 2026 • VANTA Live 1.0",
                style = labelSmall,
                color = TextDisabled,
                modifier = Modifier.padding(horizontal = inline),
            )
        }
    }
}

@Composable
private fun PrivacySection(
    title: String,
    content: @Composable () -> Unit,
) {
    VantaSection(title = title) {
        content()
    }
}

@Composable
private fun PrivacyPoint(title: String, body: String) {
    Column(modifier = Modifier.padding(bottom = group)) {
        VantaText(text = title, style = labelLarge, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(xs))
        VantaText(text = body, style = bodySmall, color = TextSecondary, lineHeight = 18.sp)
    }
}