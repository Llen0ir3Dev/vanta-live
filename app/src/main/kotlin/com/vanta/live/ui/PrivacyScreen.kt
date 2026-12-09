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
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.InfoNote
import com.vanta.live.ui.components.LabelValue
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.VantaButton
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaSuccess
import com.vanta.live.ui.theme.VantaText

const val PRIVACY_URL = "https://github.com/Llen0ir3Dev/vanta-live/blob/main/docs/PRIVACY.md"

/**
 * Plain-language privacy policy, available offline inside the app. This is the
 * same text published in docs/PRIVACY.md and linked from the Play listing.
 */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current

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
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VantaIconButton(
                    glyph = Glyph.CHEVRON_RIGHT,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.rotate(180f),
                )
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        text = "Privacy policy",
                        color = VantaText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Private by design, on-device by default",
                        color = VantaMuted,
                        fontSize = 10.sp,
                    )
                }
                MiniChip(text = "No network", color = VantaSuccess)
            }
        }

        item {
            VantaPanel {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniChip(text = "Offline", color = VantaCyan)
                    MiniChip(text = "No account", color = VantaCyan)
                    MiniChip(text = "No ads", color = VantaCyan)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "VANTA Live records your screen and audio locally on your device. " +
                        "This build has no internet permission and does not upload, sell or share " +
                        "any personal data.",
                    color = VantaMuted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                )
            }
        }

        item {
            PrivacySection(title = "1. What the app accesses") {
                PrivacyPoint(
                    title = "Screen capture",
                    body = "Only after Android shows its own consent dialog and you approve it. " +
                        "Capture starts when you tap record and stops when you stop the recording.",
                )
                PrivacyPoint(
                    title = "Microphone",
                    body = "Only when the microphone source is selected and you grant RECORD_AUDIO. " +
                        "Audio is encoded into your local recording.",
                )
                PrivacyPoint(
                    title = "Images you pick",
                    body = "A photo chosen for a scene is copied into VANTA's private app storage so " +
                        "the scene keeps working after a restart.",
                )
                PrivacyPoint(
                    title = "Recordings and settings",
                    body = "MP4 files are written to Movies/VANTA Live through Android MediaStore. " +
                        "Scenes, sources and preferences stay in VANTA's private app storage.",
                )
            }
        }

        item {
            PrivacySection(title = "2. What is never collected") {
                LabelValue("Account", "Not required")
                LabelValue("Analytics / telemetry", "None")
                LabelValue("Advertising", "None")
                LabelValue("Uploads", "None")
                Spacer(Modifier.height(8.dp))
                InfoNote(
                    text = "VANTA Live V1 declares no INTERNET permission. Every recording, scene " +
                        "and setting remains on your device.",
                    accent = VantaSuccess,
                )
            }
        }

        item {
            PrivacySection(title = "3. Storage and deletion") {
                Text(
                    text = "Delete a clip from Library and VANTA removes the MediaStore item, which " +
                        "also removes it from your gallery. Uninstalling VANTA removes its scenes, " +
                        "preferences and recording index; MP4 files already saved to your gallery " +
                        "remain until you delete them.",
                    color = VantaMuted,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                )
            }
        }

        item {
            PrivacySection(title = "4. Permissions explained") {
                PrivacyPoint(
                    title = "RECORD_AUDIO",
                    body = "Captures the microphone for the audio track and the live input meter.",
                )
                PrivacyPoint(
                    title = "POST_NOTIFICATIONS",
                    body = "Shows the required foreground-service notification and stop controls " +
                        "while a recording is running.",
                )
                PrivacyPoint(
                    title = "Foreground service",
                    body = "Keeps screen capture and encoding alive when you switch apps. Android " +
                        "always displays an ongoing notification.",
                )
            }
        }

        item {
            PrivacySection(title = "5. Children and contact") {
                Text(
                    text = "VANTA Live is a general-audience content-creation tool and is not directed " +
                        "at children under 13. Questions about this policy can be filed at " +
                        "github.com/Llen0ir3Dev/vanta-live/issues.",
                    color = VantaMuted,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(10.dp))
                VantaButton(
                    text = "Open published policy",
                    onClick = { runCatching { uriHandler.openUri(PRIVACY_URL) } },
                    primary = false,
                    glyph = Glyph.LINK,
                )
            }
        }

        item {
            Text(
                text = "Effective 8 December 2026 • VANTA Live 1.0",
                color = VantaMuted,
                fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun PrivacySection(
    title: String,
    content: @Composable () -> Unit,
) {
    VantaPanel {
        SectionLabel(text = title)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun PrivacyPoint(title: String, body: String) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(
            text = title,
            color = VantaText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = body,
            color = VantaMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
    }
}
