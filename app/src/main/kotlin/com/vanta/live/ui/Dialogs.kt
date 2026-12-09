package com.vanta.live.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vanta.live.ui.theme.VantaCyan
import com.vanta.live.ui.theme.VantaLive
import com.vanta.live.ui.theme.VantaMuted
import com.vanta.live.ui.theme.VantaText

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
        containerColor = com.vanta.live.ui.theme.VantaSurfaceElevated,
        title = { Text(text = title, color = VantaText) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (value.isNotBlank()) {
                        onConfirm(value.trim())
                    }
                },
            ) {
                Text(confirmLabel, color = VantaCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = VantaMuted) }
        },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = com.vanta.live.ui.theme.VantaSurfaceElevated,
        title = { Text(text = title, color = VantaText) },
        text = { Text(text = message, color = VantaMuted) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = VantaLive) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = VantaMuted) }
        },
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
        containerColor = com.vanta.live.ui.theme.VantaSurfaceElevated,
        title = { Text(text = title, color = VantaText) },
        text = { Text(text = message, color = VantaMuted) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it", color = VantaCyan) }
        },
    )
}
