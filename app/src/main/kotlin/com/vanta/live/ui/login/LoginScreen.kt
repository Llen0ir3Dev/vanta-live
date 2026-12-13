package com.vanta.live.ui.login

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vanta.live.R
import com.vanta.live.auth.AuthState
import com.vanta.live.ui.theme.Vanta

/**
 * Stateless sign-in surface. The shell owns the auth state machine; this screen
 * only renders it and forwards the two user intents it is given.
 */
@Composable
fun LoginScreen(
    state: AuthState,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The shell replaces this page as soon as an account is authorised.
    if (state is AuthState.SignedIn) return

    val colors = Vanta.colors
    val initializing = state is AuthState.Initializing
    val error = state as? AuthState.Error

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        AnimatedLoginBackground(modifier = Modifier.matchParentSize())

        val sidePadding = maxOf(maxWidth * 0.18f, 24.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = sidePadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(maxHeight * 0.12f))

            Image(
                painter = painterResource(R.drawable.vanta_symbol),
                contentDescription = null,
                modifier = Modifier.size(84.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.height(10.dp))

            Text(
                text = "Vanta Live",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Your stream. Your vision.",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.accent,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(maxHeight * 0.16f))

            Button(
                onClick = onSignIn,
                enabled = !initializing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.surface,
                    contentColor = colors.textPrimary,
                    disabledContainerColor = colors.surface,
                    disabledContentColor = colors.textTertiary,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
                if (initializing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.textPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Signing in…",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                } else {
                    Text(
                        text = "Login",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .alpha(if (initializing) 0.5f else 1f)
                    .size(56.dp)
                    .shadow(elevation = 3.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .clickable(
                        enabled = !initializing,
                        role = Role.Button,
                        onClick = onSignIn,
                    )
                    .semantics { contentDescription = "Sign in with Google" },
                contentAlignment = Alignment.Center,
            ) {
                GoogleGlyph(modifier = Modifier.size(22.dp))
            }

            if (error != null) {
                Spacer(Modifier.height(20.dp))
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.live,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onRetry) {
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                    )
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

/**
 * The four-colour Google "G" drawn as simple arcs plus the blue crossbar, so no
 * extra drawable or icon dependency is needed. Brand colours are intentional.
 */
@Composable
private fun GoogleGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val side = size.minDimension
        val strokeWidth = side * 0.20f
        val inset = strokeWidth / 2f
        val arcTopLeft = Offset(inset, inset)
        val arcSize = Size(side - strokeWidth, side - strokeWidth)

        fun arc(color: Color, startAngle: Float, sweepAngle: Float) {
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
            )
        }

        // Top red, right blue, bottom green, left yellow, in classic G order.
        arc(Color(0xFFEA4335), startAngle = 205f, sweepAngle = 100f)
        arc(Color(0xFF4285F4), startAngle = 345f, sweepAngle = 55f)
        arc(Color(0xFF34A853), startAngle = 55f, sweepAngle = 65f)
        arc(Color(0xFFFBBC05), startAngle = 140f, sweepAngle = 55f)

        drawRect(
            color = Color(0xFF4285F4),
            topLeft = Offset(side * 0.5f, side / 2f - strokeWidth / 2f),
            size = Size(side * 0.5f - inset, strokeWidth),
        )
    }
}
