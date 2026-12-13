package com.vanta.live.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vanta.live.ui.VantaDestination
import com.vanta.live.ui.components.Glyph
import com.vanta.live.ui.components.VantaIcon
import com.vanta.live.ui.theme.Vanta

/**
 * Bottom navigation with icon + text in mockup order. The selected destination gets a
 * rounded pill; [selectable] supplies Tab role and the selected state for
 * accessibility. The bar paints its background behind the system navigation
 * inset and keeps 48dp touch targets.
 */
@Composable
fun VantaNavBar(
    selected: VantaDestination,
    onSelect: (VantaDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Vanta.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background),
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = colors.border.copy(alpha = 0.7f),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VantaDestination.entries.forEach { destination ->
                val isSelected = destination == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelect(destination) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) colors.navSelected else Color.Transparent,
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VantaIcon(
                                glyph = destination.icon,
                                modifier = Modifier.size(18.dp),
                                tint = if (isSelected) colors.textPrimary else colors.textSecondary,
                                strokeWidth = if (isSelected) 2.2.dp else 1.8.dp,
                            )
                            Text(
                                text = destination.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
