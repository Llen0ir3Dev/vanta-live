package com.vanta.live.webrtc

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.ui.platform.AndroidView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.*

interface VideoSink {
    val isReady: Boolean
    fun onFrame(frame: VideoFrame)
    fun release()
}

class SurfaceSink(private val surface: Surface) : VideoSink {
    private val renderer = VideoRenderer(surface)
    override val isReady = surface.isValid

    override fun onFrame(frame: VideoFrame) {
        if (isReady) renderer.renderFrame(frame)
    }

    override fun release() {
        renderer.release()
        surface.release()
    }
}

class TextureViewSink(private val textureView: TextureView) : VideoSink {
    private var surface: Surface? = null
    override val isReady get() = surface?.isValid == true

    init {
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                surface = Surface(st)
            }
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                surface?.release()
                surface = null
                return true
            }
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
    }

    override fun onFrame(frame: VideoFrame) {
        surface?.let { SurfaceSink(it).onFrame(frame) }
    }

    override fun release() {
        surface?.release()
        surface = null
    }
}

@Composable
fun ComposeVideoSink(
    modifier: Modifier = Modifier,
    sink: MutableStateFlow<VideoSink?> = MutableStateFlow(null),
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                setKeepScreenOn(true)
            }
        },
        update = { textureView ->
            if (sink.value == null) {
                sink.value = TextureViewSink(textureView)
            }
        },
    )
}

class BufferSink(
    private val capacity: Int = 3,
    private val onFrameCallback: (VideoFrame) -> Unit = {},
) : VideoSink {

    private val frameChannel = Channel<VideoFrame>(capacity)
    override val isReady = true

    init {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            frameChannel.consumeEach { frame ->
                onFrameCallback(frame)
                frame.release()
            }
        }
    }

    override fun onFrame(frame: VideoFrame) {
        frame.retain()
        frameChannel.trySend(frame)
    }

    override fun release() {
        frameChannel.close()
    }

    val frames: kotlinx.coroutines.flow.Flow<VideoFrame>
        get() = frameChannel.receiveAsFlow()
}

class TeeSink(private val sinks: List<VideoSink>) : VideoSink {
    override val isReady get() = sinks.any { it.isReady }

    override fun onFrame(frame: VideoFrame) {
        frame.retain()
        sinks.forEach { it.onFrame(frame) }
        frame.release()
    }

    override fun release() {
        sinks.forEach { it.release() }
    }
}

fun TextureView.toVideoSink(): VideoSink = TextureViewSink(this)
fun Surface.toVideoSink(): VideoSink = SurfaceSink(this)