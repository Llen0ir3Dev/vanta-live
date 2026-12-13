package com.vanta.live.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.R
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaText

/**
 * The official VANTA Live symbol, rendered from the supplied transparent asset.
 * The vector fallback was removed so the brand mark is pixel-identical to the
 * design source at every size. The legacy `showSpark` parameter is retained for
 * source compatibility with earlier call sites and has no effect.
 */
@Composable
fun VantaMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    showSpark: Boolean = true,
) {
    Image(
        painter = painterResource(R.drawable.vanta_symbol),
        contentDescription = "VANTA Live",
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
    )
}

@Composable
fun LiveBadge(modifier: Modifier = Modifier, label: String = "LIVE") {
    Row(
        modifier = modifier
            .background(VantaCyan.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
            .border(1.dp, VantaCyan.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(VantaCyan, RoundedCornerShape(3.dp)),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = VantaCyan,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
        )
    }
}

@Composable
fun VantaWordmark(
    modifier: Modifier = Modifier,
    markSize: Dp = 30.dp,
    textSize: Int = 18,
    showLive: Boolean = true,
    showSlogan: Boolean = false,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        VantaMark(size = markSize)
        Spacer(Modifier.width(9.dp))
        Column(verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "VANTA",
                    color = VantaText,
                    fontSize = textSize.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.6.sp,
                )
                if (showLive) {
                    Spacer(Modifier.width(6.dp))
                    LiveBadge()
                }
            }
            if (showSlogan) {
                Text(
                    text = "Your stream. Your vision.",
                    color = VantaCyan.copy(alpha = 0.75f),
                    fontSize = 9.sp,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}
