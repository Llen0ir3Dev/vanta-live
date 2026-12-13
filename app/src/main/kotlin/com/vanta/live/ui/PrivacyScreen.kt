package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.theme.Vanta
import com.vanta.live.ui.theme.VantaDisplay

const val PRIVACY_URL = "https://llen0ir3dev.github.io/vanta-live/privacy/"

/**
 * Plain-language privacy summary available offline. The authoritative text is
 * the published policy at [PRIVACY_URL]; this screen mirrors docs/PRIVACY.md.
 */
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val colors = Vanta.colors
    val uriHandler = LocalUriHandler.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.surface)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    VantaIcon(
                        glyph = Glyph.CHEVRON_RIGHT,
                        modifier = Modifier.size(20.dp).rotate(180f),
                        tint = colors.textPrimary,
                        strokeWidth = 2.dp,
                    )
                }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        text = "Privacy policy",
                        color = colors.textPrimary,
                        style = VantaDisplay.title,
                    )
                    Text(
                        text = "VANTA Live V2 · effective 13 December 2026",
                        color = colors.textTertiary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        item {
            SectionCard {
                Text(
                    text = "VANTA Live is an Android livestreaming studio. V2 connects to your YouTube " +
                        "channel so you can create and manage broadcasts.",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Bullet("Signing in with Google is required to connect a channel.")
                Bullet("OAuth access tokens are short-lived and held in memory only.")
                Bullet("No analytics, telemetry, advertising or crash-reporting SDK.")
                Bullet("Scenes, settings and your broadcast list stay on your device.")
            }
        }

        item {
            SectionCard {
                Section("What the app accesses")
                Point(
                    "Google account",
                    "Used only when you tap Login and complete Google Sign-In.",
                )
                Point(
                    "YouTube channel & broadcasts",
                    "Your channel name, avatar, subscriber count and your own broadcasts, read with the " +
                        "YouTube scopes you approve.",
                )
                Point(
                    "Broadcast management",
                    "Only when you create or end a livestream in VANTA, through the YouTube Data API.",
                )
                Point(
                    "Camera & microphone",
                    "Only when you grant permission and enable them for a stream.",
                )
            }
        }

        item {
            SectionCard {
                Section("Storage and deletion")
                Text(
                    text = "The account email, channel id and a small local broadcast index are stored " +
                        "in private app storage. Access tokens are never persisted. Signing out removes " +
                        "the stored account data; uninstalling removes private scenes and settings. " +
                        "YouTube content is managed on YouTube.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        item {
            SectionCard {
                Section("What is never collected")
                Bullet("No analytics, usage tracking, advertising ID or crash reports.")
                Bullet("No passwords or OAuth client secrets.")
                Bullet("No remote backups of your scenes or settings.")
                Bullet("No selling or sharing of personal data.")
                Bullet("No access to contacts, location, calendars, SMS or call logs.")
            }
        }

        item {
            SectionCard {
                Section("Permissions")
                Point("INTERNET", "Talk to Google Sign-In and the YouTube APIs.")
                Point("RECORD_AUDIO", "Capture the microphone when enabled for a stream.")
                Point("CAMERA", "Capture video when enabled for a stream.")
                Point("Notifications", "Show foreground-service and live-status notifications.")
            }
        }

        item {
            SectionCard {
                Section("Children and contact")
                Text(
                    text = "VANTA Live is not directed at children under 13. YouTube requires users to " +
                        "meet its minimum age. Questions can be filed on the project issue tracker.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accent)
                    .clickable { runCatching { uriHandler.openUri(PRIVACY_URL) } }
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "Open published policy",
                    color = colors.onAccent,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    val colors = Vanta.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        content()
    }
}

@Composable
private fun Section(text: String) {
    Text(
        text = text.uppercase(),
        color = Vanta.colors.textTertiary,
        style = VantaDisplay.section,
        modifier = Modifier.padding(bottom = 10.dp),
    )
}

@Composable
private fun Bullet(text: String) {
    val colors = Vanta.colors
    Row(modifier = Modifier.padding(vertical = 3.dp)) {
        Text("•", color = colors.accent, fontSize = 13.sp)
        Spacer(Modifier.size(8.dp))
        Text(
            text = text,
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Point(title: String, body: String) {
    val colors = Vanta.colors
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(
            text = title,
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = body,
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
