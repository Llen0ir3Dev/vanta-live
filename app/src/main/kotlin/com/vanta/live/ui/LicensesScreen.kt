package com.vanta.live.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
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
                    VantaText(text = "Open-Source Licenses", style = headlineSmall, color = TextPrimary)
                    VantaText(text = "VANTA Live is built with open-source software", style = bodySmall, color = TextTertiary)
                }
                VantaChip(text = "Apache 2.0", variant = ChipVariant.Info)
            }
        }

        item {
            VantaCard {
                VantaSection(title = "Application Licence") {
                    VantaText(
                        text = "VANTA Live\nCopyright © 2026 VANTA Live\n\nLicensed under the Apache License, Version 2.0. You may obtain a copy of the licence at https://www.apache.org/licenses/LICENSE-2.0.",
                        style = bodyMedium,
                        color = TextSecondary,
                        lineHeight = 22.sp,
                    )
                }
            }
        }

        item {
            VantaSection(
                title = "Third-Party Notices",
                trailing = { VantaChip(text = "Bundled", variant = ChipVariant.Info) },
            ) {
                val textValue = notices
                if (textValue == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = huge),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Cyan,
                            strokeWidth = 2.dp,
                        )
                    }
                } else {
                    SelectionContainer {
                        VantaText(
                            text = textValue,
                            style = monoSmall,
                            color = TextTertiary,
                            lineHeight = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(md))
                                .background(Surface)
                                .border(1.dp, Border, RoundedCornerShape(md))
                                .padding(group),
                        )
                    }
                }
            }
        }
    }
}