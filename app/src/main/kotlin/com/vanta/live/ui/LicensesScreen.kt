package com.vanta.live.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.theme.Vanta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = Vanta.colors
    val notices by produceState<String?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("THIRD_PARTY_NOTICES.md")
                    .bufferedReader()
                    .use { it.readText() }
            }.getOrElse {
                "Third-party notices could not be loaded.\n\n${it.message ?: "Unknown error"}"
            }
        }
    }

    var showFontLicense by remember { mutableStateOf(false) }
    var fontLicenseText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showFontLicense) {
        if (showFontLicense && fontLicenseText == null) {
            fontLicenseText = withContext(Dispatchers.IO) { loadFontLicenseText(context) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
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
                    tint = colors.textSecondary,
                )
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        text = "Open-source licenses",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "VANTA Live is built with open-source software",
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                    )
                }
                MiniChip(text = "Apache 2.0", color = colors.cyan)
            }
        }
        item {
            LicensePanel {
                LicenseSectionLabel(text = "Application licence")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "VANTA Live\nCopyright © 2026 VANTA Live\n\nLicensed under the Apache License, Version 2.0. You may obtain a copy of the licence at https://www.apache.org/licenses/LICENSE-2.0.",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        item {
            LicensePanel {
                LicenseSectionLabel(
                    text = "Bundled fonts",
                    trailing = { MiniChip(text = "SIL OFL 1.1", color = colors.cyan) },
                )
                Spacer(Modifier.height(8.dp))
                FontNotice(
                    name = "Roboto",
                    attribution = "Copyright 2011 The Roboto Project Authors.",
                )
                Spacer(Modifier.height(8.dp))
                FontNotice(
                    name = "Roboto Condensed",
                    attribution = "Copyright 2011 The Roboto Project Authors.",
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Both families are bundled in the APK and licensed under the SIL Open " +
                        "Font License, Version 1.1. The licence allows bundling and redistribution " +
                        "but does not allow selling the fonts on their own. The complete licence " +
                        "text ships in assets/licenses/OFL-Roboto.txt and " +
                        "assets/licenses/OFL-RobotoCondensed.txt.",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(10.dp))
                LicenseTextButton(
                    text = if (showFontLicense) "Hide full OFL text" else "Show full OFL text",
                    onClick = { showFontLicense = !showFontLicense },
                )
                if (showFontLicense) {
                    Spacer(Modifier.height(10.dp))
                    val fontValue = fontLicenseText
                    if (fontValue == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colors.cyan,
                                strokeWidth = 2.dp,
                            )
                        }
                    } else {
                        LicenseMonoText(text = fontValue)
                    }
                }
            }
        }
        item {
            LicensePanel {
                LicenseSectionLabel(
                    text = "Third-party notices",
                    trailing = { MiniChip(text = "Bundled", color = colors.cyan) },
                )
                Spacer(Modifier.height(8.dp))
                val textValue = notices
                if (textValue == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.cyan,
                            strokeWidth = 2.dp,
                        )
                    }
                } else {
                    LicenseMonoText(text = textValue)
                }
            }
        }
    }
}

@Composable
private fun LicensePanel(content: @Composable () -> Unit) {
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
private fun LicenseSectionLabel(
    text: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(java.util.Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textTertiary,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun FontNotice(name: String, attribution: String) {
    val colors = Vanta.colors
    Column {
        Text(
            text = name,
            color = colors.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "$attribution Licensed under the SIL Open Font License 1.1.",
            color = colors.textSecondary,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
    }
}

@Composable
private fun LicenseMonoText(text: String) {
    val colors = Vanta.colors
    SelectionContainer {
        Text(
            text = text,
            color = colors.textSecondary,
            fontSize = 9.sp,
            lineHeight = 14.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.background)
                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                .padding(10.dp),
        )
    }
}

@Composable
private fun LicenseTextButton(text: String, onClick: () -> Unit) {
    val colors = Vanta.colors
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary,
        )
    }
}

private fun loadFontLicenseText(context: Context): String = runCatching {
    val roboto = context.assets.open("licenses/OFL-Roboto.txt")
        .bufferedReader()
        .use { it.readText() }
    val condensed = context.assets.open("licenses/OFL-RobotoCondensed.txt")
        .bufferedReader()
        .use { it.readText() }
    "ROBOTO\n\n$roboto\n\nROBOTO CONDENSED\n\n$condensed"
}.getOrElse {
    "The bundled font licence could not be loaded.\n\n${it.message ?: "Unknown error"}"
}
