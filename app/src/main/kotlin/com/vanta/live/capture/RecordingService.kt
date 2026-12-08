package com.vanta.live.capture

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.vanta.live.MainActivity
import com.vanta.live.R
import com.vanta.live.VantaApplication
import com.vanta.live.data.RecordingEntry
import com.vanta.live.model.AudioSource
import com.vanta.live.model.RecordingSettings
import com.vanta.live.model.VideoPreset
import com.vanta.live.recording.AudioCaptureConfig
import com.vanta.live.recording.AudioLevelBus
import com.vanta.live.recording.EncoderCapabilities
import com.vanta.live.recording.RecordingConfig
import com.vanta.live.recording.RecordingPhase
import com.vanta.live.recording.RecordingState
import com.vanta.live.recording.RecordingStatusBus
import com.vanta.live.recording.ResolvedRecordingSpec
import com.vanta.live.recording.ScreenRecorderEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground media-projection recording service.
 *
 * The service is the only component allowed to own the MediaProjection token.
 * It creates the MediaStore entry, drives [ScreenRecorderEngine], publishes real
 * encoder statistics to [RecordingStatusBus], and finalises the gallery file.
 */
class RecordingService : Service() {

    private data class PendingOutput(
        val uri: Uri,
        val pfd: ParcelFileDescriptor,
        val displayName: String,
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val finishGuard = AtomicBoolean(false)
    private val startRequested = AtomicBoolean(false)

    private var engine: ScreenRecorderEngine? = null
    private var projection: MediaProjection? = null

    @Volatile private var pendingOutput: PendingOutput? = null
    private var resolvedSpec: ResolvedRecordingSpec? = null
    private var outputName: String? = null

    @Volatile private var currentAudioEnabled = false
    @Volatile private var lastNotice: String? = null

    private var tickerJob: Job? = null
    private var recordingStartElapsed = 0L
    private var pausedAccumulatedMs = 0L
    private var pauseStartedElapsed = 0L
    private var paused = false
    private var muted = false

    private val engineListener = object : ScreenRecorderEngine.Listener {
        override fun onStarted(width: Int, height: Int, frameRate: Int, audioEnabled: Boolean) {
            currentAudioEnabled = audioEnabled
            muted = false
            paused = false
            pausedAccumulatedMs = 0L
            pauseStartedElapsed = 0L
            recordingStartElapsed = SystemClock.elapsedRealtime()
            RecordingStatusBus.update {
                it.copy(
                    phase = RecordingPhase.RECORDING,
                    width = width,
                    height = height,
                    frameRate = frameRate,
                    audioEnabled = audioEnabled,
                    elapsedMs = 0L,
                    fps = 0,
                    bitrateKbps = 0,
                    sizeBytes = 0L,
                    muted = false,
                    notice = lastNotice ?: it.notice,
                    error = null,
                )
            }
            lastNotice = null
            startTicker()
            updateNotification()
        }

        override fun onStats(fps: Int, bitrateKbps: Int, sizeBytes: Long) {
            RecordingStatusBus.update {
                it.copy(fps = fps, bitrateKbps = bitrateKbps, sizeBytes = sizeBytes)
            }
        }

        override fun onCompleted(durationMs: Long) {
            serviceScope.launch { finishSuccess(durationMs) }
        }

        override fun onError(message: String, cause: Throwable?) {
            Log.e(TAG, "Recording engine error: $message", cause)
            serviceScope.launch { finishFailure(message) }
        }

        override fun onNotice(message: String) {
            lastNotice = message
            RecordingStatusBus.notice(message)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> stopRecording()
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_TOGGLE_MUTE -> toggleMute()
            else -> if (engine == null && !finishGuard.get()) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopTicker()
        serviceScope.cancel()
        AudioLevelBus.reset()
        if (!finishGuard.compareAndSet(false, true)) {
            runCatching { pendingOutput?.pfd?.close() }
            pendingOutput = null
            super.onDestroy()
            return
        }
        // The service was destroyed while a recording was still running. The
        // encoder threads can no longer be awaited safely, so drop the pending
        // MediaStore row rather than leaving a broken file in the gallery.
        val pending = pendingOutput
        pendingOutput = null
        runCatching { pending?.pfd?.close() }
        if (pending != null) {
            runCatching { contentResolver.delete(pending.uri, null, null) }
            RecordingStatusBus.error("Recording was interrupted before it could be saved.")
        }
        runCatching { engine?.stop() }
        runCatching { projection?.stop() }
        engine = null
        projection = null
        super.onDestroy()
    }

    // --------------------------------------------------------------- starting

    private fun handleStart(intent: Intent) {
        if (finishGuard.get() || engine != null) return
        // Two start intents can arrive before beginRecording() assigns the
        // engine. Reusing the same projection token fails on Android 14+, so
        // only the first start request is honoured.
        if (!startRequested.compareAndSet(false, true)) return

        val preset = runCatching {
            VideoPreset.valueOf(intent.getStringExtra(EXTRA_PRESET) ?: VideoPreset.P720_30.name)
        }.getOrDefault(VideoPreset.P720_30)
        val audioSource = runCatching {
            AudioSource.valueOf(intent.getStringExtra(EXTRA_AUDIO_SOURCE) ?: AudioSource.NONE.name)
        }.getOrDefault(AudioSource.NONE)
        val settings = RecordingSettings(
            preset = preset,
            videoBitrateKbps = intent.getIntExtra(EXTRA_VIDEO_BITRATE, 0),
            audioSource = audioSource,
            audioBitrateKbps = intent.getIntExtra(EXTRA_AUDIO_BITRATE, 128),
            micGain = intent.getFloatExtra(EXTRA_MIC_GAIN, 1f),
            lowPowerMode = intent.getBooleanExtra(EXTRA_LOW_POWER, false),
        )

        val initial = RecordingState(phase = RecordingPhase.PREPARING)
        RecordingStatusBus.set(initial)
        AudioLevelBus.reset()
        val micGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val includeMicrophone = settings.audioSource != AudioSource.NONE && micGranted
        if (!startForegroundCompat(buildNotification(initial), includeMicrophone)) {
            RecordingStatusBus.error("Android refused to start the recording service.")
            stopSelf()
            return
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val data = projectionData(intent)
        if (resultCode != Activity.RESULT_OK || data == null) {
            finishFailure("Screen capture permission was not granted.")
            return
        }

        serviceScope.launch { beginRecording(resultCode, data, settings) }
    }

    private fun beginRecording(resultCode: Int, data: Intent, settings: RecordingSettings) {
        if (finishGuard.get()) return
        try {
            val metrics = resources.displayMetrics
            val candidates = (listOf(settings.preset) + listOf(VideoPreset.P720_30, VideoPreset.P480_30))
                .distinct()
            var chosenPreset: VideoPreset? = null
            var chosenSpec: ResolvedRecordingSpec? = null
            for (preset in candidates) {
                val bitrateKbps = if (settings.videoBitrateKbps == 0) {
                    preset.defaultBitrateKbps
                } else {
                    settings.videoBitrateKbps
                }
                val spec = EncoderCapabilities.resolve(
                    screenWidth = metrics.widthPixels,
                    screenHeight = metrics.heightPixels,
                    requestedHeight = preset.height,
                    frameRate = preset.frameRate,
                    bitrateKbps = bitrateKbps,
                )
                if (spec != null) {
                    chosenPreset = preset
                    chosenSpec = spec
                    break
                }
            }
            val preset = chosenPreset
            val spec = chosenSpec
            if (preset == null || spec == null) {
                finishFailure("This device has no usable H.264 encoder for screen recording.")
                return
            }
            if (preset != settings.preset) {
                lastNotice = "${settings.preset.label} is unavailable. Recording at ${preset.label}."
            }
            resolvedSpec = spec

            val needsAudio = settings.audioSource != AudioSource.NONE
            val micGranted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            currentAudioEnabled = needsAudio && micGranted && EncoderCapabilities.hasAudioEncoder()
            if (needsAudio && !micGranted) {
                lastNotice = "Microphone permission is missing. Recording video only."
            }

            val pending = createPendingVideo()
            if (pending == null) {
                finishFailure("Could not create the MP4 file. Check free storage and try again.")
                return
            }
            pendingOutput = pending
            outputName = pending.displayName

            RecordingStatusBus.update {
                it.copy(
                    outputName = pending.displayName,
                    width = spec.width,
                    height = spec.height,
                    frameRate = spec.frameRate,
                    audioEnabled = currentAudioEnabled,
                    notice = lastNotice ?: it.notice,
                )
            }

            val manager = getSystemService(MediaProjectionManager::class.java)
            val mediaProjection = manager.getMediaProjection(resultCode, data)
            if (mediaProjection == null) {
                finishFailure("Android did not return a screen capture session.")
                return
            }
            projection = mediaProjection

            val config = RecordingConfig(
                width = spec.width,
                height = spec.height,
                frameRate = spec.frameRate,
                videoBitrateKbps = spec.bitrateKbps,
                densityDpi = metrics.densityDpi,
                lowPowerMode = settings.lowPowerMode,
                audio = AudioCaptureConfig(
                    enabled = currentAudioEnabled,
                    internalAudio = settings.audioSource == AudioSource.INTERNAL,
                    bitrateKbps = settings.audioBitrateKbps,
                    gain = settings.micGain,
                ),
            )
            // A stop intent may have finalised the session while the projection
            // token was being acquired. Do not start an engine against a file or
            // projection that has already been torn down.
            if (finishGuard.get()) {
                runCatching { mediaProjection.stop() }
                projection = null
                discardPending(pending)
                return
            }
            val recorder = ScreenRecorderEngine(
                context = this,
                projection = mediaProjection,
                config = config,
                fileDescriptor = pending.pfd.fileDescriptor,
                listener = engineListener,
            )
            engine = recorder
            recorder.start()
            if (finishGuard.get()) recorder.stop()
        } catch (t: Throwable) {
            Log.e(TAG, "Could not start recording", t)
            finishFailure("Could not start recording: ${t.message ?: "unknown error"}")
        }
    }

    @Suppress("DEPRECATION")
    private fun projectionData(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
        }

    private fun createPendingVideo(): PendingOutput? = runCatching {
        val displayName = "VANTA_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/VANTA Live",
            )
            put(MediaStore.Video.Media.IS_PENDING, 1)
            put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = contentResolver.insert(collection, values) ?: return null
        val pfd = contentResolver.openFileDescriptor(uri, "rw")
        if (pfd == null) {
            contentResolver.delete(uri, null, null)
            return null
        }
        PendingOutput(uri, pfd, displayName)
    }.getOrElse { error ->
        Log.e(TAG, "Could not create MediaStore entry", error)
        null
    }

    /** Drops a pending MP4 row that will never be handed to the encoder. */
    private fun discardPending(output: PendingOutput?) {
        if (output == null) return
        if (pendingOutput === output) pendingOutput = null
        runCatching { output.pfd.close() }
        runCatching { contentResolver.delete(output.uri, null, null) }
    }

    // ------------------------------------------------------------- controls

    private fun pauseRecording() {
        val state = RecordingStatusBus.state.value
        if (state.phase != RecordingPhase.RECORDING) return
        paused = true
        pauseStartedElapsed = SystemClock.elapsedRealtime()
        engine?.pause()
        RecordingStatusBus.update { it.copy(phase = RecordingPhase.PAUSED) }
        updateNotification()
    }

    private fun resumeRecording() {
        val state = RecordingStatusBus.state.value
        if (state.phase != RecordingPhase.PAUSED) return
        val now = SystemClock.elapsedRealtime()
        pausedAccumulatedMs += (now - pauseStartedElapsed).coerceAtLeast(0L)
        pauseStartedElapsed = 0L
        paused = false
        engine?.resume()
        RecordingStatusBus.update { it.copy(phase = RecordingPhase.RECORDING) }
        updateNotification()
    }

    private fun toggleMute() {
        if (!currentAudioEnabled) return
        muted = !muted
        engine?.setMuted(muted)
        RecordingStatusBus.update { it.copy(muted = muted) }
        updateNotification()
    }

    private fun stopRecording() {
        val phase = RecordingStatusBus.state.value.phase
        if (phase == RecordingPhase.STOPPING || phase == RecordingPhase.IDLE || phase == RecordingPhase.ERROR) {
            if (engine == null) stopSelf()
            return
        }
        if (phase == RecordingPhase.PREPARING) {
            finishFailure("Recording was cancelled before it started.")
            return
        }
        RecordingStatusBus.update { it.copy(phase = RecordingPhase.STOPPING) }
        updateNotification()
        engine?.stop()
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = serviceScope.launch {
            var ticks = 0
            while (isActive) {
                delay(1_000L)
                val phase = RecordingStatusBus.state.value.phase
                if (phase != RecordingPhase.RECORDING && phase != RecordingPhase.PAUSED) continue
                val now = SystemClock.elapsedRealtime()
                val currentPause = if (paused) (now - pauseStartedElapsed).coerceAtLeast(0L) else 0L
                val elapsed = (now - recordingStartElapsed - pausedAccumulatedMs - currentPause)
                    .coerceAtLeast(0L)
                RecordingStatusBus.update { it.copy(elapsedMs = elapsed) }
                ticks++
                if (ticks % 5 == 0) updateNotification()
                if (ticks % 10 == 0) {
                    val free = freeStorageBytes()
                    if (free in 1L..LOW_STORAGE_BYTES) {
                        lastNotice = "Storage is nearly full. Recording stopped."
                        RecordingStatusBus.notice("Storage is nearly full. Recording stopped.")
                        stopRecording()
                    }
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    // -------------------------------------------------------------- finishing

    private fun finishSuccess(durationMs: Long) {
        if (!finishGuard.compareAndSet(false, true)) return
        stopTicker()
        val pending = pendingOutput
        val spec = resolvedSpec
        val name = outputName ?: "Recording.mp4"
        val descriptorSize = runCatching { pending?.pfd?.statSize ?: -1L }.getOrDefault(-1L)
        runCatching { pending?.pfd?.close() }
        pendingOutput = null

        val uri = pending?.uri
        if (uri != null) {
            val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            runCatching { contentResolver.update(uri, values, null, null) }
            val size = if (descriptorSize > 0L) descriptorSize else querySize(uri)
            val entry = RecordingEntry(
                id = uri.toString(),
                uri = uri.toString(),
                displayName = name,
                durationMs = durationMs,
                sizeBytes = size,
                createdAtMs = System.currentTimeMillis(),
                width = spec?.width ?: 0,
                height = spec?.height ?: 0,
                frameRate = spec?.frameRate ?: 0,
                audioEnabled = currentAudioEnabled,
            )
            runCatching {
                (application as VantaApplication).container.recordingsRepository.add(entry)
            }.onFailure { Log.w(TAG, "Could not index recording", it) }
        }

        RecordingStatusBus.set(
            RecordingState(
                phase = RecordingPhase.IDLE,
                outputName = name,
                savedUri = uri?.toString(),
                notice = "Saved to Movies/VANTA Live",
                audioEnabled = currentAudioEnabled,
                width = spec?.width ?: 0,
                height = spec?.height ?: 0,
                frameRate = spec?.frameRate ?: 0,
            ),
        )
        showFinishedNotification(saved = true, message = name)
        cleanupAfterFinish()
    }

    private fun finishFailure(message: String) {
        if (!finishGuard.compareAndSet(false, true)) return
        stopTicker()
        val pending = pendingOutput
        runCatching { pending?.pfd?.close() }
        pending?.uri?.let { uri ->
            runCatching { contentResolver.delete(uri, null, null) }
        }
        pendingOutput = null
        RecordingStatusBus.set(
            RecordingState(
                phase = RecordingPhase.ERROR,
                error = message,
                outputName = outputName,
            ),
        )
        showFinishedNotification(saved = false, message = message)
        cleanupAfterFinish()
    }

    private fun cleanupAfterFinish() {
        AudioLevelBus.reset()
        runCatching { engine?.stop() }
        engine = null
        val activeProjection = projection
        projection = null
        runCatching { activeProjection?.stop() }
        runCatching { pendingOutput?.pfd?.close() }
        pendingOutput = null
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        }
        stopSelf()
    }

    private fun querySize(uri: Uri): Long = runCatching {
        contentResolver.query(
            uri,
            arrayOf(MediaStore.Video.Media.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        } ?: 0L
    }.getOrDefault(0L)

    private fun freeStorageBytes(): Long =
        getExternalFilesDir(null)?.usableSpace ?: filesDir.usableSpace

    // ----------------------------------------------------------- notification

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_recording),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_recording_description)
            setShowBadge(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun startForegroundCompat(
        notification: Notification,
        includeMicrophone: Boolean,
    ): Boolean = runCatching {
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (includeMicrophone && Build.VERSION.SDK_INT >= 30) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            types,
        )
    }.onFailure { Log.e(TAG, "startForeground failed", it) }.isSuccess

    private fun buildNotification(state: RecordingState): Notification {
        val content = when (state.phase) {
            RecordingPhase.PREPARING -> getString(R.string.notification_preparing)
            RecordingPhase.RECORDING ->
                "${getString(R.string.notification_recording)} • ${formatElapsed(state.elapsedMs)} • ${state.width}×${state.height}"
            RecordingPhase.PAUSED ->
                "${getString(R.string.notification_paused)} • ${formatElapsed(state.elapsedMs)}"
            RecordingPhase.STOPPING -> getString(R.string.notification_saving)
            else -> getString(R.string.notification_recording)
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vanta)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setOngoing(state.phase != RecordingPhase.IDLE && state.phase != RecordingPhase.ERROR)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (state.phase == RecordingPhase.RECORDING || state.phase == RecordingPhase.PAUSED) {
            if (state.phase == RecordingPhase.RECORDING) {
                builder.addAction(
                    R.drawable.ic_action_pause,
                    getString(R.string.notification_pause),
                    servicePendingIntent(ACTION_PAUSE, REQUEST_PAUSE),
                )
            } else {
                builder.addAction(
                    R.drawable.ic_action_resume,
                    getString(R.string.notification_resume),
                    servicePendingIntent(ACTION_RESUME, REQUEST_RESUME),
                )
            }
            if (currentAudioEnabled) {
                builder.addAction(
                    if (state.muted) R.drawable.ic_action_mic_off else R.drawable.ic_action_mic,
                    getString(
                        if (state.muted) R.string.notification_unmute else R.string.notification_mute,
                    ),
                    servicePendingIntent(ACTION_TOGGLE_MUTE, REQUEST_MUTE),
                )
            }
            builder.addAction(
                R.drawable.ic_action_stop,
                getString(R.string.notification_stop),
                servicePendingIntent(ACTION_STOP, REQUEST_STOP),
            )
        }
        return builder.build()
    }

    private fun updateNotification() {
        val state = RecordingStatusBus.state.value
        if (!state.isRunningOrBusy) return
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification(state))
        }
    }

    private fun showFinishedNotification(saved: Boolean, message: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vanta)
            .setContentTitle(
                getString(
                    if (saved) R.string.notification_saved else R.string.notification_failed,
                ),
            )
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setOngoing(false)
            .setAutoCancel(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent())
            .build()
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, RecordingService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun formatElapsed(milliseconds: Long): String {
        val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    companion object {
        private const val TAG = "VantaRecordingService"
        private const val CHANNEL_ID = "vanta_recording"
        private const val NOTIFICATION_ID = 4101

        const val ACTION_START = "com.vanta.live.action.START_RECORDING"
        const val ACTION_STOP = "com.vanta.live.action.STOP_RECORDING"
        const val ACTION_PAUSE = "com.vanta.live.action.PAUSE_RECORDING"
        const val ACTION_RESUME = "com.vanta.live.action.RESUME_RECORDING"
        const val ACTION_TOGGLE_MUTE = "com.vanta.live.action.TOGGLE_MUTE"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_PROJECTION_DATA = "extra_projection_data"
        private const val EXTRA_PRESET = "extra_preset"
        private const val EXTRA_VIDEO_BITRATE = "extra_video_bitrate"
        private const val EXTRA_AUDIO_SOURCE = "extra_audio_source"
        private const val EXTRA_AUDIO_BITRATE = "extra_audio_bitrate"
        private const val EXTRA_MIC_GAIN = "extra_mic_gain"
        private const val EXTRA_LOW_POWER = "extra_low_power"

        private const val REQUEST_OPEN_APP = 100
        private const val REQUEST_PAUSE = 101
        private const val REQUEST_RESUME = 102
        private const val REQUEST_STOP = 103
        private const val REQUEST_MUTE = 104

        private const val LOW_STORAGE_BYTES = 100L * 1024L * 1024L

        fun buildStartIntent(
            context: Context,
            resultCode: Int,
            data: Intent,
            settings: RecordingSettings,
            preset: VideoPreset,
        ): Intent = Intent(context, RecordingService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_RESULT_CODE, resultCode)
            putExtra(EXTRA_PROJECTION_DATA, data)
            putExtra(EXTRA_PRESET, preset.name)
            putExtra(EXTRA_VIDEO_BITRATE, settings.videoBitrateKbps)
            putExtra(EXTRA_AUDIO_SOURCE, settings.audioSource.name)
            putExtra(EXTRA_AUDIO_BITRATE, settings.audioBitrateKbps)
            putExtra(EXTRA_MIC_GAIN, settings.micGain)
            putExtra(EXTRA_LOW_POWER, settings.lowPowerMode)
        }

        fun controlIntent(context: Context, action: String): Intent =
            Intent(context, RecordingService::class.java).setAction(action)
    }
}
