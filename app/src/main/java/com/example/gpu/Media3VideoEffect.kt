package com.example.gpu

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.data.model.FilterSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Jetpack Media3 GlEffect running VyboraGlShader inside both ExoPlayer (live Video Editor preview)
 * and Media3 Transformer (hardware-encoded filtered MP4 export).
 */
@OptIn(UnstableApi::class)
class VyboraMedia3GlEffect(
    private val filter: FilterSpec,
    private val intensity: Float,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return VyboraMedia3ShaderProgram(
            useHdr = useHdr,
            uniforms = ResolvedUniforms.from(filter, intensity),
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return filter.id == "original" || intensity <= 0.001f
    }
}

@OptIn(UnstableApi::class)
private class VyboraMedia3ShaderProgram(
    useHdr: Boolean,
    private val uniforms: ResolvedUniforms,
) : BaseGlShaderProgram(useHdr, 1) {

    private var program: Int = 0
    private var outputWidth: Int = 1
    private var outputHeight: Int = 1

    private val vertexBuf = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder())
        .asFloatBuffer().put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        .apply { position(0) }

    private val texBuf = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder())
        .asFloatBuffer().put(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))
        .apply { position(0) }

    private val identityMatrix = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f,
    )

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        outputWidth = inputWidth.coerceAtLeast(1)
        outputHeight = inputHeight.coerceAtLeast(1)
        if (program == 0) {
            program = VyboraGlShader.compileProgram(
                VyboraGlShader.VERTEX_SHADER,
                VyboraGlShader.buildFragmentShader(externalOes = false),
            )
            if (program == 0) {
                throw VideoFrameProcessingException("Failed to compile VYBORA Media3 video shader.")
            }
        }
        return Size(outputWidth, outputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        if (program == 0) return
        val timeSeconds = (presentationTimeUs / 1_000_000.0).toFloat()

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, inputTexId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)
        GLES20.glUniformMatrix4fv(
            GLES20.glGetUniformLocation(program, "uTexMatrix"),
            1,
            false,
            identityMatrix,
            0,
        )

        VyboraGlShader.applyUniforms(program, uniforms, timeSeconds, outputWidth, outputHeight)

        val posLoc = GLES20.glGetAttribLocation(program, "aPosition")
        val texLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuf)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, texBuf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(texLoc)
    }

    override fun release() {
        super.release()
        if (program != 0) {
            GLES20.glDeleteProgram(program)
            program = 0
        }
    }
}
