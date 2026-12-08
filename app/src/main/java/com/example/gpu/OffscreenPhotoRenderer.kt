package com.example.gpu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import com.example.data.model.CropAspectPreset
import com.example.data.model.DateStampStyle
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.data.model.PhotoEditState
import com.example.data.model.PhotoFrameStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "OffscreenPhotoRenderer"

/**
 * Offscreen OpenGL ES photo renderer applying the exact VyboraGlShader used in the live camera,
 * plus non-destructive crop/rotate/straighten/flip and real design overlays (frames, borders,
 * date stamps, text overlays, and stickers).
 * Includes a deterministic software fallback when EGL Pbuffers are unavailable.
 */
object OffscreenPhotoRenderer {

    suspend fun renderPhoto(
        source: Bitmap,
        editState: PhotoEditState,
        compareOriginal: Boolean = false,
        includeExportDecorations: Boolean = true,
    ): Bitmap = withContext(Dispatchers.Default) {
        val transformed = applyGeometry(
            source = source,
            rotationDegrees = editState.rotationDegrees,
            straightenDegrees = editState.straightenDegrees,
            flipHorizontal = editState.flipHorizontal,
            flipVertical = editState.flipVertical,
            cropPreset = editState.cropPreset,
        )

        if (compareOriginal) {
            return@withContext transformed
        }

        val filter = FilterCatalog.byId(editState.filterId)
        val uniforms = ResolvedUniforms.from(
            filter = filter,
            intensity = editState.filterIntensity,
            adjustments = editState.adjustments,
            lensEffect = editState.lensEffect,
            lensStrength = editState.lensStrength,
            compareOriginal = false,
        )

        val graded = if (uniforms.intensity <= 0.001f) {
            transformed
        } else {
            renderWithEgl(transformed, uniforms) ?: renderSoftwareFallback(transformed, uniforms)
        }

        if (graded !== transformed && transformed !== source) {
            transformed.recycle()
        }

        val effectiveFrame = when {
            editState.frameStyle != PhotoFrameStyle.NONE -> editState.frameStyle
            includeExportDecorations && filter.shader.polaroidFrame && editState.filterIntensity > 0.1f ->
                PhotoFrameStyle.POLAROID
            else -> PhotoFrameStyle.NONE
        }
        val effectiveDateStamp = when {
            editState.dateStampStyle != DateStampStyle.NONE -> editState.dateStampStyle
            includeExportDecorations && filter.shader.retroTimestamp && editState.filterIntensity > 0.1f ->
                DateStampStyle.RETRO_ORANGE
            else -> DateStampStyle.NONE
        }

        val hasDesignOverlays = effectiveFrame != PhotoFrameStyle.NONE ||
            effectiveDateStamp != DateStampStyle.NONE ||
            editState.textOverlays.isNotEmpty() ||
            editState.stickerOverlays.isNotEmpty()

        if (hasDesignOverlays) {
            applyDesignAndExportOverlays(
                bitmap = graded,
                frameStyle = effectiveFrame,
                borderWidthFraction = editState.borderWidthFraction,
                borderColorArgb = editState.borderColorArgb,
                dateStampStyle = effectiveDateStamp,
                editState = editState,
            )
        } else {
            graded
        }
    }

    private fun applyGeometry(
        source: Bitmap,
        rotationDegrees: Int,
        straightenDegrees: Float,
        flipHorizontal: Boolean,
        flipVertical: Boolean,
        cropPreset: CropAspectPreset,
    ): Bitmap {
        var current = source
        val normalizedRot = ((rotationDegrees % 360) + 360) % 360
        if (normalizedRot != 0 || flipHorizontal || flipVertical) {
            val matrix = Matrix().apply {
                if (normalizedRot != 0) postRotate(normalizedRot.toFloat())
                if (flipHorizontal || flipVertical) {
                    postScale(if (flipHorizontal) -1f else 1f, if (flipVertical) -1f else 1f)
                }
            }
            current = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
        }

        // Smooth straighten with automatic inscribed zoom so corners stay cleanly filled
        val clampedStraighten = straightenDegrees.coerceIn(-45f, 45f)
        if (abs(clampedStraighten) > 0.25f) {
            val w = current.width
            val h = current.height
            val rad = Math.toRadians(abs(clampedStraighten).toDouble())
            val scale = (cos(rad) + sin(rad) * maxOf(w.toFloat() / h, h.toFloat() / w)).toFloat()
            val straightened = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(straightened)
            val m = Matrix().apply {
                postTranslate(-w / 2f, -h / 2f)
                postRotate(clampedStraighten)
                postScale(scale, scale)
                postTranslate(w / 2f, h / 2f)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(current, m, paint)
            if (current !== source) current.recycle()
            current = straightened
        }

        val targetRatio = cropPreset.ratio ?: return current
        val w = current.width
        val h = current.height
        val currentRatio = w.toFloat() / h.toFloat()

        val (cropW, cropH) = if (currentRatio > targetRatio) {
            ((h * targetRatio).toInt().coerceIn(1, w)) to h
        } else {
            w to ((w / targetRatio).toInt().coerceIn(1, h))
        }
        val left = ((w - cropW) / 2).coerceAtLeast(0)
        val top = ((h - cropH) / 2).coerceAtLeast(0)

        val cropped = Bitmap.createBitmap(current, left, top, cropW, cropH)
        if (current !== source) current.recycle()
        return cropped
    }

    private fun renderWithEgl(input: Bitmap, uniforms: ResolvedUniforms): Bitmap? {
        val width = input.width
        val height = input.height
        var display = EGL14.EGL_NO_DISPLAY
        var context = EGL14.EGL_NO_CONTEXT
        var surface = EGL14.EGL_NO_SURFACE
        var program = 0
        val texIds = IntArray(1)

        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) return null

            val configAttribs = intArrayOf(
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
                return null
            }

            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (context == EGL14.EGL_NO_CONTEXT) return null

            val pbufferAttribs = intArrayOf(
                EGL14.EGL_WIDTH, width,
                EGL14.EGL_HEIGHT, height,
                EGL14.EGL_NONE,
            )
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], pbufferAttribs, 0)
            if (surface == EGL14.EGL_NO_SURFACE) return null
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return null

            program = VyboraGlShader.compileProgram(
                VyboraGlShader.VERTEX_SHADER,
                VyboraGlShader.buildFragmentShader(externalOes = false),
            )
            if (program == 0) return null

            GLES20.glGenTextures(1, texIds, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, input, 0)

            val vertexBuf = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder())
                .asFloatBuffer().put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
                .apply { position(0) }
            val texBuf = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder())
                .asFloatBuffer().put(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))
                .apply { position(0) }
            val identity = floatArrayOf(
                1f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f,
                0f, 0f, 1f, 0f,
                0f, 0f, 0f, 1f,
            )

            GLES20.glViewport(0, 0, width, height)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texIds[0])
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, identity, 0)
            VyboraGlShader.applyUniforms(program, uniforms, 1.0f, width, height)

            val posLoc = GLES20.glGetAttribLocation(program, "aPosition")
            val texLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuf)
            GLES20.glEnableVertexAttribArray(texLoc)
            GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, texBuf)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glFinish()

            val pixelBuffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
            GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuffer)
            pixelBuffer.rewind()

            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            out.copyPixelsFromBuffer(pixelBuffer)
            out
        } catch (e: Exception) {
            Log.w(TAG, "EGL offscreen render unavailable, using software fallback", e)
            null
        } finally {
            if (texIds[0] != 0) runCatching { GLES20.glDeleteTextures(1, texIds, 0) }
            if (program != 0) runCatching { GLES20.glDeleteProgram(program) }
            if (display != EGL14.EGL_NO_DISPLAY) {
                runCatching {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                }
                if (surface != EGL14.EGL_NO_SURFACE) runCatching { EGL14.eglDestroySurface(display, surface) }
                if (context != EGL14.EGL_NO_CONTEXT) runCatching { EGL14.eglDestroyContext(display, context) }
                runCatching { EGL14.eglReleaseThread() }
            }
        }
    }

    private fun renderSoftwareFallback(input: Bitmap, uniforms: ResolvedUniforms): Bitmap {
        val output = Bitmap.createBitmap(input.width, input.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(uniforms))
        canvas.drawBitmap(input, 0f, 0f, paint)

        if (uniforms.vignette > 0.01f) {
            val radius = maxOf(input.width, input.height) * 0.72f
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    input.width / 2f,
                    input.height / 2f,
                    radius,
                    intArrayOf(Color.TRANSPARENT, Color.argb((uniforms.vignette * 180).toInt().coerceIn(0, 220), 0, 0, 0)),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, input.width.toFloat(), input.height.toFloat(), vigPaint)
        }
        return output
    }

    fun buildComposeColorMatrix(
        filter: FilterSpec,
        intensity: Float = filter.defaultIntensity,
    ): androidx.compose.ui.graphics.ColorMatrix {
        val uniforms = ResolvedUniforms.from(filter, intensity)
        val cm = buildColorMatrix(uniforms)
        return androidx.compose.ui.graphics.ColorMatrix(cm.array)
    }

    private fun buildColorMatrix(u: ResolvedUniforms): ColorMatrix {
        val matrix = ColorMatrix()
        val sat = ColorMatrix().apply {
            val effectiveSat = if (u.monochrome > 0.5f) 0f else (u.saturation + u.vibrance * 0.4f).coerceAtLeast(0f)
            setSaturation(effectiveSat)
        }
        matrix.postConcat(sat)

        val expScale = Math.pow(2.0, (u.exposure * 0.65).toDouble()).toFloat()
        val c = u.contrast * expScale
        val toneLift = u.brightness + u.fade * 0.12f + (u.shadows + u.blacks) * 0.08f + (u.highlights + u.whites) * 0.06f
        val t = (0.5f * (1f - u.contrast) + toneLift) * 255f
        val splitR = if (u.splitTealOrange > 0f) u.splitTealOrange * 0.08f else -u.splitTealOrange * 0.05f
        val splitG = if (u.splitTealOrange > 0f) u.splitTealOrange * 0.02f else u.splitTealOrange * 0.02f
        val splitB = if (u.splitTealOrange > 0f) -u.splitTealOrange * 0.04f else -u.splitTealOrange * 0.10f
        val rScale = (u.tintR + u.temperature * 0.12f + u.tintShift * 0.04f + splitR) * c
        val gScale = (u.tintG - u.tintShift * 0.08f + splitG) * c
        val bScale = (u.tintB - u.temperature * 0.12f + u.tintShift * 0.04f + splitB) * c

        val grade = ColorMatrix(
            floatArrayOf(
                rScale, 0f, 0f, 0f, t,
                0f, gScale, 0f, 0f, t,
                0f, 0f, bScale, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        matrix.postConcat(grade)

        // Infrared Aerochrome preview approximation (shifts green foliage toward pink/magenta)
        if (u.infrared > 0.01f) {
            val k = u.infrared.coerceIn(0f, 1f)
            val inv = 1f - k
            val irMatrix = ColorMatrix(
                floatArrayOf(
                    inv + k * 0.55f, k * 0.85f, k * -0.10f, 0f, 0f,
                    k * 0.12f, inv + k * 0.25f, k * 0.10f, 0f, 0f,
                    k * 0.18f, k * 0.45f, inv + k * 0.95f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            matrix.postConcat(irMatrix)
        }

        // Classic warm brown sepia matrix
        if (u.sepia > 0.01f) {
            val k = u.sepia.coerceIn(0f, 1f)
            val inv = 1f - k
            val sepiaMatrix = ColorMatrix(
                floatArrayOf(
                    inv + k * 0.393f, k * 0.769f, k * 0.189f, 0f, 0f,
                    k * 0.349f, inv + k * 0.686f, k * 0.168f, 0f, 0f,
                    k * 0.272f, k * 0.534f, inv + k * 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            matrix.postConcat(sepiaMatrix)
        }
        return matrix
    }

    private fun applyDesignAndExportOverlays(
        bitmap: Bitmap,
        frameStyle: PhotoFrameStyle,
        borderWidthFraction: Float,
        borderColorArgb: Long,
        dateStampStyle: DateStampStyle,
        editState: PhotoEditState,
    ): Bitmap {
        // 1. Draw Stickers, Text Overlays, and Date Stamp onto a mutable copy of the image
        val contentBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val contentCanvas = Canvas(contentBitmap)
        val w = contentBitmap.width.toFloat()
        val h = contentBitmap.height.toFloat()

        // Stickers
        editState.stickerOverlays.forEach { sticker ->
            val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sticker.colorArgb.toInt()
                textSize = (minOf(w, h) * 0.11f * sticker.scale).coerceIn(28f, 220f)
                textAlign = Paint.Align.CENTER
                setShadowLayer(8f, 0f, 2f, Color.argb(130, 0, 0, 0))
            }
            contentCanvas.drawText(
                sticker.symbol,
                w * sticker.xFraction.coerceIn(0.08f, 0.92f),
                h * sticker.yFraction.coerceIn(0.10f, 0.92f),
                stickerPaint,
            )
        }

        // Text overlays
        editState.textOverlays.forEach { overlay ->
            if (overlay.text.isNotBlank()) {
                val scaleFactor = minOf(w, h) / 400f
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = overlay.colorArgb.toInt()
                    textSize = (overlay.sizeSp * scaleFactor).coerceIn(20f, 140f)
                    typeface = if (overlay.isMonospace) {
                        Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    } else {
                        Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(8f, 0f, 3f, Color.argb(170, 0, 0, 0))
                }
                contentCanvas.drawText(
                    overlay.text,
                    w * overlay.xFraction.coerceIn(0.1f, 0.9f),
                    h * overlay.yFraction.coerceIn(0.1f, 0.94f),
                    textPaint,
                )
            }
        }

        // Date stamp
        if (dateStampStyle != DateStampStyle.NONE) {
            val (stampColor, shadowColor, dateStamp) = when (dateStampStyle) {
                DateStampStyle.RETRO_ORANGE -> Triple(
                    Color.parseColor("#FF9234"),
                    Color.parseColor("#CCFF5500"),
                    SimpleDateFormat("''yy  MM  dd", Locale.US).format(Date()),
                )
                DateStampStyle.CLASSIC_WHITE -> Triple(
                    Color.WHITE,
                    Color.argb(170, 0, 0, 0),
                    SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date()),
                )
                DateStampStyle.VHS_RED -> Triple(
                    Color.parseColor("#FF4B4B"),
                    Color.parseColor("#AAFF0000"),
                    "REC " + SimpleDateFormat("''yy.MM.dd", Locale.US).format(Date()),
                )
                DateStampStyle.MINIMAL_MONO -> Triple(
                    Color.parseColor("#E4E4EA"),
                    Color.argb(150, 0, 0, 0),
                    SimpleDateFormat("MMM dd yyyy", Locale.US).format(Date()),
                )
                DateStampStyle.NONE -> Triple(Color.TRANSPARENT, Color.TRANSPARENT, "")
            }
            val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = stampColor
                textSize = (minOf(w, h) * 0.044f).coerceIn(18f, 64f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                setShadowLayer(6f, 0f, 0f, shadowColor)
            }
            contentCanvas.drawText(
                dateStamp,
                w - stampPaint.measureText(dateStamp) - w * 0.045f,
                h - h * 0.045f,
                stampPaint,
            )
        }

        // 2. Apply Frame / Border if selected
        if (frameStyle == PhotoFrameStyle.NONE) return contentBitmap

        val sideBorder = (minOf(contentBitmap.width, contentBitmap.height) * borderWidthFraction.coerceIn(0.02f, 0.12f))
            .toInt()
            .coerceAtLeast(14)

        val framed = when (frameStyle) {
            PhotoFrameStyle.POLAROID -> {
                val topBorder = sideBorder
                val bottomBorder = (contentBitmap.height * 0.15f).toInt().coerceAtLeast(sideBorder * 2)
                val out = Bitmap.createBitmap(
                    contentBitmap.width + sideBorder * 2,
                    contentBitmap.height + topBorder + bottomBorder,
                    Bitmap.Config.ARGB_8888,
                )
                val c = Canvas(out)
                c.drawColor(Color.parseColor("#F5F2EB"))
                c.drawBitmap(contentBitmap, sideBorder.toFloat(), topBorder.toFloat(), null)
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#4A4754")
                    textSize = (bottomBorder * 0.28f).coerceIn(18f, 48f)
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val dateStr = SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date()) + " • VYBORA"
                c.drawText(dateStr, out.width / 2f, contentBitmap.height + topBorder + bottomBorder * 0.62f, labelPaint)
                out
            }

            PhotoFrameStyle.FILM_STRIP -> {
                val stripSide = (sideBorder * 1.45f).toInt().coerceAtLeast(24)
                val out = Bitmap.createBitmap(
                    contentBitmap.width + stripSide * 2,
                    contentBitmap.height + sideBorder * 2,
                    Bitmap.Config.ARGB_8888,
                )
                val c = Canvas(out)
                c.drawColor(Color.parseColor("#0D0D10"))
                c.drawBitmap(contentBitmap, stripSide.toFloat(), sideBorder.toFloat(), null)
                val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A2B34") }
                val holeW = stripSide * 0.46f
                val holeH = holeW * 1.35f
                val spacing = holeH * 1.65f
                var y = sideBorder.toFloat()
                while (y + holeH < out.height - sideBorder) {
                    val leftX = (stripSide - holeW) / 2f
                    val rightX = out.width - stripSide + (stripSide - holeW) / 2f
                    c.drawRoundRect(RectF(leftX, y, leftX + holeW, y + holeH), 4f, 4f, holePaint)
                    c.drawRoundRect(RectF(rightX, y, rightX + holeW, y + holeH), 4f, 4f, holePaint)
                    y += spacing
                }
                out
            }

            PhotoFrameStyle.DARK_GALLERY -> {
                val mat = (sideBorder * 1.35f).toInt()
                val out = Bitmap.createBitmap(
                    contentBitmap.width + mat * 2,
                    contentBitmap.height + mat * 2,
                    Bitmap.Config.ARGB_8888,
                )
                val c = Canvas(out)
                c.drawColor(Color.parseColor("#11131B"))
                val innerLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.parseColor("#3A3D52")
                    strokeWidth = 2f
                }
                c.drawBitmap(contentBitmap, mat.toFloat(), mat.toFloat(), null)
                c.drawRect(
                    mat.toFloat(),
                    mat.toFloat(),
                    (mat + contentBitmap.width).toFloat(),
                    (mat + contentBitmap.height).toFloat(),
                    innerLine,
                )
                out
            }

            PhotoFrameStyle.PURPLE_ACCENT -> {
                val out = Bitmap.createBitmap(
                    contentBitmap.width + sideBorder * 2,
                    contentBitmap.height + sideBorder * 2,
                    Bitmap.Config.ARGB_8888,
                )
                val c = Canvas(out)
                c.drawColor(Color.parseColor("#18132B"))
                c.drawBitmap(contentBitmap, sideBorder.toFloat(), sideBorder.toFloat(), null)
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.parseColor("#8B5CF6")
                    strokeWidth = (sideBorder * 0.24f).coerceAtLeast(3f)
                }
                c.drawRect(
                    sideBorder * 0.5f,
                    sideBorder * 0.5f,
                    out.width - sideBorder * 0.5f,
                    out.height - sideBorder * 0.5f,
                    accentPaint,
                )
                out
            }

            PhotoFrameStyle.CLASSIC_WHITE, PhotoFrameStyle.NONE -> {
                val out = Bitmap.createBitmap(
                    contentBitmap.width + sideBorder * 2,
                    contentBitmap.height + sideBorder * 2,
                    Bitmap.Config.ARGB_8888,
                )
                val c = Canvas(out)
                c.drawColor(borderColorArgb.toInt())
                c.drawBitmap(contentBitmap, sideBorder.toFloat(), sideBorder.toFloat(), null)
                out
            }
        }
        contentBitmap.recycle()
        return framed
    }
}
