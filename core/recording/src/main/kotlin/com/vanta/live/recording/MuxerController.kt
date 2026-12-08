package com.vanta.live.recording

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.FileDescriptor
import java.nio.ByteBuffer

/**
 * Thread-safe MP4 muxer.
 *
 * Video and audio encoders are drained by different threads. MediaMuxer only
 * supports adding tracks before start(), so short bursts of encoded data are
 * queued until both track formats (or the audio timeout) are available.
 */
internal class MuxerController(fileDescriptor: FileDescriptor) {

    private data class Pending(
        val audio: Boolean,
        val data: ByteArray,
        val ptsUs: Long,
        val flags: Int,
    )

    private val muxer = MediaMuxer(fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val pending = ArrayDeque<Pending>()
    private var pendingBytes = 0L
    private var videoFormat: MediaFormat? = null
    private var audioFormat: MediaFormat? = null
    private var audioExpected = false
    private var videoTrack = -1
    private var audioTrack = -1
    private var started = false
    private var finished = false
    private val bufferInfo = MediaCodec.BufferInfo()
    private val audioDeadlineNanos = System.nanoTime() + AUDIO_WAIT_NANOS

    @Synchronized
    fun setAudioExpected(expected: Boolean) {
        audioExpected = expected
        maybeStart()
    }

    @Synchronized
    fun setVideoFormat(format: MediaFormat) {
        if (videoFormat == null) videoFormat = format
        maybeStart()
    }

    @Synchronized
    fun setAudioFormat(format: MediaFormat) {
        if (audioFormat == null) audioFormat = format
        maybeStart()
    }

    @Synchronized
    fun writeVideo(buffer: ByteBuffer, offset: Int, size: Int, presentationTimeUs: Long, flags: Int) {
        if (finished) return
        if (!started) {
            enqueue(audio = false, buffer, offset, size, presentationTimeUs, flags)
            maybeStart()
            return
        }
        if (videoTrack >= 0) writeNow(videoTrack, buffer, offset, size, presentationTimeUs, flags)
    }

    @Synchronized
    fun writeAudio(buffer: ByteBuffer, offset: Int, size: Int, presentationTimeUs: Long, flags: Int) {
        if (finished) return
        if (!started) {
            enqueue(audio = true, buffer, offset, size, presentationTimeUs, flags)
            maybeStart()
            return
        }
        if (audioTrack >= 0) writeNow(audioTrack, buffer, offset, size, presentationTimeUs, flags)
    }

    /** Called periodically so recording can proceed without audio if it never arrives. */
    @Synchronized
    fun tick() {
        maybeStart()
    }

    /**
     * Stops and releases the muxer. Returns true when at least one track was
     * actually written (i.e. the output is a valid, playable MP4).
     */
    @Synchronized
    fun finish(): Boolean {
        if (finished) return false
        // Workers are done here, so no further track formats can arrive. If the
        // muxer never started because audio was expected but silent, stop
        // waiting for it and flush the video we already have (very short
        // recordings would otherwise be discarded entirely).
        if (!started) {
            if (audioFormat == null) audioExpected = false
            maybeStart()
        }
        finished = true
        val hadContent = started && videoTrack >= 0
        try {
            if (started) muxer.stop()
        } finally {
            runCatching { muxer.release() }
            pending.clear()
            pendingBytes = 0L
        }
        return hadContent
    }

    @Synchronized
    fun releaseWithoutStopping() {
        if (finished) return
        finished = true
        runCatching { muxer.release() }
        pending.clear()
        pendingBytes = 0L
    }

    private fun enqueue(
        audio: Boolean,
        buffer: ByteBuffer,
        offset: Int,
        size: Int,
        presentationTimeUs: Long,
        flags: Int,
    ) {
        if (size <= 0) return
        if (pendingBytes + size > MAX_PENDING_BYTES) {
            // Drop the oldest queued packet instead of growing without bound.
            pending.removeFirstOrNull()?.let { pendingBytes -= it.data.size }
            Log.w(TAG, "Muxer start is slow; dropped one queued packet")
        }
        val copy = ByteArray(size)
        val duplicate = buffer.duplicate()
        duplicate.position(offset)
        duplicate.limit(offset + size)
        duplicate.get(copy)
        pending.addLast(Pending(audio, copy, presentationTimeUs, flags))
        pendingBytes += size
    }

    private fun maybeStart() {
        if (started || finished) return
        val video = videoFormat ?: return
        val audioReady = !audioExpected || audioFormat != null
        if (!audioReady && System.nanoTime() < audioDeadlineNanos) return

        videoTrack = muxer.addTrack(video)
        val audio = audioFormat
        if (audioExpected && audio != null) {
            audioTrack = muxer.addTrack(audio)
        }
        muxer.start()
        started = true

        val queued = pending.toList()
        pending.clear()
        pendingBytes = 0L
        queued.forEach { packet ->
            val track = if (packet.audio) audioTrack else videoTrack
            if (track >= 0) {
                val wrapped = ByteBuffer.wrap(packet.data)
                writeNow(track, wrapped, 0, packet.data.size, packet.ptsUs, packet.flags)
            }
        }
    }

    private fun writeNow(
        track: Int,
        buffer: ByteBuffer,
        offset: Int,
        size: Int,
        presentationTimeUs: Long,
        flags: Int,
    ) {
        if (size <= 0 || track < 0) return
        bufferInfo.set(offset, size, presentationTimeUs, flags)
        muxer.writeSampleData(track, buffer, bufferInfo)
    }

    private companion object {
        const val TAG = "VantaMuxer"
        const val MAX_PENDING_BYTES = 8L * 1024L * 1024L
        const val AUDIO_WAIT_NANOS = 2_500_000_000L
    }
}
