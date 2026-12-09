package com.vanta.live.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vanta.live.ui.components.*
import com.vanta.live.ui.theme.*

@Composable
fun TextPromptDialog(
    title: String,
    initial: String,
    confirmLabel: String = "Save",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { VantaText(text = title, style = titleLarge, color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { VantaText(text = "Name", style = labelSmall, color = TextTertiary) },
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.textFieldColors(
                    containerColor = Surface,
                    unfocusedContainerColor = Surface,
                    focusedContainerColor = Surface,
                    cursorColor = PurpleElectric,
                    labelColor = TextTertiary,
                    placeholderColor = TextDisabled,
                    textColor = TextPrimary,
                    leadingIconColor = TextTertiary,
                    trailingIconColor = TextTertiary,
                    errorContainerColor = Live.copy(alpha = 0.1f),
                    errorLabelColor = Live,
                ),
            )
        },
        confirmButton = {
            VantaButton(
                text = confirmLabel,
                onClick = {
                    if (value.isNotBlank()) {
                        onConfirm(value.trim())
                    }
                },
                variant = ButtonVariant.Primary,
                size = ButtonSize.Small,
                enabled = value.isNotBlank(),
            )
        },
        dismissButton = {
            VantaButton(text = "Cancel", onClick = onDismiss, variant = ButtonVariant.Ghost, size = ButtonSize.Small)
        },
        shape = RoundedCornerShape(modal),
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { VantaText(text = title, style = titleLarge, color = TextPrimary) },
        text = { VantaText(text = message, style = bodyMedium, color = TextSecondary) },
        confirmButton = {
            VantaButton(
                text = confirmLabel,
                onClick = { onConfirm(); onDismiss() },
                variant = if (destructive) ButtonVariant.Destructive else ButtonVariant.Primary,
                size = ButtonSize.Small,
            )
        },
        dismissButton = {
            VantaButton(text = "Cancel", onClick = onDismiss, variant = ButtonVariant.Ghost, size = ButtonSize.Small)
        },
        shape = RoundedCornerShape(modal),
    )
}

@Composable
fun InfoDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        title = { VantaText(text = title, style = titleLarge, color = TextPrimary) },
        text = { VantaText(text = message, style = bodyMedium, color = TextSecondary) },
        confirmButton = {
            VantaButton(text = "Got it", onClick = onDismiss, variant = ButtonVariant.Secondary, size = ButtonSize.Small)
        },
        shape = RoundedCornerShape(modal),
    )
}