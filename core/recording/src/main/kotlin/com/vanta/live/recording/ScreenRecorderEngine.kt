package com.vanta.live.recording

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.core.content.ContextCompat
import com.vanta.live.audiofx.AudioProcessor
import java.io.FileDescriptor
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Native screen recorder.
 *
 * MediaProjection -> VirtualDisplay -> MediaCodec(H.264 surface input) -> MP4,
 * with an optional AAC microphone or playback-capture track. Everything runs on
 * two worker threads so a slow encoder never blocks the UI.
 *
 * This class deliberately has no Compose or repository dependencies.
 */
class ScreenRecorderEngine(
    private val context: Context,
    private val projection: MediaProjection,
    private val config: RecordingConfig,
    fileDescriptor: FileDescriptor,
    private val listener: Listener?,
) {

    interface Listener {
        fun onStarted(width: Int, height: Int, frameRate: Int, audioEnabled: Boolean)
        fun onStats(fps: Int, bitrateKbps: Int, sizeBytes: Long)
        fun onCompleted(durationMs: Long)
        fun onError(message: String, cause: Throwable?)
        fun onNotice(message: String)
    }

    private val muxer = MuxerController(fileDescriptor)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val finalizeGuard = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)
    private val statsLock = Any()
    private val completionLock = Any()

    @Volatile private var paused = false
    @Volatile private var muted = false
    @Volatile private var audioPipelineStarted = false
    @Volatile private var started = false

    private var videoCodec: MediaCodec? = null
    private var audioCodec: MediaCodec? = null
    private var audioRecord: AudioRecord? = null
    private var videoSurface: Surface? = null
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null
    private var videoThread: Thread? = null
    private var audioThread: Thread? = null
    private var statsThread: Thread? = null

    private var startedAtElapsedMs = 0L
    @Volatile private var pausedTotalUs = 0L
    @Volatile private var pauseStartedUs = 0L
    private var videoFirstPtsUs = -1L
    private var audioSamples = 0L
    private var audioBufferBytes = 16_384

    /** Optional real-time audio processor (noise gate, compressor, EQ, etc.). */
    private var audioProcessor: AudioProcessor? = config.audio.audioProcessor
    /** Temporary buffer for in-place audio processing (16-bit PCM). */
    private var audioProcessBuffer: ShortArray = ShortArray(0)

    private var totalBytes = 0L
    private var framesWindow = 0
    private var bytesWindow = 0L
    private var statsWindowStartMs = 0L
    private var levelTick = 0

    private var videoDone = false
    private var audioDone = false
    @Volatile private var failureMessage: String? = null
    @Volatile private var failureCause: Throwable? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            if (stopping.get()) return
            listener?.onNotice("Screen capture was stopped by Android. Saving the recording.")
            stop()
        }
    }

    fun start() {
        if (startedAtElapsedMs != 0L) return
        startedAtElapsedMs = SystemClock.elapsedRealtime()
        statsWindowStartMs = startedAtElapsedMs
        muxer.setAudioExpected(config.audio.enabled)

        try {
            if (config.audio.enabled) {
                audioPipelineStarted = prepareAudio()
            }
            if (!audioPipelineStarted) {
                muxer.setAudioExpected(false)
                AudioLevelBus.reset()
                if (config.audio.enabled) {
                    listener?.onNotice("Audio capture is unavailable. Recording video only.")
                }
            }

            prepareVideo()
            projection.registerCallback(projectionCallback, mainHandler)
            startWorkers()
            createVirtualDisplay()
            started = true
            listener?.onStarted(
                width = config.width,
                height = config.height,
                frameRate = config.frameRate,
                audioEnabled = audioPipelineStarted,
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Unable to start the recording engine", t)
            failureMessage = "Could not start the screen encoder"
            failureCause = t
            abortStart()
        }
    }

    fun pause() {
        if (stopping.get() || paused || !started) return
        paused = true
        pauseStartedUs = SystemClock.elapsedRealtime() * 1000L
        runCatching { virtualDisplay?.setSurface(null) }
    }

    fun resume() {
        if (!paused || stopping.get()) return
        paused = false
        val nowUs = SystemClock.elapsedRealtime() * 1000L
        if (pauseStartedUs > 0L) pausedTotalUs += (nowUs - pauseStartedUs).coerceAtLeast(0L)
        pauseStartedUs = 0L
        runCatching { virtualDisplay?.setSurface(videoSurface) }
        runCatching {
            videoCodec?.setParameters(
                Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) },
            )
        }
    }

    fun setMuted(muted: Boolean) {
        this.muted = muted
    }

    fun stop() {
        if (!stopping.compareAndSet(false, true)) return
        runCatching { virtualDisplay?.setSurface(null) }
        runCatching { virtualDisplay?.release() }
        runCatching { audioRecord?.stop() }
        runCatching { videoCodec?.signalEndOfInputStream() }
        runCatching { projection.stop() }
        startStopWatchdog()
    }

    // ---------------------------------------------------------------- setup

    private fun prepareAudio(): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        var record: AudioRecord? = null
        var codec: MediaCodec? = null
        return try {
            val sampleRate = config.audio.sampleRate
            val format = MediaFormat.createAudioFormat(
                EncoderCapabilities.AUDIO_MIME,
                sampleRate,
                CHANNEL_COUNT,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, config.audio.bitrateKbps * 1000)
                setInteger(MediaFormat.KEY_CHANNEL_COUNT, CHANNEL_COUNT)
                setInteger(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 32 * 1024)
            }
            codec = MediaCodec.createEncoderByType(EncoderCapabilities.AUDIO_MIME).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer <= 0) {
                // Do not leak the already-started encoder when the device reports
                // an unusable AudioRecord buffer size.
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                codec = null
                return false
            }
            audioBufferBytes = max(minBuffer * 2, 16_384)
            val builder = AudioRecord.Builder()
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(audioBufferBytes)

            if (config.audio.internalAudio) {
                val captureConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                builder.setAudioPlaybackCaptureConfig(captureConfig)
            } else {
                builder.setAudioSource(MediaRecorder.AudioSource.MIC)
            }

            record = builder.build()
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                listener?.onNotice("Microphone is busy; recording video only.")
                record.release()
                record = null
                codec.stop()
                codec.release()
                codec = null
                return false
            }

            // Initialize audio processor if provided
            audioProcessor?.let { processor ->
                processor.reset()
                // Ensure process buffer is large enough
                val frameSize = audioBufferBytes / BYTES_PER_SAMPLE
                if (audioProcessBuffer.size < frameSize * CHANNEL_COUNT) {
                    audioProcessBuffer = ShortArray(frameSize * CHANNEL_COUNT)
                }
            }

            audioRecord = record
            audioCodec = codec
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Audio capture setup failed", t)
            runCatching { record?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            audioRecord = null
            audioCodec = null
            false
        }
    }

    private fun prepareVideo() {
        val format = MediaFormat.createVideoFormat(
            EncoderCapabilities.VIDEO_MIME,
            config.width,
            config.height,
        ).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
            )
            setInteger(MediaFormat.KEY_BIT_RATE, config.videoBitrateKbps * 1000)
            setInteger(MediaFormat.KEY_FRAME_RATE, config.frameRate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, config.iFrameIntervalSeconds)
            setInteger(
                MediaFormat.KEY_BITRATE_MODE,
                if (config.lowPowerMode) {
                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
                } else {
                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR
                },
            )
            setInteger(MediaFormat.KEY_PRIORITY, if (config.lowPowerMode) 0 else 1)
        }

        val codec = MediaCodec.createEncoderByType(EncoderCapabilities.VIDEO_MIME)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface()
        codec.start()
        videoCodec = codec
        videoSurface = surface
    }

    private fun startWorkers() {
        videoThread = Thread({ videoLoop() }, "vanta-video").also { it.start() }
        if (audioPipelineStarted) {
            audioThread = Thread({ audioLoop() }, "vanta-audio").also { it.start() }
        }
        statsThread = Thread({ statsLoop() }, "vanta-stats").also { it.start() }
    }

    private fun createVirtualDisplay() {
        checkNotNull(videoSurface) { "Video surface was not created" }
        val display = projection.createVirtualDisplay(
            "VANTA Live",
            config.width,
            config.height,
            config.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            videoSurface,
            null,
            mainHandler,
        )
        // createVirtualDisplay can return null (for example when the requested
        // surface is rejected); treat that as a fatal start failure instead of
        // reporting a running recording that will never produce frames.
        checkNotNull(display) { "MediaProjection could not create a virtual display" }
        virtualDisplay = display
    }

    // --------------------------------------------------------------- workers

    private fun videoLoop() {
        val codec = videoCodec
        if (codec == null) {
            markVideoDone()
            return
        }
        val info = MediaCodec.BufferInfo()
        try {
            while (true) {
                val index = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    index == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        muxer.setVideoFormat(codec.outputFormat)
                    }

                    index >= 0 -> {
                        val buffer = codec.getOutputBuffer(index)
                        if (buffer != null && info.size > 0 &&
                            info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
                        ) {
                            val pts = adjustedVideoPts(info.presentationTimeUs)
                            muxer.writeVideo(buffer, info.offset, info.size, pts, info.flags)
                            synchronized(statsLock) {
                                totalBytes += info.size
                                framesWindow++
                                bytesWindow += info.size
                            }
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
                muxer.tick()
            }
        } catch (t: Throwable) {
            if (!stopping.get()) {
                Log.e(TAG, "Video encoder failed", t)
                failureMessage = "The video encoder stopped unexpectedly"
                failureCause = t
                stopping.set(true)
                runCatching { audioRecord?.stop() }
                runCatching { videoCodec?.signalEndOfInputStream() }
                runCatching { projection.stop() }
                startStopWatchdog()
            }
        } finally {
            markVideoDone()
        }
    }

    private fun audioLoop() {
        val record = audioRecord
        val codec = audioCodec
        if (record == null || codec == null) {
            markAudioDone()
            return
        }
        val info = MediaCodec.BufferInfo()
        val pcm = ByteArray(audioBufferBytes.coerceAtLeast(16_384))
        try {
            record.startRecording()
            while (!stopping.get()) {
                if (paused) {
                    // Keep the hardware buffer drained, but do not advance media time.
                    record.read(pcm, 0, pcm.size)
                    sleepQuietly(10)
                    continue
                }
                val read = record.read(pcm, 0, pcm.size)
                if (read <= 0) {
                    if (read == AudioRecord.ERROR_DEAD_OBJECT) {
                        listener?.onNotice("Audio input was lost. Recording continues without sound.")
                        break
                    }
                    sleepQuietly(5)
                    continue
                }

                // Process audio through optional processor before gain/level
                if (!muted) {
                    audioProcessor?.let { processor ->
                        // Convert ByteArray (LE 16-bit) to ShortArray for processing
                        val frameCount = read / BYTES_PER_SAMPLE
                        if (audioProcessBuffer.size < frameCount * CHANNEL_COUNT) {
                            audioProcessBuffer = ShortArray(frameCount * CHANNEL_COUNT)
                        }
                        byteArrayToShortArray(pcm, audioProcessBuffer, read)
                        processor.process(audioProcessBuffer, audioProcessBuffer, config.audio.sampleRate, CHANNEL_COUNT)
                        shortArrayToByteArray(audioProcessBuffer, pcm, read)
                    }

                    applyGain(pcm, read, config.audio.gain)
                    publishLevel(pcm, read)
                } else {
                    java.util.Arrays.fill(pcm, 0, read, 0.toByte())
                    AudioLevelBus.publish(0f)
                }

                queuePcm(codec, pcm, read)
                drainAudio(codec, info, finalDrain = false)
            }
            queueAudioEos(codec)
            drainAudio(codec, info, finalDrain = true)
        } catch (t: Throwable) {
            if (!stopping.get()) {
                Log.w(TAG, "Audio capture stopped", t)
                listener?.onNotice("Audio capture stopped. The recording continues without sound.")
                muxer.setAudioExpected(false)
            }
        } finally {
            markAudioDone()
        }
    }

    private fun statsLoop() {
        while (!finalizeGuard.get()) {
            sleepQuietly(1_000)
            if (finalizeGuard.get()) break
            val now = SystemClock.elapsedRealtime()
            val elapsed = (now - statsWindowStartMs).coerceAtLeast(1L)
            val frames: Int
            val bytes: Long
            val total: Long
            synchronized(statsLock) {
                frames = framesWindow
                bytes = bytesWindow
                total = totalBytes
                framesWindow = 0
                bytesWindow = 0
                statsWindowStartMs = now
            }
            val fps = ((frames * 1_000L) / elapsed).toInt()
            val kbps = ((bytes * 8L) / elapsed).toInt()
            listener?.onStats(fps, kbps, total)
        }
    }

    private fun queuePcm(codec: MediaCodec, pcm: ByteArray, length: Int) {
        var offset = 0
        val bytesPerSecond = config.audio.sampleRate * BYTES_PER_SAMPLE
        while (offset < length) {
            val inputIndex = codec.dequeueInputBuffer(20_000)
            if (inputIndex < 0) break
            val input = codec.getInputBuffer(inputIndex) ?: break
            input.clear()
            val chunk = min(input.remaining(), length - offset)
            input.put(pcm, offset, chunk)
            val pts = audioSamples * 1_000_000L / config.audio.sampleRate +
                offset.toLong() * 1_000_000L / bytesPerSecond
            codec.queueInputBuffer(inputIndex, 0, chunk, pts, 0)
            offset += chunk
        }
        audioSamples += (offset / BYTES_PER_SAMPLE).toLong()
    }

    private fun queueAudioEos(codec: MediaCodec) {
        try {
            repeat(20) {
                val index = codec.dequeueInputBuffer(10_000)
                if (index >= 0) {
                    codec.queueInputBuffer(
                        index,
                        0,
                        0,
                        audioSamples * 1_000_000L / config.audio.sampleRate,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                    )
                    return
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Could not queue the audio EOS flag", t)
        }
    }

    private fun drainAudio(codec: MediaCodec, info: MediaCodec.BufferInfo, finalDrain: Boolean) {
        val deadline = if (finalDrain) SystemClock.elapsedRealtime() + 2_000L else 0L
        while (true) {
            val index = codec.dequeueOutputBuffer(info, if (finalDrain) 10_000 else 0)
            when {
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!finalDrain) return
                    if (SystemClock.elapsedRealtime() > deadline) return
                }

                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    muxer.setAudioFormat(codec.outputFormat)
                }

                index >= 0 -> {
                    val buffer = codec.getOutputBuffer(index)
                    if (buffer != null && info.size > 0 &&
                        info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0
                    ) {
                        muxer.writeAudio(
                            buffer,
                            info.offset,
                            info.size,
                            info.presentationTimeUs,
                            info.flags,
                        )
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    // -------------------------------------------------------------- lifecycle

    private fun adjustedVideoPts(rawPtsUs: Long): Long {
        if (videoFirstPtsUs < 0L) videoFirstPtsUs = rawPtsUs
        return max(0L, rawPtsUs - videoFirstPtsUs - pausedTotalUs)
    }

    private fun markVideoDone() {
        val shouldFinalize: Boolean
        synchronized(completionLock) {
            videoDone = true
            shouldFinalize = completionReadyLocked()
        }
        if (shouldFinalize) finalizeNow()
    }

    private fun markAudioDone() {
        val shouldFinalize: Boolean
        synchronized(completionLock) {
            audioDone = true
            shouldFinalize = completionReadyLocked()
        }
        if (shouldFinalize) finalizeNow()
    }

    private fun completionReadyLocked(): Boolean =
        videoDone && (!audioPipelineStarted || audioDone)

    private fun abortStart() {
        stopping.set(true)
        runCatching { audioRecord?.stop() }
        runCatching { videoCodec?.signalEndOfInputStream() }
        runCatching { projection.stop() }
        synchronized(completionLock) {
            videoDone = true
            audioDone = true
        }
        finalizeNow()
    }

    private fun startStopWatchdog() {
        Thread {
            sleepQuietly(5_000)
            if (!finalizeGuard.get()) {
                Log.w(TAG, "Encoder did not finish in time; forcing finalisation")
                listener?.onNotice("The encoder was slow to stop. Recovering the file took longer than usual.")
                synchronized(completionLock) {
                    videoDone = true
                    audioDone = true
                }
                finalizeNow()
            }
        }.apply {
            name = "vanta-finalizer"
            isDaemon = true
            start()
        }
    }

    private fun finalizeNow() {
        if (!finalizeGuard.compareAndSet(false, true)) return
        stopping.set(true)
        AudioLevelBus.reset()

        runCatching { virtualDisplay?.setSurface(null) }
        runCatching { virtualDisplay?.release() }
        runCatching { audioRecord?.stop() }
        runCatching { videoCodec?.stop() }
        runCatching { audioCodec?.stop() }
        runCatching { videoCodec?.release() }
        runCatching { audioCodec?.release() }
        runCatching { videoSurface?.release() }
        runCatching { audioRecord?.release() }
        runCatching { projection.unregisterCallback(projectionCallback) }
        virtualDisplay = null

        val hadContent = runCatching { muxer.finish() }.getOrDefault(false)
        val durationMs = mediaDurationMs()
        val message = failureMessage
        when {
            message != null -> listener?.onError(message, failureCause)
            !hadContent -> listener?.onError("No video frames were captured.", null)
            else -> listener?.onCompleted(durationMs)
        }
    }

    private fun mediaDurationMs(): Long {
        if (startedAtElapsedMs == 0L) return 0L
        val elapsedUs = (SystemClock.elapsedRealtime() - startedAtElapsedMs) * 1000L
        val currentPauseUs = if (paused && pauseStartedUs > 0L) {
            (SystemClock.elapsedRealtime() * 1000L - pauseStartedUs).coerceAtLeast(0L)
        } else {
            0L
        }
        return ((elapsedUs - pausedTotalUs - currentPauseUs) / 1000L).coerceAtLeast(0L)
    }

    private fun sleepQuietly(millis: Long) {
        try {
            Thread.sleep(millis)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    /** Scales 16-bit little-endian PCM in place, clipping to the valid range. */
    private fun applyGain(pcm: ByteArray, length: Int, gain: Float) {
        if (!gain.isFinite() || gain == 1f) return
        if (gain <= 0f) {
            // The UI allows 0% gain, which must mean silence, not unity.
            java.util.Arrays.fill(pcm, 0, length, 0.toByte())
            return
        }
        var i = 0
        while (i + 1 < length) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            var sample = ((hi shl 8) or lo).toShort().toInt()
            sample = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = (sample and 0xFF).toByte()
            pcm[i + 1] = ((sample shr 8) and 0xFF).toByte()
            i += 2
        }
    }

    private fun publishLevel(pcm: ByteArray, length: Int) {
        levelTick++
        if (levelTick % 3 != 0) return
        var sum = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < length) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toInt()
            sum += sample.toDouble() * sample.toDouble()
            samples++
            i += 2
        }
        if (samples <= 0) return
        val rms = sqrt(sum / samples) / 32768.0
        val db = 20.0 * log10(rms.coerceAtLeast(1e-5))
        val level = ((db + 60.0) / 60.0).toFloat().coerceIn(0f, 1f)
        AudioLevelBus.publish(level)
    }

    /** Converts 16-bit LE byte array to ShortArray (in-place conversion). */
    private fun byteArrayToShortArray(pcm: ByteArray, output: ShortArray, length: Int) {
        var i = 0
        var j = 0
        while (i + 1 < length && j < output.size) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            output[j] = ((hi shl 8) or lo).toShort()
            i += 2
            j++
        }
    }

    /** Converts ShortArray back to 16-bit LE byte array. */
    private fun shortArrayToByteArray(input: ShortArray, output: ByteArray, length: Int) {
        var i = 0
        var j = 0
        while (i < input.size && j + 1 < length) {
            val sample = input[i].toInt()
            output[j] = (sample and 0xFF).toByte()
            output[j + 1] = ((sample shr 8) and 0xFF).toByte()
            i++
            j += 2
        }
    }

    private companion object {
        const val TAG = "VantaRecorder"
        const val CHANNEL_COUNT = 1
        const val BYTES_PER_SAMPLE = 2
    }
}
