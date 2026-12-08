package com.vanta.live.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

data class DeviceStats(
    val uiFps: Int,
    val freeStorageBytes: Long,
    val availableRamBytes: Long,
    val totalRamBytes: Long,
    val batteryPercent: Int,
    val batteryCharging: Boolean,
) {
    val usedRamPercent: Int
        get() = if (totalRamBytes <= 0L) 0 else {
            (((totalRamBytes - availableRamBytes) * 100L) / totalRamBytes).toInt().coerceIn(0, 100)
        }
}

/**
 * Real, lightweight device measurements for the performance HUD. UI FPS comes
 * from the composition frame clock, RAM from ActivityManager, storage from the
 * app volume, and battery from the sticky battery broadcast.
 */
@Composable
fun rememberDeviceStats(): DeviceStats {
    val context = LocalContext.current
    var uiFps by remember { mutableIntStateOf(0) }
    var freeStorage by remember { mutableLongStateOf(0L) }
    var availableRam by remember { mutableLongStateOf(0L) }
    var totalRam by remember { mutableLongStateOf(0L) }
    var batteryPercent by remember { mutableIntStateOf(-1) }
    var batteryCharging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        var frames = 0
        var windowStart = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                frames++
                val elapsed = now - windowStart
                if (elapsed >= 1_000_000_000L) {
                    uiFps = ((frames * 1_000_000_000L) / elapsed).toInt()
                    frames = 0
                    windowStart = now
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        while (true) {
            freeStorage = context.getExternalFilesDir(null)?.usableSpace
                ?: context.filesDir.usableSpace
            if (activityManager != null) {
                val info = ActivityManager.MemoryInfo()
                activityManager.getMemoryInfo(info)
                availableRam = info.availMem
                totalRam = info.totalMem
            }
            val battery = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
            if (battery != null) {
                val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) {
                    batteryPercent = (level * 100 / scale).coerceIn(0, 100)
                }
                val status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
            delay(15_000L)
        }
    }

    return DeviceStats(
        uiFps = uiFps,
        freeStorageBytes = freeStorage,
        availableRamBytes = availableRam,
        totalRamBytes = totalRam,
        batteryPercent = batteryPercent,
        batteryCharging = batteryCharging,
    )
}
