package com.vanta.live.remote

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.vanta.live.model.SourceConfig
import com.vanta.live.model.SourceFactory
import com.vanta.live.model.SourceType
import com.vanta.live.webrtc.VideoFrame
import com.vanta.live.webrtc.VideoSink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Bridges a RemoteCameraSource to the Scene Editor's SourceConfig system.
 *
 * Handles:
 * - Converting remote video frames to a texture for rendering
 * - Creating SourceConfig entries with REMOTE_CAMERA type
 * - Managing the EGL context for texture rendering
 * - Lifecycle management (attach/detach from scene)
 */
class RemoteSourceAdapter(
    private val remoteSource: RemoteCameraSource,
) : VideoSink, AutoCloseable {

    companion object {
        private const val TAG = "RemoteSourceAdapter"
    }

    /** Unique source ID for Scene Editor */
    val sourceId: String = "remote_${remoteSource.peerId}"

    /** SourceConfig ready for Scene Editor */
    val sourceConfig: SourceConfig = createSourceConfig()

    /** Current frame dimensions */
    var frameWidth: Int = 0
    var frameHeight: Int = 0

    /** Current frame rotation */
    var frameRotation: Int = 0

    /** Whether a valid frame has been received */
    var hasFrame: Boolean = false

    /** EGL context for texture rendering */
    private var eglContext: EGLContext? = null
    private var eglDisplay: EGLDisplay? = null
    private var eglSurface: EGLSurface? = null

    /** SurfaceTexture for receiving frames from WebRTC */
    private var surfaceTexture: SurfaceTexture? = null

    /** Texture ID for OpenGL rendering */
    private var textureId: Int = -1

    /** Coroutine scope for frame processing */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Callback when new frame is available */
    var onFrameAvailable: (() -> Unit)? = null

    init {
        initializeEgl()
        remoteSource.addSink(this)
    }

    /**
     * Create SourceConfig for this remote camera.
     */
    private fun createSourceConfig(): SourceConfig {
        return SourceFactory.create(
            type = SourceType.REMOTE_CAMERA,
            id = sourceId,
            name = remoteSource.name,
            properties = mapOf(
                "peerId" to remoteSource.peerId,
                "sourceType" to "webrtc",
            ),
        )
    }

    /**
     * Initialize EGL context and SurfaceTexture for frame rendering.
     */
    private fun initializeEgl() {
        scope.launch(Dispatchers.Default) {
            val latch = CountDownLatch(1)
            var tempContext: EGLContext? = null
            var tempDisplay: EGLDisplay? = null

            // Create a minimal EGL context on a background thread
            val thread = Thread({
                EGL14.eglInitialize(EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY), intArrayOf(2), 0, intArrayOf(2), 0)

                val configSpec = intArrayOf(
                    EGL14.EGL_RED_SIZE, 8,
                    EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                    EGL14.EGL_NONE
                )
                val configs = arrayOfNulls<EGLConfig>(1)
                val numConfigs = intArrayOf(1)
                EGL14.eglChooseConfig(EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY), configSpec, 0, configs, 0, 1, numConfigs, 0)
                val config = configs[0]!!

                val contextSpec = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
                tempContext = EGL14.eglCreateContext(EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY), config, EGL14.EGL_NO_CONTEXT, contextSpec, 0)

                val surfaceSpec = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
                tempSurface = EGL14.eglCreatePbufferSurface(EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY), config, surfaceSpec, 0)

                EGL14.eglMakeCurrent(EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY), tempSurface, tempSurface, tempContext)

                // Create texture
                val textures = IntArray(1)
                GLES20.glGenTextures(1, textures, 0)
                tempTextureId = textures[0]

                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tempTextureId)
                GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
                GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

                // Create SurfaceTexture
                tempSurfaceTexture = SurfaceTexture(tempTextureId)
                tempSurfaceTexture.setOnFrameAvailableListener { onFrameAvailable?.invoke() }

                tempDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
                latch.countDown()
            }).apply {
                start()
                join()
            }

            latch.await(5, TimeUnit.SECONDS)

            eglContext = tempContext
            eglDisplay = tempDisplay
            eglSurface = tempSurface
            textureId = tempTextureId
            surfaceTexture = tempSurfaceTexture

            Log.d(TAG, "EGL initialized, textureId=$textureId")
        }
    }

    // Temp variables for EGL init
    private var tempSurface: EGLSurface? = null
    private var tempTextureId: Int = -1
    private var tempSurfaceTexture: SurfaceTexture? = null

    /**
     * Called when a new video frame arrives from WebRTC.
     */
    override fun onFrame(frame: VideoFrame) {
        frameWidth = frame.width
        frameHeight = frame.height
        frameRotation = frame.rotation
        hasFrame = true

        // Update SurfaceTexture timestamp
        surfaceTexture?.updateTexImage()

        // Notify listeners
        onFrameAvailable?.invoke()
    }

    /**
     * Get the OpenGL texture ID for rendering.
     * Call this from the render thread.
     */
    fun getTextureId(): Int = textureId

    /**
     * Get the SurfaceTexture for WebRTC video sink.
     */
    fun getSurfaceTexture(): SurfaceTexture? = surfaceTexture

    /**
     * Get the transform matrix for the current frame.
     * Must be called after updateTexImage().
     */
    fun getTransformMatrix(): FloatArray {
        val matrix = FloatArray(16)
        surfaceTexture?.getTransformMatrix(matrix)
        return matrix
    }

    /**
     * Update the source name (reflects in Scene Editor).
     */
    fun setName(name: String) {
        remoteSource.name = name
        // SourceConfig is immutable, would need to recreate or notify Scene Editor
    }

    /**
     * Attach to a lifecycle for automatic cleanup.
     */
    fun attachLifecycle(owner: LifecycleOwner) {
        owner.lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                close()
            }
        })
    }

    /**
     * Release all resources.
     */
    override fun close() {
        scope.coroutineContext.cancelChildren()
        remoteSource.removeSink(this)

        surfaceTexture?.setOnFrameAvailableListener(null)
        surfaceTexture?.release()
        surfaceTexture = null

        if (textureId != -1) {
            val textures = intArrayOf(textureId)
            GLES20.glDeleteTextures(1, textures, 0)
            textureId = -1
        }

        if (eglSurface != null && eglDisplay != null) {
            EGL14.eglDestroySurface(eglDisplay!!, eglSurface!!)
            eglSurface = null
        }
        if (eglContext != null && eglDisplay != null) {
            EGL14.eglDestroyContext(eglDisplay!!, eglContext!!)
            eglContext = null
        }
        if (eglDisplay != null) {
            EGL14.eglTerminate(eglDisplay!!)
            eglDisplay = null
        }

        hasFrame = false
        Log.d(TAG, "RemoteSourceAdapter closed")
    }

    /**
     * Create a Surface for WebRTC to render to.
     * Alternative to SurfaceTexture for direct rendering.
     */
    fun createSurface(): Surface? {
        surfaceTexture?.let {
            return Surface(it)
        }
        return null
    }
}

/**
 * Composable helper to create and manage a RemoteSourceAdapter for a scene.
 */
@Composable
fun rememberRemoteSourceAdapter(
    remoteSource: RemoteCameraSource,
): RemoteSourceAdapter {
    val adapter = mutableStateOf<RemoteSourceAdapter?>(null)
    val scope = rememberCoroutineScope()

    // Initialize adapter on first composition
    if (adapter.value == null) {
        adapter.value = RemoteSourceAdapter(remoteSource)
    }

    // Cleanup on dispose
    androidx.compose.runtime.DisposableEffect(remoteSource) {
        onDispose {
            adapter.value?.close()
            adapter.value = null
        }
    }

    return adapter.value!!
}

/**
 * Extension to create SourceConfig from RemoteCameraSource directly.
 */
fun RemoteCameraSource.toSourceConfig(): SourceConfig {
    return SourceFactory.create(
        type = SourceType.REMOTE_CAMERA,
        id = "remote_$peerId",
        name = name,
        properties = mapOf(
            "peerId" to peerId,
            "sourceType" to "webrtc",
        ),
    )
}

/**
 * Extension to add a remote camera to a scene.
 */
fun Scene.addRemoteCamera(source: RemoteCameraSource): Scene {
    val config = source.toSourceConfig()
    return copy(sources = sources + config)
}