package com.vanta.live.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.theme.*

/**
 * The VANTA geometric V mark. Purple-to-cyan with a cyan spark. Drawn as real
 * vector geometry, not an emoji or a bitmap.
 */
@Composable
fun VantaMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    showSpark: Boolean = true,
) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val brush = Brush.linearGradient(
            colors = listOf(PurpleElectric, Cyan),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        )
        val v = Path().apply {
            moveTo(w * 0.14f, h * 0.16f)
            lineTo(w * 0.5f, h * 0.84f)
            lineTo(w * 0.86f, h * 0.16f)
            lineTo(w * 0.66f, h * 0.16f)
            lineTo(w * 0.5f, h * 0.54f)
            lineTo(w * 0.34f, h * 0.16f)
            close()
        }
        drawPath(v, brush)
        if (showSpark) {
            drawCircle(
                color = Cyan,
                radius = w * 0.055f,
                center = Offset(w * 0.5f, h * 0.9f),
            )
        }
    }
}

@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    label: String = "LIVE",
) {
    Row(
        modifier = modifier
            .background(PurpleElectric.copy(alpha = 0.12f), RoundedCornerShape(sm))
            .border(1.dp, PurpleElectric.copy(alpha = 0.5f), RoundedCornerShape(sm))
            .padding(horizontal = inline, vertical = xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(Cyan, RoundedCornerShape(xs)),
        )
        Spacer(Modifier.width(xs))
        Text(
            text = label,
            color = Cyan,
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
        Spacer(Modifier.width(group))
        Column(verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "VANTA",
                    color = TextPrimary,
                    fontSize = textSize.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.6.sp,
                )
                if (showLive) {
                    Spacer(Modifier.width(inline))
                    LiveBadge()
                }
            }
            if (showSlogan) {
                Text(
                    text = "Your stream. Your vision.",
                    color = Cyan.copy(alpha = 0.75f),
                    fontSize = 9.sp,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}