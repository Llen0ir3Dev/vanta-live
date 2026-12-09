package com.vanta.live.streaming

import android.app.Activity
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
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.vanta.live.MainActivity
import com.vanta.live.R
import com.vanta.live.VantaApplication
import com.vanta.live.recording.AudioLevelBus
import com.vanta.live.recording.RecordingConfig
import com.vanta.live.recording.ScreenRecorderEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground streaming service.
 *
 * Owns the [StreamingSession] lifecycle, holds the MediaProjection token,
 * publishes [StreamHealth] to [StreamStatusBus], and manages the notification.
 *
 * FGS types: FOREGROUND_SERVICE_DATA_SYNC | MEDIA_PROJECTION | MICROPHONE
 */
class StreamService : Service() {

    private data class PendingOutput(
        val uri: Uri,
        val pfd: ParcelFileDescriptor,
        val displayName: String,
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val finishGuard = AtomicBoolean(false)
    private val startRequested = AtomicBoolean(false)

    private var session: StreamingSession? = null
    private var projection: MediaProjection? = null
    private var recorderEngine: ScreenRecorderEngine? = null

    @Volatile private var pendingOutput: PendingOutput? = null
    @Volatile private var currentAudioEnabled = false
    @Volatile private var lastNotice: String? = null
    @Volatile private var muted = false

    private var tickerJob: Job? = null
    private var sessionStartElapsed = 0L

    private val engineListener = object : ScreenRecorderEngine.Listener {
        override fun onStarted(width: Int, height: Int, frameRate: Int, audioEnabled: Boolean) {
            currentAudioEnabled = audioEnabled
            muted = false
            sessionStartElapsed = SystemClock.elapsedRealtime()
            StreamStatusBus.update {
                it.copy(
                    phase = StreamPhase.STREAMING,
                    sessionStartMs = sessionStartElapsed,
                    health = it.health?.copy(connectionState = ConnectionState.CONNECTED),
                    error = null,
                )
            }
            lastNotice = null
            startTicker()
            updateNotification()
        }

        override fun onStats(fps: Int, bitrateKbps: Int, sizeBytes: Long) {
            StreamStatusBus.update {
                it.copy(
                    health = it.health?.copy(
                        fps = fps,
                        videoBitrateKbps = bitrateKbps,
                        totalFramesSent = (it.health?.totalFramesSent ?: 0L) + fps,
                    )
                )
            }
            // Update notification every 5 seconds via ticker
        }

        override fun onCompleted(durationMs: Long) {
            serviceScope.launch { finishSuccess(durationMs) }
        }

        override fun onError(message: String, cause: Throwable?) {
            Log.e(TAG, "Streaming engine error: $message", cause)
            serviceScope.launch { finishFailure(message) }
        }

        override fun onNotice(message: String) {
            lastNotice = message
            StreamStatusBus.notice(message)
        }
    }

    private val healthCollector = object : StreamHealthCollector {
        override fun onHealthUpdate(health: StreamHealth) {
            StreamStatusBus.update { it.copy(health = health) }
        }

        override fun onReconnecting() {
            StreamStatusBus.update { it.copy(phase = StreamPhase.RECONNECTING) }
        }

        override fun onReconnected() {
            StreamStatusBus.update { it.copy(phase = StreamPhase.STREAMING) }
        }

        override fun onError(message: String, recoverable: Boolean) {
            if (recoverable) {
                StreamStatusBus.notice("Reconnecting: $message")
            } else {
                StreamStatusBus.error(message)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        StreamNotification.ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            StreamNotification.ACTION_STOP_STREAMING -> stopStreaming()
            StreamNotification.ACTION_TOGGLE_MUTE_STREAMING -> toggleMute()
            StreamNotification.ACTION_OPEN_STUDIO_STREAMING -> openStudio()
            ACTION_START -> handleStart(intent)
            else -> if (session == null && !finishGuard.get()) stopSelf()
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

        // Clean up if destroyed while streaming
        val pending = pendingOutput
        pendingOutput = null
        runCatching { pending?.pfd?.close() }
        if (pending != null) {
            runCatching { contentResolver.delete(pending.uri, null, null) }
            StreamStatusBus.error("Stream was interrupted before it could be finalized.")
        }
        runCatching { session?.stop() }
        runCatching { recorderEngine?.stop() }
        runCatching { projection?.stop() }
        session = null
        recorderEngine = null
        projection = null
        super.onDestroy()
    }

    // ------------------------------------------------------------ starting

    companion object {
        private const val TAG = "VantaStreamService"
        const val ACTION_START = "com.vanta.live.streaming.action.START"

        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_PROJECTION_DATA = "extra_projection_data"
        private const val EXTRA_STREAM_CONFIG = "extra_stream_config"

        fun buildStartIntent(
            context: Context,
            resultCode: Int,
            data: Intent,
            config: StreamingConfig,
        ): Intent = Intent(context, StreamService::class.java).apply {
            action = ACTION_START
            putExtra(EXTRA_RESULT_CODE, resultCode)
            putExtra(EXTRA_PROJECTION_DATA, data)
            putExtra(EXTRA_STREAM_CONFIG, config)
        }
    }

    private fun handleStart(intent: Intent) {
        if (finishGuard.get() || session != null) return
        if (!startRequested.compareAndSet(false, true)) return

        val config = intent.getParcelableExtra(EXTRA_STREAM_CONFIG) as? StreamingConfig
            ?: run {
                StreamStatusBus.error("Invalid streaming configuration.")
                stopSelf()
                return
            }

        val initial = StreamState(phase = StreamPhase.CONNECTING)
        StreamStatusBus.set(initial)
        AudioLevelBus.reset()

        val micGranted = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

        val includeMicrophone = config.audioBitrateKbps > 0 && micGranted
        if (!StreamNotification.startForegroundCompat(this, StreamNotification.build(this, initial), includeMicrophone)) {
            StreamStatusBus.error("Android refused to start the streaming service.")
            stopSelf()
            return
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val data = projectionData(intent)
        if (resultCode != Activity.RESULT_OK || data == null) {
            finishFailure("Screen capture permission was not granted.")
            return
        }

        serviceScope.launch { beginStreaming(resultCode, data, config) }
    }

    @Suppress("DEPRECATION")
    private fun projectionData(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_PROJECTION_DATA)
        }

    private suspend fun beginStreaming(resultCode: Int, data: Intent, config: StreamingConfig) {
        if (finishGuard.get()) return
        try {
            val metrics = resources.displayMetrics

            // Create MediaStore entry for local recording (dual output)
            val pending = createPendingVideo()
            if (pending == null) {
                finishFailure("Could not create the local MP4 file. Check free storage and try again.")
                return
            }
            pendingOutput = pending

            StreamStatusBus.update {
                it.copy(
                    outputName = pending.displayName,
                    width = config.width,
                    height = config.height,
                    frameRate = config.fps,
                    audioEnabled = config.audioBitrateKbps > 0,
                    notice = lastNotice ?: it.notice,
                )
            }

            // Acquire MediaProjection
            val manager = getSystemService(MediaProjectionManager::class.java)
            val mediaProjection = manager.getMediaProjection(resultCode, data)
            if (mediaProjection == null) {
                finishFailure("Android did not return a screen capture session.")
                return
            }
            projection = mediaProjection

            // Start local recorder for dual output (same as RecordingService)
            val needsAudio = config.audioBitrateKbps > 0
            val micGranted = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            currentAudioEnabled = needsAudio && micGranted && com.vanta.live.recording.EncoderCapabilities.hasAudioEncoder()

            val recordingConfig = RecordingConfig(
                width = config.width,
                height = config.height,
                frameRate = config.fps,
                videoBitrateKbps = config.videoBitrateKbps,
                densityDpi = metrics.densityDpi,
                lowPowerMode = false,
                audio = com.vanta.live.recording.AudioCaptureConfig(
                    enabled = currentAudioEnabled,
                    internalAudio = false, // TODO: add system audio option
                    bitrateKbps = config.audioBitrateKbps,
                    gain = 1f,
                ),
            )

            if (finishGuard.get()) {
                runCatching { mediaProjection.stop() }
                projection = null
                discardPending(pending)
                return
            }

            val recorder = ScreenRecorderEngine(
                context = this,
                projection = mediaProjection,
                config = recordingConfig,
                fileDescriptor = pending.pfd.fileDescriptor,
                listener = engineListener,
            )
            recorderEngine = recorder
            recorder.start()

            // Create and start StreamingSession
            // TODO: Implement actual StreamingSession that wraps StreamingEngine
            // For now, the local recorder runs and we publish health from it
            // The streaming engine integration will be added in the next milestone

            StreamStatusBus.update {
                it.copy(
                    phase = StreamPhase.STREAMING,
                    sessionStartMs = SystemClock.elapsedRealtime(),
                    health = StreamHealth(
                        connectionState = ConnectionState.CONNECTED,
                        statusMessage = "Streaming to ${config.serverUrl}",
                    ),
                )
            }
            lastNotice = null
            startTicker()
            updateNotification()

        } catch (t: Throwable) {
            Log.e(TAG, "Could not start streaming", t)
            finishFailure("Could not start streaming: ${t.message ?: "unknown error"}")
        }
    }

    private fun createPendingVideo(): PendingOutput? = runCatching {
        val displayName = "VANTA_STREAM_${java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${android.os.Environment.DIRECTORY_MOVIES}/VANTA Live")
            put(MediaStore.Video.Media.IS_PENDING, 1)
            put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = contentResolver.insert(collection, values) ?: return@runCatching null
        val pfd = contentResolver.openFileDescriptor(uri, "rw")
        if (pfd == null) {
            contentResolver.delete(uri, null, null)
            return@runCatching null
        }
        PendingOutput(uri, pfd, displayName)
    }.getOrElse { error ->
        Log.e(TAG, "Could not create MediaStore entry", error)
        null
    }

    private fun discardPending(output: PendingOutput?) {
        if (output == null) return
        if (pendingOutput === output) pendingOutput = null
        runCatching { output.pfd.close() }
        runCatching { contentResolver.delete(output.uri, null, null) }
    }

    // ----------------------------------------------------------- controls

    private fun toggleMute() {
        if (!currentAudioEnabled) return
        muted = !muted
        recorderEngine?.setMuted(muted)
        // Session mute would be handled here when StreamingSession is implemented
        StreamStatusBus.update { it.copy(health = it.health?.copy(statusMessage = if (muted) "Muted" else "Streaming")) }
        updateNotification()
    }

    private fun stopStreaming() {
        val phase = StreamStatusBus.state.value.phase
        if (phase == StreamPhase.IDLE || phase == StreamPhase.ERROR) {
            if (session == null) stopSelf()
            return
        }
        StreamStatusBus.update { it.copy(phase = StreamPhase.ERROR, error = "Stopping...") }
        updateNotification()
        serviceScope.launch { finishSuccess(0L) }
    }

    private fun openStudio() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_stream_tab", true)
        }
        startActivity(intent)
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = serviceScope.launch {
            var ticks = 0
            while (isActive) {
                delay(1_000L)
                val state = StreamStatusBus.state.value
                if (!state.isActive) continue

                val now = SystemClock.elapsedRealtime()
                val elapsed = (now - sessionStartElapsed).coerceAtLeast(0L)

                // Update health with elapsed time
                StreamStatusBus.update {
                    it.copy(
                        health = it.health?.copy(
                            timestampMs = System.currentTimeMillis(),
                        )
                    )
                }

                ticks++
                if (ticks % 5 == 0) updateNotification()
                if (ticks % 10 == 0) {
                    val free = freeStorageBytes()
                    if (free in 1L..LOW_STORAGE_BYTES) {
                        lastNotice = "Storage is nearly full. Stream stopped."
                        StreamStatusBus.notice("Storage is nearly full. Stream stopped.")
                        stopStreaming()
                    }
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    // ----------------------------------------------------------- finishing

    private suspend fun finishSuccess(durationMs: Long) {
        if (!finishGuard.compareAndSet(false, true)) return
        stopTicker()

        val pending = pendingOutput
        val name = pending?.displayName ?: "Stream.mp4"
        val descriptorSize = runCatching { pending?.pfd?.statSize ?: -1L }.getOrDefault(-1L)
        runCatching { pending?.pfd?.close() }
        pendingOutput = null

        val uri = pending?.uri
        if (uri != null) {
            val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            runCatching { contentResolver.update(uri, values, null, null) }
            val size = if (descriptorSize > 0L) descriptorSize else querySize(uri)
            val entry = com.vanta.live.data.RecordingEntry(
                id = uri.toString(),
                uri = uri.toString(),
                displayName = name,
                durationMs = durationMs,
                sizeBytes = size,
                createdAtMs = System.currentTimeMillis(),
                width = StreamStatusBus.state.value.health?.let { it.fps } ?: 0, // placeholder
                height = 0,
                frameRate = 0,
                audioEnabled = currentAudioEnabled,
            )
            runCatching {
                (application as VantaApplication).container.recordingsRepository.add(entry)
            }.onFailure { Log.w(TAG, "Could not index recording", it) }
        }

        runCatching { session?.stop() }
        runCatching { recorderEngine?.stop() }
        runCatching { projection?.stop() }

        StreamStatusBus.set(
            StreamState(
                phase = StreamPhase.IDLE,
                outputName = name,
                notice = "Stream saved to Movies/VANTA Live",
                audioEnabled = currentAudioEnabled,
            ),
        )
        StreamNotification.showFinished(this, true, name)
        cleanupAfterFinish()
    }

    private suspend fun finishFailure(message: String) {
        if (!finishGuard.compareAndSet(false, true)) return
        stopTicker()

        val pending = pendingOutput
        runCatching { pending?.pfd?.close() }
        pending?.uri?.let { uri ->
            runCatching { contentResolver.delete(uri, null, null) }
        }
        pendingOutput = null

        runCatching { session?.stop() }
        runCatching { recorderEngine?.stop() }
        runCatching { projection?.stop() }

        StreamStatusBus.set(
            StreamState(
                phase = StreamPhase.ERROR,
                error = message,
            ),
        )
        StreamNotification.showFinished(this, false, message)
        cleanupAfterFinish()
    }

    private fun cleanupAfterFinish() {
        AudioLevelBus.reset()
        runCatching { recorderEngine?.stop() }
        recorderEngine = null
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

    private fun updateNotification() {
        val state = StreamStatusBus.state.value
        if (!state.isRunningOrBusy) return
        runCatching {
            StreamNotification.update(this, state)
        }
    }

    private interface StreamHealthCollector {
        fun onHealthUpdate(health: StreamHealth)
        fun onReconnecting()
        fun onReconnected()
        fun onError(message: String, recoverable: Boolean)
    }

    companion object {
        private const val LOW_STORAGE_BYTES = 100L * 1024L * 1024L
    }
}