package com.example.gpu

import android.opengl.GLES20
import android.util.Log
import com.example.data.model.AdjustmentParams
import com.example.data.model.FilterSpec
import com.example.data.model.HslBand
import com.example.data.model.LensEffect
import com.example.data.model.ShaderParams

private const val TAG = "VyboraGlShader"

data class ResolvedUniforms(
    val intensity: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val exposure: Float = 0f,
    val temperature: Float = 0f,
    val tintShift: Float = 0f,
    val vibrance: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val tintR: Float = 1f,
    val tintG: Float = 1f,
    val tintB: Float = 1f,
    val fade: Float = 0f,
    val grain: Float = 0f,
    val dust: Float = 0f,
    val scratches: Float = 0f,
    val vignette: Float = 0f,
    val bloom: Float = 0f,
    val clarity: Float = 0f,
    val blur: Float = 0f,
    val scanlines: Float = 0f,
    val chromatic: Float = 0f,
    val monochrome: Float = 0f,
    val glitch: Float = 0f,
    val mirror: Float = 0f,
    val lightLeak: Float = 0f,
    val sharpness: Float = 0f,
    val sepia: Float = 0f,
    val infrared: Float = 0f,
    val halation: Float = 0f,
    val splitTealOrange: Float = 0f,
    val lensType: Int = 0,
    val lensStrength: Float = 0f,
    // Packed 7 HSL bands * 3 floats (hue, sat, lum) = 21 floats
    val hslPacked: FloatArray = FloatArray(21),
    val hslActive: Boolean = false,
) {
    companion object {
        fun from(
            filter: FilterSpec,
            intensity: Float,
            adjustments: AdjustmentParams = AdjustmentParams(),
            lensEffect: LensEffect = LensEffect.NONE,
            lensStrength: Float = 0.65f,
            compareOriginal: Boolean = false,
        ): ResolvedUniforms {
            if (compareOriginal) {
                return ResolvedUniforms(intensity = 0f)
            }
            val s: ShaderParams = filter.shader
            val clampedIntensity = if (filter.id == "original") 0f else intensity.coerceIn(0f, 1f)
            val hasAdjustments = !adjustments.isNeutral
            val hasLens = lensEffect != LensEffect.NONE && lensStrength > 0.01f
            val effectiveMix = if (clampedIntensity == 0f && (hasAdjustments || hasLens)) 1f else clampedIntensity
            val fw = clampedIntensity

            val packedHsl = FloatArray(21)
            var anyHsl = false
            HslBand.entries.forEachIndexed { idx, band ->
                val shift = adjustments.hslShifts[band]
                if (shift != null && !shift.isNeutral) {
                    packedHsl[idx * 3] = shift.hue.coerceIn(-1f, 1f)
                    packedHsl[idx * 3 + 1] = shift.saturation.coerceIn(-1f, 1f)
                    packedHsl[idx * 3 + 2] = shift.luminance.coerceIn(-1f, 1f)
                    anyHsl = true
                }
            }

            return ResolvedUniforms(
                intensity = effectiveMix,
                brightness = (s.brightness * fw) + (adjustments.brightness * 0.35f),
                contrast = (1f + (s.contrast - 1f) * fw) * (1f + adjustments.contrast * 0.55f),
                saturation = (1f + (s.saturation - 1f) * fw) * (1f + adjustments.saturation * 0.85f).coerceAtLeast(0f),
                exposure = (s.exposure * fw) + (adjustments.exposure * 0.85f),
                temperature = (s.temperature * fw) + (adjustments.temperature * 0.55f),
                tintShift = (s.tintShift * fw) + (adjustments.tint * 0.55f),
                vibrance = (s.vibrance * fw) + (adjustments.vibrance * 0.75f),
                highlights = (s.highlights * fw) + (adjustments.highlights * 0.65f),
                shadows = (s.shadows * fw) + (adjustments.shadows * 0.65f),
                whites = (s.whites * fw) + (adjustments.whites * 0.5f),
                blacks = (s.blacks * fw) + (adjustments.blacks * 0.5f),
                tintR = 1f + (s.tintR - 1f) * fw,
                tintG = 1f + (s.tintG - 1f) * fw,
                tintB = 1f + (s.tintB - 1f) * fw,
                fade = (s.fade * fw + adjustments.fade * 0.35f).coerceIn(0f, 0.55f),
                grain = (s.grain * fw + adjustments.grain * 0.45f).coerceIn(0f, 0.75f),
                dust = (s.dust * fw + adjustments.dust).coerceIn(0f, 1f),
                scratches = (s.scratches * fw + adjustments.scratches).coerceIn(0f, 1f),
                vignette = (s.vignette * fw + adjustments.vignette * 0.85f).coerceIn(0f, 1f),
                bloom = (s.bloom * fw + adjustments.bloom * 0.75f).coerceIn(0f, 1f),
                clarity = (s.clarity * fw + adjustments.clarity * 0.7f).coerceIn(-1f, 1f),
                blur = (s.blur * fw + adjustments.blur).coerceIn(0f, 1f),
                scanlines = s.scanlines * fw,
                chromatic = s.chromatic * fw,
                monochrome = s.monochrome * fw,
                glitch = s.glitch * fw,
                mirror = if ((s.mirror > 0.5f && fw > 0.05f) || lensEffect == LensEffect.MIRROR) 1f else 0f,
                lightLeak = (s.lightLeak * fw + adjustments.lightLeak).coerceIn(0f, 1f),
                sharpness = (s.sharpness * fw + adjustments.sharpness * 0.8f).coerceIn(0f, 1f),
                sepia = (s.sepia * fw).coerceIn(0f, 1f),
                infrared = (s.infrared * fw).coerceIn(0f, 1f),
                halation = (s.halation * fw).coerceIn(0f, 1f),
                splitTealOrange = (s.splitTealOrange * fw).coerceIn(-1f, 1f),
                lensType = if (hasLens) lensEffect.shaderType else 0,
                lensStrength = if (hasLens) lensStrength.coerceIn(0f, 1f) else 0f,
                hslPacked = packedHsl,
                hslActive = anyHsl,
            )
        }
    }
}

object VyboraGlShader {

    const val VERTEX_SHADER = """
        attribute vec4 aPosition;
        attribute vec4 aTexCoord;
        uniform mat4 uTexMatrix;
        varying vec2 vTexCoord;
        void main() {
            gl_Position = aPosition;
            vTexCoord = (uTexMatrix * aTexCoord).xy;
        }
    """

    fun buildFragmentShader(externalOes: Boolean): String {
        val header = if (externalOes) {
            """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTexture;
            """
        } else {
            """
            precision mediump float;
            uniform sampler2D uTexture;
            """
        }

        return """
        $header
        varying vec2 vTexCoord;

        uniform float uIntensity;
        uniform float uBrightness;
        uniform float uContrast;
        uniform float uSaturation;
        uniform float uExposure;
        uniform float uTemperature;
        uniform float uTintShift;
        uniform float uVibrance;
        uniform float uHighlights;
        uniform float uShadows;
        uniform float uWhites;
        uniform float uBlacks;
        uniform vec3 uTint;
        uniform float uFade;
        uniform float uGrain;
        uniform float uDust;
        uniform float uScratches;
        uniform float uVignette;
        uniform float uBloom;
        uniform float uClarity;
        uniform float uBlur;
        uniform float uScanlines;
        uniform float uChromatic;
        uniform float uMono;
        uniform float uGlitch;
        uniform float uMirror;
        uniform float uLightLeak;
        uniform float uSharpness;
        uniform float uSepia;
        uniform float uInfrared;
        uniform float uHalation;
        uniform float uSplitTealOrange;
        uniform int uLensType;
        uniform float uLensStrength;
        uniform float uHslActive;
        uniform vec3 uHslBands[7];
        uniform float uTime;
        uniform vec2 uTexelSize;

        float rand(vec2 co) {
            return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
        }

        vec3 rgb2hsv(vec3 c) {
            vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
            vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
            vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
            float d = q.x - min(q.w, q.y);
            float e = 1.0e-10;
            return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
        }

        vec3 hsv2rgb(vec3 c) {
            vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
            vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
            return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
        }

        float hueWeight(float hDeg, float centerDeg, float widthDeg) {
            float diff = abs(hDeg - centerDeg);
            diff = min(diff, 360.0 - diff);
            return smoothstep(widthDeg, 0.0, diff);
        }

        void main() {
            vec2 uv = vTexCoord;
            vec4 rawColor = texture2D(uTexture, clamp(uv, 0.001, 0.999));
            if (uIntensity <= 0.001) {
                gl_FragColor = rawColor;
                return;
            }

            // 1. Lens optical UV effects (real GPU distortion)
            float extraPrismChromatic = 0.0;
            float tiltBlurFactor = 0.0;
            if (uLensType == 1 && uLensStrength > 0.01) {
                // Fisheye barrel distortion
                vec2 centered = uv - 0.5;
                float r = length(centered);
                float k = 0.85 * uLensStrength;
                float factor = 1.0 + k * r * r;
                uv = 0.5 + centered * factor / (1.0 + k * 0.35);
            } else if (uLensType == 2 && uLensStrength > 0.01) {
                // Prism split refraction
                extraPrismChromatic = 0.95 * uLensStrength;
            } else if (uLensType == 3 && uLensStrength > 0.01) {
                // Swirl vortex
                vec2 centered = uv - 0.5;
                float r = length(centered);
                float angle = (0.48 - r) * 3.8 * uLensStrength * step(r, 0.48);
                float s = sin(angle);
                float c = cos(angle);
                uv = 0.5 + vec2(centered.x * c - centered.y * s, centered.x * s + centered.y * c);
            } else if (uLensType == 5 && uLensStrength > 0.01) {
                // Wave fluid ripple
                uv.x += sin(uv.y * 18.0 + uTime * 2.5) * 0.022 * uLensStrength;
                uv.y += cos(uv.x * 16.0 + uTime * 2.0) * 0.016 * uLensStrength;
            } else if (uLensType == 6 && uLensStrength > 0.01) {
                // Funhouse stretch/pinch
                vec2 centered = uv - 0.5;
                float pinch = 1.0 - 0.48 * uLensStrength * exp(-dot(centered, centered) * 6.5);
                uv = 0.5 + vec2(centered.x * pinch, centered.y / max(0.55, pinch));
            } else if (uLensType == 7 && uLensStrength > 0.01) {
                // Tilt-Shift selective focus band
                float distBand = abs(uv.y - 0.5);
                tiltBlurFactor = smoothstep(0.14, 0.45, distBand) * uLensStrength;
            }

            // 2. Bilateral mirror symmetry
            if (uMirror > 0.5 && uv.x > 0.5) {
                uv.x = 1.0 - uv.x;
            }

            // 3. VHS horizontal glitch jitter
            if (uGlitch > 0.01) {
                float band = floor(uv.y * 28.0 + uTime * 3.0);
                float jitter = (rand(vec2(band, floor(uTime * 12.0))) - 0.5) * 0.035 * uGlitch;
                float spike = step(0.84, rand(vec2(band * 1.7, floor(uTime * 8.0))));
                uv.x = fract(uv.x + jitter * spike);
            }

            // 4. Base sample & Chromatic / Prism Split
            vec3 color;
            float totalChromatic = max(uChromatic, extraPrismChromatic);
            if (totalChromatic > 0.01) {
                vec2 shift = vec2(0.0075 * totalChromatic, 0.0022 * totalChromatic);
                float r = texture2D(uTexture, clamp(uv + shift, 0.001, 0.999)).r;
                float g = texture2D(uTexture, clamp(uv, 0.001, 0.999)).g;
                float b = texture2D(uTexture, clamp(uv - shift, 0.001, 0.999)).b;
                color = vec3(r, g, b);
                if (uLensType == 2 && uLensStrength > 0.01) {
                    vec3 prismGhost = texture2D(uTexture, clamp(uv + vec2(0.045 * uLensStrength, -0.02 * uLensStrength), 0.001, 0.999)).rgb;
                    color = mix(color, max(color, prismGhost), 0.32 * uLensStrength);
                }
            } else {
                color = texture2D(uTexture, clamp(uv, 0.001, 0.999)).rgb;
            }

            // 5. Gaussian Blur / Tilt-Shift Blur
            float effectiveBlur = max(uBlur, tiltBlurFactor);
            if (effectiveBlur > 0.01) {
                vec2 bStep = uTexelSize * (1.5 + effectiveBlur * 7.5);
                vec3 acc = color * 0.20;
                acc += texture2D(uTexture, clamp(uv + vec2(bStep.x, 0.0), 0.001, 0.999)).rgb * 0.12;
                acc += texture2D(uTexture, clamp(uv - vec2(bStep.x, 0.0), 0.001, 0.999)).rgb * 0.12;
                acc += texture2D(uTexture, clamp(uv + vec2(0.0, bStep.y), 0.001, 0.999)).rgb * 0.12;
                acc += texture2D(uTexture, clamp(uv - vec2(0.0, bStep.y), 0.001, 0.999)).rgb * 0.12;
                acc += texture2D(uTexture, clamp(uv + vec2(bStep.x, bStep.y), 0.001, 0.999)).rgb * 0.08;
                acc += texture2D(uTexture, clamp(uv + vec2(-bStep.x, bStep.y), 0.001, 0.999)).rgb * 0.08;
                acc += texture2D(uTexture, clamp(uv + vec2(bStep.x, -bStep.y), 0.001, 0.999)).rgb * 0.08;
                acc += texture2D(uTexture, clamp(uv + vec2(-bStep.x, -bStep.y), 0.001, 0.999)).rgb * 0.08;
                color = mix(color, acc, clamp(effectiveBlur, 0.0, 1.0));
            }

            // 6. Sharpness & Clarity (Unsharp Mask + Midtone Local Contrast)
            if (uSharpness > 0.01 || abs(uClarity) > 0.01) {
                vec2 stepSz = uTexelSize * (abs(uClarity) > 0.01 ? 2.5 : 1.0);
                vec3 localBlur = (
                    texture2D(uTexture, clamp(uv + vec2(stepSz.x, 0.0), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv - vec2(stepSz.x, 0.0), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv + vec2(0.0, stepSz.y), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv - vec2(0.0, stepSz.y), 0.001, 0.999)).rgb
                ) * 0.25;
                if (uSharpness > 0.01) {
                    color = color + (color - localBlur) * (uSharpness * 1.15);
                }
                if (abs(uClarity) > 0.01) {
                    float midMask = 1.0 - abs(dot(color, vec3(0.299, 0.587, 0.114)) - 0.5) * 2.0;
                    color = color + (color - localBlur) * (uClarity * 0.95 * max(0.2, midMask));
                }
            }

            // 7. Dreamy highlight bloom
            if (uBloom > 0.01) {
                vec2 bOff = uTexelSize * 5.0;
                vec3 glow = (
                    texture2D(uTexture, clamp(uv + vec2(bOff.x, bOff.y), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv + vec2(-bOff.x, bOff.y), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv + vec2(bOff.x, -bOff.y), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv + vec2(-bOff.x, -bOff.y), 0.001, 0.999)).rgb
                ) * 0.25;
                float luma = dot(glow, vec3(0.299, 0.587, 0.114));
                color = mix(color, max(color, glow * 1.18), smoothstep(0.45, 0.95, luma) * uBloom);
            }

            // 7b. Film Halation (red-orange highlight bleed) & Anamorphic horizontal streak
            if (uHalation > 0.01) {
                vec2 hOff = uTexelSize * 8.5;
                vec3 hGlow = (
                    texture2D(uTexture, clamp(uv + vec2(hOff.x, 0.0), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv - vec2(hOff.x, 0.0), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv + vec2(0.0, hOff.y), 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv - vec2(0.0, hOff.y), 0.001, 0.999)).rgb
                ) * 0.25;
                float hLuma = dot(hGlow, vec3(0.299, 0.587, 0.114));
                float hMask = smoothstep(0.58, 0.96, hLuma);
                color += vec3(1.0, 0.26, 0.08) * hMask * (uHalation * 0.45);
            }
            if (uSplitTealOrange < -0.05) {
                float streakStrength = -uSplitTealOrange;
                vec2 sOff = vec2(uTexelSize.x * 16.0, 0.0);
                vec3 hStreak = (
                    texture2D(uTexture, clamp(uv + sOff, 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv - sOff, 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv + sOff * 2.0, 0.001, 0.999)).rgb +
                    texture2D(uTexture, clamp(uv - sOff * 2.0, 0.001, 0.999)).rgb
                ) * 0.25;
                float sLuma = dot(hStreak, vec3(0.299, 0.587, 0.114));
                float sMask = smoothstep(0.68, 0.98, sLuma);
                color += vec3(0.18, 0.72, 1.0) * sMask * (streakStrength * 0.34);
            }

            // 8. Light: Exposure, Brightness, Highlights, Shadows, Whites, Blacks
            color *= pow(2.0, uExposure * 0.85);
            color += vec3(uBrightness);
            float lumaTone = clamp(dot(color, vec3(0.299, 0.587, 0.114)), 0.0, 1.0);
            if (abs(uShadows) > 0.005) {
                float shadowMask = pow(1.0 - lumaTone, 2.0);
                color += vec3(uShadows * 0.35 * shadowMask);
            }
            if (abs(uHighlights) > 0.005) {
                float highMask = pow(lumaTone, 2.0);
                color += vec3(uHighlights * 0.35 * highMask);
            }
            if (abs(uWhites) > 0.005) {
                float whiteMask = smoothstep(0.55, 1.0, lumaTone);
                color += vec3(uWhites * 0.32 * whiteMask);
            }
            if (abs(uBlacks) > 0.005) {
                float blackMask = 1.0 - smoothstep(0.0, 0.45, lumaTone);
                color += vec3(uBlacks * 0.32 * blackMask);
            }

            // 9. Color: Temperature, Green-Magenta Tint, RGB Filter Tint
            color.r += uTemperature * 0.11;
            color.b -= uTemperature * 0.11;
            color.g -= uTintShift * 0.09;
            color.r += uTintShift * 0.045;
            color.b += uTintShift * 0.045;
            color *= uTint;

            // 10. Contrast
            color = (color - 0.5) * uContrast + 0.5;

            // 11. Vibrance & Saturation
            color = clamp(color, 0.0, 1.0);
            float lum = dot(color, vec3(0.299, 0.587, 0.114));
            if (abs(uVibrance) > 0.005) {
                float mx = max(color.r, max(color.g, color.b));
                float mn = min(color.r, min(color.g, color.b));
                float satEst = mx - mn;
                float vibAmount = uVibrance * (1.0 - satEst);
                color = mix(vec3(lum), color, 1.0 + vibAmount);
            }
            color = mix(vec3(lum), color, uSaturation);

            // 12. 7-Band HSL Controls
            if (uHslActive > 0.5) {
                vec3 hsv = rgb2hsv(clamp(color, 0.0, 1.0));
                float hDeg = hsv.x * 360.0;
                float w0 = hueWeight(hDeg, 0.0, 32.0);
                float w1 = hueWeight(hDeg, 30.0, 30.0);
                float w2 = hueWeight(hDeg, 60.0, 35.0);
                float w3 = hueWeight(hDeg, 120.0, 50.0);
                float w4 = hueWeight(hDeg, 185.0, 42.0);
                float w5 = hueWeight(hDeg, 230.0, 42.0);
                float w6 = hueWeight(hDeg, 285.0, 50.0);
                vec3 delta =
                    uHslBands[0] * w0 + uHslBands[1] * w1 + uHslBands[2] * w2 +
                    uHslBands[3] * w3 + uHslBands[4] * w4 + uHslBands[5] * w5 +
                    uHslBands[6] * w6;
                hsv.x = fract(hsv.x + delta.x * (30.0 / 360.0));
                hsv.y = clamp(hsv.y * (1.0 + delta.y * 0.85), 0.0, 1.0);
                hsv.z = clamp(hsv.z + delta.z * 0.30, 0.0, 1.0);
                color = hsv2rgb(hsv);
            }

            // 12b. Cinema Split-Toning (Teal & Orange / Anamorphic Midnight-Neon)
            if (abs(uSplitTealOrange) > 0.005) {
                float toneL = clamp(dot(color, vec3(0.299, 0.587, 0.114)), 0.0, 1.0);
                float shMask = pow(1.0 - toneL, 1.7);
                float hiMask = pow(toneL, 1.45);
                if (uSplitTealOrange > 0.0) {
                    color += vec3(-0.10, 0.06, 0.12) * shMask * uSplitTealOrange;
                    color += vec3(0.14, 0.05, -0.10) * hiMask * uSplitTealOrange;
                } else {
                    float nightAmt = -uSplitTealOrange;
                    color += vec3(-0.07, -0.01, 0.14) * shMask * nightAmt;
                    color += vec3(0.13, -0.02, 0.11) * hiMask * nightAmt;
                }
                color = clamp(color, 0.0, 1.0);
            }

            // 12c. Infrared Aerochrome (shifts natural greens to vivid pink/magenta, deepens blue skies)
            if (uInfrared > 0.005) {
                vec3 irHsv = rgb2hsv(clamp(color, 0.0, 1.0));
                float irDeg = irHsv.x * 360.0;
                float greenMask = hueWeight(irDeg, 118.0, 58.0) * smoothstep(0.10, 0.35, irHsv.y);
                float blueMask = hueWeight(irDeg, 222.0, 48.0) * smoothstep(0.12, 0.40, irHsv.y);
                vec3 aeroHsv = irHsv;
                aeroHsv.x = mix(aeroHsv.x, 332.0 / 360.0, greenMask);
                aeroHsv.y = clamp(aeroHsv.y + greenMask * 0.28 + blueMask * 0.18, 0.0, 1.0);
                aeroHsv.z = clamp(aeroHsv.z + greenMask * 0.06 - blueMask * 0.16, 0.0, 1.0);
                vec3 aeroRgb = hsv2rgb(aeroHsv);
                color = mix(color, aeroRgb, uInfrared);
            }

            // 13. Faded film lifted blacks
            if (uFade > 0.001) {
                color = mix(color, vec3(0.11, 0.10, 0.13) + color * 0.88, uFade);
            }

            // 14. Monochrome silver film
            if (uMono > 0.001) {
                float bw = dot(color, vec3(0.32, 0.58, 0.10));
                color = mix(color, vec3(bw), uMono);
            }

            // 14b. Classic Warm Sepia Antique Tone
            if (uSepia > 0.001) {
                vec3 sep = vec3(
                    dot(color, vec3(0.393, 0.769, 0.189)),
                    dot(color, vec3(0.349, 0.686, 0.168)),
                    dot(color, vec3(0.272, 0.534, 0.131))
                );
                color = mix(color, clamp(sep, 0.0, 1.0), uSepia);
            }

            // 15. Warm anamorphic edge light leak
            if (uLightLeak > 0.01) {
                float leakMask = smoothstep(0.55, 0.0, length(uv - vec2(0.08, 0.25)));
                float leakMask2 = smoothstep(0.45, 0.0, length(uv - vec2(0.95, 0.82)));
                vec3 leakColor = vec3(1.0, 0.42, 0.18) * leakMask + vec3(0.65, 0.22, 0.95) * leakMask2 * 0.6;
                color += leakColor * (0.42 * uLightLeak);
            }

            // 16. Film Dust & Vertical Scratches
            if (uDust > 0.01) {
                vec2 cell = floor(uv * 110.0);
                float speck = step(0.996 - uDust * 0.004, rand(cell + vec2(3.1, 7.7)));
                color = mix(color, vec3(0.94, 0.91, 0.85), speck * uDust * 0.72);
            }
            if (uScratches > 0.01) {
                float colId = floor(uv.x * 260.0);
                float lineHash = rand(vec2(colId, 11.4));
                float hasLine = step(0.985 - uScratches * 0.012, lineHash);
                float seg = smoothstep(0.2, 0.8, sin(uv.y * 9.0 + colId));
                color = mix(color, vec3(0.95, 0.93, 0.88), hasLine * seg * uScratches * 0.45);
            }

            // 17. VHS scanlines
            if (uScanlines > 0.01) {
                float scan = sin(uv.y * 540.0) * 0.5 + 0.5;
                color *= 1.0 - (0.20 * uScanlines * scan);
            }

            // 18. Organic film grain
            if (uGrain > 0.005) {
                float n = (rand(uv * 320.0 + vec2(fract(uTime) * 19.0, fract(uTime * 1.7) * 31.0)) - 0.5);
                color += vec3(n * uGrain * 0.42);
            }

            // 19. Radial cinema vignette
            if (uVignette > 0.01) {
                float dist = distance(uv, vec2(0.5, 0.5));
                float vig = smoothstep(0.88, 0.28, dist);
                color *= mix(1.0, vig, uVignette);
            }

            color = clamp(color, 0.0, 1.0);
            gl_FragColor = vec4(color, 1.0);
        }
        """.trimIndent()
    }

    fun compileProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        if (vertexShader == 0 || fragmentShader == 0) return 0

        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] != GLES20.GL_TRUE) {
            Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return 0
        }
        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)
        return program
    }

    private fun loadShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader compile error ($type): ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    fun applyUniforms(
        program: Int,
        uniforms: ResolvedUniforms,
        timeSeconds: Float,
        width: Int,
        height: Int,
    ) {
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uIntensity"), uniforms.intensity)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBrightness"), uniforms.brightness)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uContrast"), uniforms.contrast)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSaturation"), uniforms.saturation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uExposure"), uniforms.exposure)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTemperature"), uniforms.temperature)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTintShift"), uniforms.tintShift)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVibrance"), uniforms.vibrance)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHighlights"), uniforms.highlights)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uShadows"), uniforms.shadows)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uWhites"), uniforms.whites)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBlacks"), uniforms.blacks)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(program, "uTint"), uniforms.tintR, uniforms.tintG, uniforms.tintB)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFade"), uniforms.fade)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uGrain"), uniforms.grain)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uDust"), uniforms.dust)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uScratches"), uniforms.scratches)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVignette"), uniforms.vignette)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBloom"), uniforms.bloom)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uClarity"), uniforms.clarity)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBlur"), uniforms.blur)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uScanlines"), uniforms.scanlines)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uChromatic"), uniforms.chromatic)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMono"), uniforms.monochrome)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uGlitch"), uniforms.glitch)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uMirror"), uniforms.mirror)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uLightLeak"), uniforms.lightLeak)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSharpness"), uniforms.sharpness)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSepia"), uniforms.sepia)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uInfrared"), uniforms.infrared)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHalation"), uniforms.halation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSplitTealOrange"), uniforms.splitTealOrange)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uLensType"), uniforms.lensType)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uLensStrength"), uniforms.lensStrength)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHslActive"), if (uniforms.hslActive) 1f else 0f)
        val hslLoc = GLES20.glGetUniformLocation(program, "uHslBands")
        if (hslLoc >= 0) {
            GLES20.glUniform3fv(hslLoc, 7, uniforms.hslPacked, 0)
        }
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), timeSeconds)
        GLES20.glUniform2f(
            GLES20.glGetUniformLocation(program, "uTexelSize"),
            1f / width.coerceAtLeast(1).toFloat(),
            1f / height.coerceAtLeast(1).toFloat(),
        )
    }
}
