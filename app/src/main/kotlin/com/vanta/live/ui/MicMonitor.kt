package com.vanta.live.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.vanta.live.recording.AudioLevelBus
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Drives the mixer level meter while idle. During recording the recorder itself
 * publishes measured PCM levels, so this monitor is disabled.
 */
@Composable
fun IdleMicLevelEffect(enabled: Boolean) {
    val context = LocalContext.current

    LaunchedEffect(enabled) {
        if (!enabled) {
            AudioLevelBus.reset()
            return@LaunchedEffect
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return@LaunchedEffect

        val sampleRate = 16_000
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) return@LaunchedEffect
        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer * 2,
            )
        }.getOrNull() ?: return@LaunchedEffect
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return@LaunchedEffect
        }

        val buffer = ShortArray(1024)
        try {
            record.startRecording()
            while (isActive) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    var sum = 0.0
                    for (index in 0 until read) {
                        val sample = buffer[index].toDouble()
                        sum += sample * sample
                    }
                    val rms = sqrt(sum / read) / 32768.0
                    val db = 20.0 * log10(rms.coerceAtLeast(1e-5))
                    AudioLevelBus.publish(((db + 60.0) / 60.0).toFloat().coerceIn(0f, 1f))
                } else {
                    delay(40L)
                }
            }
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
            AudioLevelBus.reset()
        }
    }

    DisposableEffect(Unit) {
        onDispose { AudioLevelBus.reset() }
    }
}
