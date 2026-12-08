package com.example.gpu

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "VyboraSurfaceProc"

/**
 * Single-thread OpenGL ES SurfaceProcessor for CameraX CameraEffect.
 * Routes every real camera OES frame through VyboraGlShader and renders directly
 * into both Preview and VideoCapture encoder surfaces with zero CPU copies.
 */
class VyboraSurfaceProcessor(
    private val enableRecordable: Boolean = false,
) : SurfaceProcessor, SurfaceTexture.OnFrameAvailableListener {

    private val glThread = HandlerThread("VyboraGlThread").apply { start() }
    private val glHandler = Handler(glThread.looper)
    val glExecutor: Executor = Executor { runnable ->
        if (!released.get()) {
            glHandler.post(runnable)
        }
    }

    private val released = AtomicBoolean(false)
    private val activeUniforms = AtomicReference(
        ResolvedUniforms.from(FilterCatalog.byId("original"), 0f),
    )
    // Optional portrait width/height target aspect ratio for VideoCapture framing (null = Full)
    private val targetVideoAspectRatio = AtomicReference<Float?>(null)
    private val startTimeNanos = System.nanoTime()

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglConfig: EGLConfig? = null
    private var tempPbufferSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var glProgram: Int = 0
    private var oesTextureId: Int = 0
    private var inputSurfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null

    private val outputSurfaces = LinkedHashMap<SurfaceOutput, EGLSurface>()
    private val surfaceTransformMatrix = FloatArray(16)
    private val outputTransformMatrix = FloatArray(16)

    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        .apply { position(0) }

    private val texCoordBuffer: FloatBuffer = ByteBuffer.allocateDirect(8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))
        .apply { position(0) }

    init {
        glExecutor.execute { initEglAndShader() }
    }

    fun updateFilter(
        filter: FilterSpec,
        intensity: Float,
        lensEffect: com.example.data.model.LensEffect = com.example.data.model.LensEffect.NONE,
        lensStrength: Float = 0.65f,
        compareOriginal: Boolean = false,
    ) {
        activeUniforms.set(
            ResolvedUniforms.from(
                filter = filter,
                intensity = intensity,
                lensEffect = lensEffect,
                lensStrength = lensStrength,
                compareOriginal = compareOriginal,
            ),
        )
    }

    fun updateAspectRatio(widthOverHeight: Float?) {
        targetVideoAspectRatio.set(widthOverHeight)
    }

    override fun onInputSurface(request: SurfaceRequest) {
        if (released.get()) {
            request.willNotProvideSurface()
            return
        }
        glExecutor.execute {
            if (released.get() || eglContext == EGL14.EGL_NO_CONTEXT) {
                request.willNotProvideSurface()
                return@execute
            }
            if (!makeCurrent(tempPbufferSurface)) {
                request.willNotProvideSurface()
                return@execute
            }
            releaseInputSurface()

            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            oesTextureId = texIds[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val st = SurfaceTexture(oesTextureId).apply {
                setDefaultBufferSize(request.resolution.width, request.resolution.height)
                setOnFrameAvailableListener(this@VyboraSurfaceProcessor, glHandler)
            }
            val surface = Surface(st)
            inputSurfaceTexture = st
            inputSurface = surface

            request.provideSurface(surface, glExecutor) {
                if (inputSurface === surface) {
                    releaseInputSurface()
                } else {
                    st.setOnFrameAvailableListener(null)
                    st.release()
                    surface.release()
                }
            }
        }
    }

    override fun onOutputSurface(surfaceOutput: SurfaceOutput) {
        if (released.get()) {
            surfaceOutput.close()
            return
        }
        glExecutor.execute {
            if (released.get() || eglContext == EGL14.EGL_NO_CONTEXT || eglConfig == null) {
                surfaceOutput.close()
                return@execute
            }
            val surface = surfaceOutput.getSurface(glExecutor) {
                removeOutputSurface(surfaceOutput)
            }
            if (!surface.isValid) {
                surfaceOutput.close()
                return@execute
            }
            try {
                val attribs = intArrayOf(EGL14.EGL_NONE)
                val eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, surface, attribs, 0)
                if (eglSurface != null && eglSurface != EGL14.EGL_NO_SURFACE) {
                    outputSurfaces[surfaceOutput] = eglSurface
                } else {
                    Log.e(TAG, "Failed to create EGLWindowSurface for SurfaceOutput")
                    surfaceOutput.close()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception creating EGLWindowSurface", e)
                surfaceOutput.close()
            }
        }
    }

    override fun onFrameAvailable(surfaceTexture: SurfaceTexture) {
        if (released.get() || glProgram == 0) return
        try {
            if (!makeCurrent(tempPbufferSurface)) return
            surfaceTexture.updateTexImage()
            surfaceTexture.getTransformMatrix(surfaceTransformMatrix)
            val timestampNs = surfaceTexture.timestamp
            val elapsedSeconds = (System.nanoTime() - startTimeNanos) / 1_000_000_000f
            val uniforms = activeUniforms.get()

            val staleOutputs = mutableListOf<SurfaceOutput>()
            val iterator = outputSurfaces.entries.iterator()
            while (iterator.hasNext()) {
                val (output, eglSurface) = iterator.next()
                if (!makeCurrent(eglSurface)) {
                    staleOutputs.add(output)
                    continue
                }

                output.updateTransformMatrix(outputTransformMatrix, surfaceTransformMatrix)
                val width = output.size.width.coerceAtLeast(1)
                val height = output.size.height.coerceAtLeast(1)
                GLES20.glViewport(0, 0, width, height)

                // Apply distortion-free centered aspect-ratio framing on VideoCapture outputs when selected
                val isVideoOutput = (output.targets and androidx.camera.core.CameraEffect.VIDEO_CAPTURE) != 0
                val desiredVisualRatio = if (isVideoOutput) targetVideoAspectRatio.get() else null
                var scissorActive = false
                if (desiredVisualRatio != null && desiredVisualRatio > 0.05f) {
                    // Landscape encoder buffers (e.g. 1920x1080) rotate 90 deg on portrait playback
                    val bufferTargetRatio = if (width > height) 1f / desiredVisualRatio else desiredVisualRatio
                    val bufferRatio = width.toFloat() / height.toFloat()
                    if (kotlin.math.abs(bufferRatio - bufferTargetRatio) > 0.02f) {
                        val cropW: Int
                        val cropH: Int
                        if (bufferRatio > bufferTargetRatio) {
                            cropH = height
                            cropW = (height * bufferTargetRatio).toInt().coerceIn(2, width)
                        } else {
                            cropW = width
                            cropH = (width / bufferTargetRatio).toInt().coerceIn(2, height)
                        }
                        val cropX = ((width - cropW) / 2).coerceAtLeast(0)
                        val cropY = ((height - cropH) / 2).coerceAtLeast(0)
                        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
                        GLES20.glClearColor(0f, 0f, 0f, 1f)
                        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                        GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
                        GLES20.glScissor(cropX, cropY, cropW, cropH)
                        scissorActive = true
                    }
                }

                GLES20.glUseProgram(glProgram)

                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
                GLES20.glUniform1i(GLES20.glGetUniformLocation(glProgram, "uTexture"), 0)
                GLES20.glUniformMatrix4fv(
                    GLES20.glGetUniformLocation(glProgram, "uTexMatrix"),
                    1,
                    false,
                    outputTransformMatrix,
                    0,
                )

                VyboraGlShader.applyUniforms(glProgram, uniforms, elapsedSeconds, width, height)

                val posLoc = GLES20.glGetAttribLocation(glProgram, "aPosition")
                val texLoc = GLES20.glGetAttribLocation(glProgram, "aTexCoord")
                GLES20.glEnableVertexAttribArray(posLoc)
                GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
                GLES20.glEnableVertexAttribArray(texLoc)
                GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

                GLES20.glDisableVertexAttribArray(posLoc)
                GLES20.glDisableVertexAttribArray(texLoc)
                if (scissorActive) {
                    GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
                }

                if (timestampNs > 0L) {
                    EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, timestampNs)
                }
                if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                    staleOutputs.add(output)
                }
            }
            // Always rebind offscreen Pbuffer so no window Surface holds a dequeued BufferQueue slot between frames
            makeCurrent(tempPbufferSurface)
            staleOutputs.forEach { removeOutputSurface(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Frame render failure", e)
            makeCurrent(tempPbufferSurface)
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        glHandler.post {
            makeCurrent(tempPbufferSurface)
            releaseInputSurface()
            outputSurfaces.forEach { (output, eglSurface) ->
                runCatching { EGL14.eglDestroySurface(eglDisplay, eglSurface) }
                runCatching { output.close() }
            }
            outputSurfaces.clear()

            if (glProgram != 0) {
                GLES20.glDeleteProgram(glProgram)
                glProgram = 0
            }
            if (tempPbufferSurface != EGL14.EGL_NO_SURFACE) {
                EGL14.eglDestroySurface(eglDisplay, tempPbufferSurface)
                tempPbufferSurface = EGL14.EGL_NO_SURFACE
            }
            if (eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                eglContext = EGL14.EGL_NO_CONTEXT
            }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglReleaseThread()
                eglDisplay = EGL14.EGL_NO_DISPLAY
            }
            glThread.quitSafely()
        }
    }

    private fun removeOutputSurface(surfaceOutput: SurfaceOutput) {
        val eglSurface = outputSurfaces.remove(surfaceOutput)
        if (eglSurface != null && eglDisplay != EGL14.EGL_NO_DISPLAY) {
            makeCurrent(tempPbufferSurface)
            EGL14.eglDestroySurface(eglDisplay, eglSurface)
        }
        runCatching { surfaceOutput.close() }
    }

    private fun releaseInputSurface() {
        inputSurfaceTexture?.setOnFrameAvailableListener(null)
        inputSurfaceTexture?.release()
        inputSurfaceTexture = null
        inputSurface?.release()
        inputSurface = null
        if (oesTextureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
            oesTextureId = 0
        }
    }

    private fun initEglAndShader() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            Log.e(TAG, "Unable to initialize EGL14")
            return
        }

        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        var chosen = false
        if (enableRecordable) {
            val recordableAttribs = intArrayOf(
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                0x3142, 1, // EGL_RECORDABLE_ANDROID for MediaCodec VideoCapture surface compatibility
                EGL14.EGL_NONE,
            )
            chosen = EGL14.eglChooseConfig(eglDisplay, recordableAttribs, 0, configs, 0, 1, numConfigs, 0) && numConfigs[0] > 0
        }
        if (!chosen) {
            val standardAttribs = intArrayOf(
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE,
            )
            chosen = EGL14.eglChooseConfig(eglDisplay, standardAttribs, 0, configs, 0, 1, numConfigs, 0) && numConfigs[0] > 0
        }
        if (!chosen) {
            Log.e(TAG, "Unable to choose EGLConfig")
            return
        }
        eglConfig = configs[0]

        // Match OpenGL ES 2.0 context cleanly to EGL_OPENGL_ES2_BIT config and #version 100 shader
        val es2ContextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, es2ContextAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            Log.e(TAG, "Unable to create EGLContext")
            return
        }

        val pbufferAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        tempPbufferSurface = EGL14.eglCreatePbufferSurface(eglDisplay, eglConfig, pbufferAttribs, 0)
        makeCurrent(tempPbufferSurface)

        glProgram = VyboraGlShader.compileProgram(
            VyboraGlShader.VERTEX_SHADER,
            VyboraGlShader.buildFragmentShader(externalOes = true),
        )
    }

    private fun makeCurrent(surface: EGLSurface): Boolean {
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglContext == EGL14.EGL_NO_CONTEXT || surface == EGL14.EGL_NO_SURFACE) {
            return false
        }
        return EGL14.eglMakeCurrent(eglDisplay, surface, surface, eglContext)
    }
}
