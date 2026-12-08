package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.model.FilterCatalog
import com.example.media.MediaStoreHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiStudioRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L
private const val MIN_REQUEST_INTERVAL_MS = 3_500L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AiVisionMode(val label: String, val subtitle: String) {
    SUGGEST_FILTERS("Suggest Filters", "Match your scene to VYBORA filters"),
    UNDERSTAND_PHOTO("Understand Photo", "Scene, lighting & editing breakdown"),
    GENERATE_CAPTIONS("Generate Captions", "Social-ready caption ideas"),
    SUGGEST_MOOD("Visual Mood", "Color palette & aesthetic direction"),
}

enum class AiImagePreset(val label: String, val instruction: String) {
    ENHANCE(
        "AI Enhance",
        "Professionally enhance lighting, dynamic range, clarity, and natural skin tones while preserving the subject and composition faithfully.",
    ),
    CINEMA_TRANSFORM(
        "Cinematic Glow",
        "Transform this photograph into an atmospheric anamorphic cinema still with rich teal shadows, warm amber practical lights, and subtle 35mm film halation.",
    ),
    ANALOG_FILM(
        "90s Analog",
        "Restyle this photo to look shot on nostalgic 1990s medium-format analog film with soft pastel highlights, organic film grain, and timeless warmth.",
    ),
    CYBER_NEON(
        "Neon Violet",
        "Apply an editorial cyberpunk night aesthetic with crisp violet and cyan rim highlights, glossy reflections, and dramatic dark contrast.",
    ),
    DREAMY_EDITORIAL(
        "Dreamy Editorial",
        "Apply a soft high-fashion twilight editorial mood with gentle highlight bloom, romantic mist, and refined color grading.",
    ),
}

enum class AiAspectOption(val label: String, val aspectRatio: AspectRatio?) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1),
    PORTRAIT("3:4", AspectRatio.PORTRAIT_3x4),
    STORY("9:16", AspectRatio.PORTRAIT_9x16),
    LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9),
}

data class AiFilterSuggestionItem(
    val filterId: String,
    val filterName: String,
    val recommendedIntensity: Int,
    val reason: String,
)

data class AiVisionInsightResult(
    val mode: AiVisionMode,
    val headline: String,
    val summary: String,
    val highlights: List<String>,
    val suggestedFilters: List<AiFilterSuggestionItem> = emptyList(),
)

/**
 * Firebase AI Logic repository for VYBORA AI Studio.
 * Uses App Check attestation (zero API keys embedded in APK).
 */
class AiStudioRepository(private val context: Context) {

    private var lastRequestTimestampMs: Long = 0L

    private val availableFilterIds: List<String> = FilterCatalog.filters
        .filter { it.id != "original" }
        .map { it.id }

    private val insightSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "headline" to Schema.string(description = "Short punchy title for the analysis"),
                "summary" to Schema.string(description = "2-3 sentence helpful creative insight"),
                "highlights" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 4 concise bullet items (captions, tips, or mood cues)",
                ),
                "recommendedFilters" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "filterId" to Schema.enumeration(
                                values = availableFilterIds,
                                description = "Exact VYBORA filter ID from the allowed list",
                            ),
                            "intensity" to Schema.integer(description = "Recommended intensity 40 to 100"),
                            "reason" to Schema.string(description = "Short explanation why this filter fits"),
                        ),
                    ),
                    description = "Up to 3 recommended VYBORA filters",
                ),
            ),
            optionalProperties = listOf("recommendedFilters"),
        )
    }

    private fun visionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = insightSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryVisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = visionConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackVisionModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = visionConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun createImageModel(aspectOption: AiAspectOption?): GenerativeModel {
        val cfg = if (aspectOption?.aspectRatio != null) {
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectOption.aspectRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        } else {
            generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        }
        return Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = cfg,
        )
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun checkRateLimitAndNetwork() {
        if (!isOnline()) {
            throw IllegalStateException("You are offline. Core camera and local editing still work, but AI Studio requires an internet connection.")
        }
        val now = System.currentTimeMillis()
        val elapsed = now - lastRequestTimestampMs
        if (elapsed in 0 until MIN_REQUEST_INTERVAL_MS) {
            val waitSec = ((MIN_REQUEST_INTERVAL_MS - elapsed) / 1000L) + 1L
            throw IllegalStateException("Please wait ${waitSec}s before sending another AI request.")
        }
        lastRequestTimestampMs = now
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryVisionModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackVisionModel) }
    }

    suspend fun analyzePhoto(
        sourceBitmap: Bitmap?,
        userNote: String,
        mode: AiVisionMode,
    ): AiVisionInsightResult {
        checkRateLimitAndNetwork()

        val cleanBitmap = sourceBitmap?.let { MediaStoreHelper.prepareBitmapForAiUpload(it) }
        val filterGlossary = FilterCatalog.filters
            .filter { it.id != "original" }
            .joinToString("\n") { "- ${it.id} (${it.name}): ${it.description}" }

        val taskDirective = when (mode) {
            AiVisionMode.SUGGEST_FILTERS ->
                "Analyze the scene lighting, colors, and subject. Recommend 3 ideal VYBORA filters from the catalog with intensity (40-100) and concise reasons."
            AiVisionMode.UNDERSTAND_PHOTO ->
                "Describe the visible scene, lighting mood, composition strengths, and 3 practical photo editing tips (contrast, warmth, crop, or filter). Also suggest 2 matching VYBORA filters."
            AiVisionMode.GENERATE_CAPTIONS ->
                "Write 4 creative, natural, short social media captions tailored to this photo in the highlights array (varied tones: poetic, minimal, bold, nostalgic). Also suggest 1 matching VYBORA filter."
            AiVisionMode.SUGGEST_MOOD ->
                "Suggest a cohesive visual mood direction (e.g., Midnight Neon, Warm 35mm Nostalgia, Soft Twilight) with color story notes in highlights and 2 matching VYBORA filters."
        }

        val promptText = buildString {
            appendLine("You are VYBORA AI Creative Director.")
            appendLine(taskDirective)
            if (userNote.isNotBlank()) {
                appendLine("User creative context: $userNote")
            }
            appendLine("Available VYBORA filters:")
            appendLine(filterGlossary)
            appendLine("Respond strictly matching the requested JSON schema.")
        }

        val inputContent = content {
            if (cleanBitmap != null) {
                image(cleanBitmap)
            }
            text(promptText)
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }

        val json = JSONObject(rawJson)
        val headline = json.optString("headline", mode.label)
        val summary = json.optString("summary", "")
        val highlightsArr = json.optJSONArray("highlights")
        val highlights = buildList {
            if (highlightsArr != null) {
                for (i in 0 until highlightsArr.length()) {
                    val item = highlightsArr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        val filtersArr = json.optJSONArray("recommendedFilters")
        val suggestedFilters = buildList {
            if (filtersArr != null) {
                for (i in 0 until filtersArr.length()) {
                    val obj = filtersArr.optJSONObject(i) ?: continue
                    val id = obj.optString("filterId")
                    val spec = FilterCatalog.byId(id)
                    if (spec.id != "original") {
                        add(
                            AiFilterSuggestionItem(
                                filterId = spec.id,
                                filterName = spec.name,
                                recommendedIntensity = obj.optInt("intensity", 80).coerceIn(30, 100),
                                reason = obj.optString("reason", spec.description),
                            ),
                        )
                    }
                }
            }
        }

        return AiVisionInsightResult(
            mode = mode,
            headline = headline,
            summary = summary,
            highlights = highlights,
            suggestedFilters = suggestedFilters,
        )
    }

    /**
     * Generates or transforms/edits an image via Firebase AI Logic (gemini-nano-banana-2.1).
     * Never falls back to mock/procedural images on error.
     */
    suspend fun generateOrTransformImage(
        sourceBitmap: Bitmap?,
        promptInstruction: String,
        aspectOption: AiAspectOption = AiAspectOption.SQUARE,
    ): Bitmap {
        checkRateLimitAndNetwork()
        val trimmed = promptInstruction.trim()
        require(trimmed.isNotEmpty()) { "Enter a creative prompt or select a transformation style." }

        val cleanBitmap = sourceBitmap?.let { MediaStoreHelper.prepareBitmapForAiUpload(it) }
        val model = createImageModel(if (cleanBitmap == null) aspectOption else null)

        val response = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            if (cleanBitmap != null) {
                model.generateContent(
                    content {
                        image(cleanBitmap)
                        text(trimmed)
                    },
                )
            } else {
                model.generateContent(trimmed)
            }
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("No image was returned by Gemini. Try rephrasing your prompt.")
    }
}
