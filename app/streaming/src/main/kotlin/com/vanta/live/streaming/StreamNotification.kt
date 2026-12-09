package com.vanta.live.streaming

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.vanta.live.MainActivity
import com.vanta.live.R

/**
 * Builds and manages the foreground service notification for streaming.
 *
 * Shows live bitrate, FPS, dropped frames, RTT with actions: Stop, Toggle Mute, Open Studio.
 */
object StreamNotification {

    private const val CHANNEL_ID = "vanta_streaming"
    private const val NOTIFICATION_ID = 4102

    private const val ACTION_STOP = "com.vanta.live.streaming.action.STOP"
    private const val ACTION_TOGGLE_MUTE = "com.vanta.live.streaming.action.TOGGLE_MUTE"
    private const val ACTION_OPEN_STUDIO = "com.vanta.live.streaming.action.OPEN_STUDIO"

    private const val REQUEST_STOP = 200
    private const val REQUEST_MUTE = 201
    private const val REQUEST_OPEN = 202

    /**
     * Ensures the notification channel exists. Call from Service.onCreate().
     */
    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_streaming),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_streaming_description)
            setShowBadge(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Starts the service as a foreground service with the given notification.
     * Returns true on success.
     */
    fun startForegroundCompat(
        service: android.app.Service,
        notification: Notification,
        includeMicrophone: Boolean,
        includeMediaProjection: Boolean = true,
    ): Boolean {
        return try {
            var types = 0
            if (includeMediaProjection) {
                types = types or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            if (includeMicrophone && Build.VERSION.SDK_INT >= 30) {
                types = types or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (Build.VERSION.SDK_INT >= 34) {
                types = types or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            }
            ServiceCompat.startForeground(service, NOTIFICATION_ID, notification, types)
            true
        } catch (e: Exception) {
            android.util.Log.e("StreamNotification", "startForeground failed", e)
            false
        }
    }

    /**
     * Builds the streaming notification from current state.
     */
    fun build(context: Context, state: StreamState): Notification {
        val health = state.health
        val phase = state.phase

        val contentText = when (phase) {
            StreamPhase.IDLE -> context.getString(R.string.notification_stream_idle)
            StreamPhase.CONNECTING -> context.getString(R.string.notification_stream_connecting)
            StreamPhase.STREAMING -> buildStreamingContent(context, health)
            StreamPhase.RECONNECTING -> context.getString(R.string.notification_stream_reconnecting)
            StreamPhase.ERROR -> context.getString(R.string.notification_stream_error, state.error ?: "")
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vanta)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(state.isRunningOrBusy)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent(context))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        // Actions for active streaming states
        if (state.isActive) {
            // Stop action
            builder.addAction(
                R.drawable.ic_action_stop,
                context.getString(R.string.notification_stop),
                servicePendingIntent(context, ACTION_STOP, REQUEST_STOP),
            )

            // Toggle Mute action (if audio is enabled)
            if (health != null) {
                val isMuted = (health.statusMessage.contains("muted", ignoreCase = true))
                builder.addAction(
                    if (isMuted) R.drawable.ic_action_mic_off else R.drawable.ic_action_mic,
                    context.getString(if (isMuted) R.string.notification_unmute else R.string.notification_mute),
                    servicePendingIntent(context, ACTION_TOGGLE_MUTE, REQUEST_MUTE),
                )
            }

            // Open Studio action
            builder.addAction(
                R.drawable.ic_action_open,
                context.getString(R.string.notification_open_studio),
                servicePendingIntent(context, ACTION_OPEN_STUDIO, REQUEST_OPEN),
            )
        }

        return builder.build()
    }

    private fun buildStreamingContent(context: Context, health: StreamHealth?): String {
        return health?.let { h ->
            val bitrateStr = if (h.videoBitrateKbps > 0) "${h.videoBitrateKbps} kbps" else "—"
            val fpsStr = if (h.fps > 0) "${h.fps} fps" else "—"
            val droppedStr = if (h.droppedFrames > 0) " • ${h.droppedFrames} dropped" else ""
            val rttStr = if (h.rttMs > 0) " • ${h.rttMs}ms RTT" else ""
            context.getString(
                R.string.notification_stream_live,
                bitrateStr,
                fpsStr,
                droppedStr,
                rttStr,
            )
        } ?: context.getString(R.string.notification_stream_starting)
    }

    /**
     * Updates the existing notification with new state.
     */
    fun update(context: Context, state: StreamState) {
        if (!state.isRunningOrBusy) return
        try {
            val manager = NotificationCompat.from(context)
            manager.notify(NOTIFICATION_ID, build(context, state))
        } catch (e: Exception) {
            android.util.Log.w("StreamNotification", "update notification failed", e)
        }
    }

    /**
     * Shows a one-shot completion/error notification and stops the foreground service.
     */
    fun showFinished(context: Context, saved: Boolean, message: String) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vanta)
            .setContentTitle(
                context.getString(if (saved) R.string.notification_stream_saved else R.string.notification_stream_failed),
            )
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setOngoing(false)
            .setAutoCancel(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        try {
            NotificationCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            android.util.Log.w("StreamNotification", "showFinished failed", e)
        }
    }

    private fun servicePendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, StreamService::class.java).setAction(action)
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Action constants for the service to handle. */
    const val ACTION_STOP_STREAMING = ACTION_STOP
    const val ACTION_TOGGLE_MUTE_STREAMING = ACTION_TOGGLE_MUTE
    const val ACTION_OPEN_STUDIO_STREAMING = ACTION_OPEN_STUDIO
}