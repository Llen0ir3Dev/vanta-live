package com.vanta.live.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.MiniChip
import com.vanta.live.ui.components.SectionLabel
import com.vanta.live.ui.components.VantaIconButton
import com.vanta.live.ui.components.VantaPanel
import com.vanta.live.ui.theme.VantaBg
import com.vanta.live.ui.theme.VantaBorder
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaText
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
                        text = "Open-source licenses",
                        color = VantaText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "VANTA Live is built with open-source software",
                        color = VantaMuted,
                        fontSize = 10.sp,
                    )
                }
                MiniChip(text = "Apache 2.0", color = VantaCyan)
            }
        }
        item {
            VantaPanel {
                SectionLabel(text = "Application licence")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "VANTA Live\nCopyright © 2026 VANTA Live\n\nLicensed under the Apache License, Version 2.0. You may obtain a copy of the licence at https://www.apache.org/licenses/LICENSE-2.0.",
                    color = VantaMuted,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        item {
            VantaPanel {
                SectionLabel(
                    text = "Third-party notices",
                    trailing = { MiniChip(text = "Bundled", color = VantaCyan) },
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
                            color = VantaCyan,
                            strokeWidth = 2.dp,
                        )
                    }
                } else {
                    SelectionContainer {
                        Text(
                            text = textValue,
                            color = VantaMuted,
                            fontSize = 9.sp,
                            lineHeight = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VantaBg)
                                .border(1.dp, VantaBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                        )
                    }
                }
            }
        }
    }
}
