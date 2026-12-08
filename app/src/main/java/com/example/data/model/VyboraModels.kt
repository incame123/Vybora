package com.example.data.model

import androidx.annotation.DrawableRes

enum class FilterCategory(val label: String) {
    ALL("All"),
    VINTAGE_FILM("Vintage Film"),
    KODAK_INSPIRED("Kodak-inspired"),
    FUJI_INSPIRED("Fuji-inspired"),
    CINEMATIC("Cinematic"),
    FLASH_DISPOSABLE("Flash & Disposable"),
    PORTRAIT("Portrait"),
    AESTHETIC("Aesthetic"),
    MONOCHROME("Monochrome"),
    SUMMER_TRAVEL("Summer & Travel"),
    NIGHT("Night"),
    VHS_Y2K("VHS & Y2K"),
}

enum class EffectCompatibility(val badge: String) {
    LIVE_AND_EXPORT("Live + Export"),
    POST_PROCESS_ONLY("Post-Process"),
}

enum class LensEffect(
    val id: String,
    val label: String,
    val shortDesc: String,
    val shaderType: Int,
    val defaultStrength: Float = 0.65f,
    val isPremium: Boolean = false,
) {
    NONE("none", "No Lens", "Clean natural perspective", 0, 0f, isPremium = false),
    FISHEYE("fisheye", "Fisheye", "Wide spherical barrel curve", 1, 0.65f, isPremium = false),
    MIRROR("mirror", "Mirror", "Bilateral horizontal symmetry", 4, 1.0f, isPremium = false),
    PRISM("prism", "Prism", "Split light crystal refraction", 2, 0.70f, isPremium = true),
    SWIRL("swirl", "Swirl", "Vortex radial optical twist", 3, 0.55f, isPremium = false),
    WAVE("wave", "Wave", "Fluid water-ripple distortion", 5, 0.60f, isPremium = false),
    FUNHOUSE("funhouse", "Funhouse", "Playful curved stretch warp", 6, 0.65f, isPremium = false),
    TILT("tilt", "Tilt-Shift", "Miniature selective focus band", 7, 0.75f, isPremium = true);

    val unlockKey: String get() = "lens:$id"

    companion object {
        fun byId(id: String): LensEffect = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class ShaderParams(
    val brightness: Float = 0f,      // -0.4..0.4
    val contrast: Float = 1.0f,      // 0.5..1.8
    val saturation: Float = 1.0f,    // 0.0..2.0
    val exposure: Float = 0f,        // -1.0..1.0
    val temperature: Float = 0f,     // -1.0 (cool) .. 1.0 (warm)
    val tintShift: Float = 0f,       // -1.0 (green) .. 1.0 (magenta)
    val vibrance: Float = 0f,        // -1.0..1.0
    val highlights: Float = 0f,      // -1.0..1.0
    val shadows: Float = 0f,         // -1.0..1.0
    val whites: Float = 0f,          // -1.0..1.0
    val blacks: Float = 0f,          // -1.0..1.0
    val tintR: Float = 1.0f,
    val tintG: Float = 1.0f,
    val tintB: Float = 1.0f,
    val fade: Float = 0f,            // 0..0.35 lifted blacks
    val grain: Float = 0f,           // 0..0.4
    val dust: Float = 0f,            // 0..1.0
    val scratches: Float = 0f,       // 0..1.0
    val vignette: Float = 0f,        // 0..0.8
    val bloom: Float = 0f,           // 0..0.7
    val clarity: Float = 0f,         // -1.0..1.0
    val blur: Float = 0f,            // 0..1.0
    val scanlines: Float = 0f,       // 0..1.0
    val chromatic: Float = 0f,       // 0..1.0
    val monochrome: Float = 0f,      // 0..1.0
    val glitch: Float = 0f,          // 0..1.0
    val mirror: Float = 0f,          // 0 or 1
    val lightLeak: Float = 0f,       // 0..1.0
    val sharpness: Float = 0f,       // 0..1.0
    val sepia: Float = 0f,           // 0..1.0 warm brown-monochrome antique tone
    val infrared: Float = 0f,        // 0..1.0 Aerochrome green-to-magenta shift + deep blue sky
    val halation: Float = 0f,        // 0..1.0 reddish-orange film highlight halation glow
    val splitTealOrange: Float = 0f, // -1.0 (midnight/neon) .. 1.0 (teal shadows / amber highlights)
    val polaroidFrame: Boolean = false,
    val retroTimestamp: Boolean = false,
)

data class FilterSpec(
    val id: String,
    val name: String,
    val category: FilterCategory,
    val packId: String,
    val description: String,
    val defaultIntensity: Float = 0.85f,
    val isPremium: Boolean = false,
    val isTrending: Boolean = false,
    val isWeeklyFeatured: Boolean = false,
    val compatibility: EffectCompatibility = EffectCompatibility.LIVE_AND_EXPORT,
    @DrawableRes val previewRes: Int,
    val shader: ShaderParams = ShaderParams(),
)

data class VintageCameraProfile(
    val id: String,
    val name: String,
    val subtitle: String,
    val styleTag: String,
    val filterId: String,
    val defaultIntensity: Float = 0.90f,
    val dateStampEnabled: Boolean = false,
    val isPremium: Boolean = false,
    @DrawableRes val previewRes: Int,
    val shader: ShaderParams,
) {
    val unlockKey: String get() = "camera:$id"

    fun toFilterSpec(): FilterSpec = FilterSpec(
        id = filterId,
        name = name,
        category = FilterCategory.VINTAGE_FILM,
        packId = "pack_vintage_cameras",
        description = subtitle,
        defaultIntensity = defaultIntensity,
        isPremium = isPremium,
        previewRes = previewRes,
        shader = shader.copy(retroTimestamp = dateStampEnabled || shader.retroTimestamp),
    )
}

data class FilterPack(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: FilterCategory,
    val isPremium: Boolean,
    val isWeeklyFeatured: Boolean = false,
    val sizeLabel: String,
    @DrawableRes val coverRes: Int,
)

enum class HslBand(val label: String, val centerHueDeg: Float, val swatchColor: Long) {
    RED("Red", 0f, 0xFFEF4444),
    ORANGE("Orange", 30f, 0xFFF97316),
    YELLOW("Yellow", 60f, 0xFFEAB308),
    GREEN("Green", 120f, 0xFF22C55E),
    CYAN("Cyan", 185f, 0xFF06B6D4),
    BLUE("Blue", 230f, 0xFF3B82F6),
    PURPLE("Purple", 285f, 0xFFA855F7),
}

data class HslShift(
    val hue: Float = 0f,        // -1f..1f (maps to -30..+30 deg)
    val saturation: Float = 0f, // -1f..1f
    val luminance: Float = 0f,  // -1f..1f
) {
    val isNeutral: Boolean get() = hue == 0f && saturation == 0f && luminance == 0f
}

data class AdjustmentParams(
    // Light
    val brightness: Float = 0f,   // -1f..1f
    val exposure: Float = 0f,     // -1f..1f
    val contrast: Float = 0f,     // -1f..1f
    val highlights: Float = 0f,   // -1f..1f
    val shadows: Float = 0f,      // -1f..1f
    val whites: Float = 0f,       // -1f..1f
    val blacks: Float = 0f,       // -1f..1f
    // Color
    val saturation: Float = 0f,   // -1f..1f
    val temperature: Float = 0f,  // -1f..1f
    val tint: Float = 0f,         // -1f..1f (green..magenta)
    val vibrance: Float = 0f,     // -1f..1f
    val hslShifts: Map<HslBand, HslShift> = emptyMap(),
    // Detail
    val sharpness: Float = 0f,    // 0f..1f
    val clarity: Float = 0f,      // -1f..1f
    val blur: Float = 0f,         // 0f..1f
    val vignette: Float = 0f,     // 0f..1f
    // Film FX
    val grain: Float = 0f,        // 0f..1f
    val dust: Float = 0f,         // 0f..1f
    val scratches: Float = 0f,    // 0f..1f
    val lightLeak: Float = 0f,    // 0f..1f
    val bloom: Float = 0f,        // 0f..1f
    val fade: Float = 0f,         // 0f..1f
) {
    val isNeutral: Boolean
        get() = brightness == 0f && exposure == 0f && contrast == 0f &&
            highlights == 0f && shadows == 0f && whites == 0f && blacks == 0f &&
            saturation == 0f && temperature == 0f && tint == 0f && vibrance == 0f &&
            hslShifts.values.all { it.isNeutral } &&
            sharpness == 0f && clarity == 0f && blur == 0f && vignette == 0f &&
            grain == 0f && dust == 0f && scratches == 0f && lightLeak == 0f &&
            bloom == 0f && fade == 0f
}

enum class CropAspectPreset(val label: String, val ratio: Float?) {
    ORIGINAL("Free", null),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    CLASSIC_4_3("4:3", 4f / 3f),
    CLASSIC_3_2("3:2", 3f / 2f),
    STORY_9_16("9:16", 9f / 16f),
    CINEMA_16_9("16:9", 16f / 9f),
}

enum class PhotoFrameStyle(val label: String, val isPremium: Boolean = false) {
    NONE("None", false),
    CLASSIC_WHITE("Classic White", false),
    POLAROID("Instant Film", true),
    FILM_STRIP("35mm Sprocket", false),
    DARK_GALLERY("Gallery Matte", false),
    PURPLE_ACCENT("Studio Border", false);

    val unlockKey: String get() = "frame:${name.lowercase()}"
}

enum class DateStampStyle(val label: String, val isPremium: Boolean = false) {
    NONE("Off", false),
    CLASSIC_WHITE("Clean White", false),
    MINIMAL_MONO("Minimal Mono", false),
    RETRO_ORANGE("90s Amber", false),
    VHS_RED("Camcorder Red", false);

    val unlockKey: String get() = "datestamp:${name.lowercase()}"
}

object ProFeatureKeys {
    const val ALL_PRO_PASS = "pro:all_pass"
    const val HSL_MIXER = "pro:hsl_mixer"
    const val FILM_FX_PRO = "pro:film_fx_pro"
    const val ULTRA_HD_EXPORT = "pro:ultra_hd_export"
    const val PRO_FRAMES_PACK = "pro:frames_pack"
}

data class TextOverlayItem(
    val id: Long,
    val text: String,
    val colorArgb: Long = 0xFFFFFFFF,
    val sizeSp: Float = 26f,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.82f,
    val isMonospace: Boolean = false,
)

data class StickerOverlayItem(
    val id: Long,
    val symbol: String,
    val label: String,
    val colorArgb: Long = 0xFFFFFFFF,
    val scale: Float = 1.0f,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.3f,
)

data class PhotoEditState(
    val filterId: String = "original",
    val filterIntensity: Float = 0.85f,
    val lensEffect: LensEffect = LensEffect.NONE,
    val lensStrength: Float = 0.65f,
    val adjustments: AdjustmentParams = AdjustmentParams(),
    val rotationDegrees: Int = 0,
    val straightenDegrees: Float = 0f, // -45f..45f
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropPreset: CropAspectPreset = CropAspectPreset.ORIGINAL,
    val frameStyle: PhotoFrameStyle = PhotoFrameStyle.NONE,
    val borderWidthFraction: Float = 0.04f,
    val borderColorArgb: Long = 0xFFF5F2EB,
    val dateStampStyle: DateStampStyle = DateStampStyle.NONE,
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val stickerOverlays: List<StickerOverlayItem> = emptyList(),
)

enum class CreationType(val label: String) {
    PHOTO("Photos"),
    VIDEO("Videos"),
    EDITED("Edited"),
    AI("AI Studio"),
}

data class CreationItem(
    val id: Long,
    val uriString: String,
    val displayName: String,
    val type: CreationType,
    val filterName: String?,
    val notes: String?,
    val createdAtMillis: Long,
)

enum class VideoQualityPreset(val label: String, val detail: String) {
    HD_720P("720p HD", "Balanced size & thermal efficiency"),
    FHD_1080P("1080p Full HD", "Crisp cinema detail"),
}

enum class FlashPreference(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On"),
}

enum class AppThemeMode(val label: String) {
    DARK_CHARCOAL("Dark Charcoal"),
    AMOLED_BLACK("True Black"),
}

enum class AccentColorStyle(val label: String, val hex: Long) {
    VYBORA_PURPLE("Vybora Purple", 0xFF8B5CF6),
    NEON_VIOLET("Neon Violet", 0xFFA855F7),
    STUDIO_CYAN("Studio Cyan", 0xFF06B6D4),
    FILM_AMBER("Film Amber", 0xFFF59E0B),
}

object TermsPolicy {
    const val CURRENT_VERSION = "1.0"
    const val LAST_UPDATED = "December 2026"
}

data class AppPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val hasReviewedPermissions: Boolean = false,
    val acceptedTermsVersion: String = "",
    val termsAcceptedAtMillis: Long = 0L,
    val adConsentReviewed: Boolean = false,
    val personalizedAdsEnabled: Boolean = false,
    val ageRestrictedNonBehavioral: Boolean = false,
    // Camera Settings
    val defaultFrontCamera: Boolean = false,
    val cameraGridEnabled: Boolean = false,
    val defaultFlashMode: FlashPreference = FlashPreference.OFF,
    val cameraTimerSeconds: Int = 0,
    val mirrorFrontPhoto: Boolean = true,
    val shutterSoundEnabled: Boolean = true,
    // Capture & Save
    val photoJpegQuality: Int = 92,
    val videoQuality: VideoQualityPreset = VideoQualityPreset.FHD_1080P,
    val saveOriginalPhoto: Boolean = false,
    // Appearance
    val themeMode: AppThemeMode = AppThemeMode.DARK_CHARCOAL,
    val accentStyle: AccentColorStyle = AccentColorStyle.VYBORA_PURPLE,
    val hapticFeedbackEnabled: Boolean = true,
    // User quick-access collections
    val recentFilterIds: List<String> = emptyList(),
    val favoriteCameraIds: Set<String> = emptySet(),
    val favoriteCreationIds: Set<Long> = emptySet(),
    // 3-Ad 24h Interstitial-Free Pass persistence
    val interstitialAdFreeWatchedCount: Int = 0,
    val interstitialAdFreeUntilMillis: Long = 0L,
    // Debug-only Unity Ads override
    val customUnityGameId: String = "",
    val unityTestModeOverride: Boolean = false,
) {
    val hasAcceptedCurrentTerms: Boolean
        get() = acceptedTermsVersion == TermsPolicy.CURRENT_VERSION
}

enum class MembershipTier(val displayName: String) {
    FREE("Free Member"),
    PRO("Pro Member"),
}

data class MembershipState(
    val tier: MembershipTier = MembershipTier.FREE,
    val billingStatus: String = "Coming Soon",
    val activeRewardedUnlocks: Map<String, Long> = emptyMap(),
    val interstitialAdFreeWatchedCount: Int = 0,
    val interstitialAdFreeUntilMillis: Long = 0L,
) {
    val isPro: Boolean get() = tier == MembershipTier.PRO

    fun isInterstitialAdFreeActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        isPro || interstitialAdFreeUntilMillis > nowMillis

    fun effectiveAdFreeProgress(nowMillis: Long = System.currentTimeMillis()): Int =
        if (isInterstitialAdFreeActive(nowMillis)) {
            3
        } else if (interstitialAdFreeUntilMillis > 0L && interstitialAdFreeUntilMillis <= nowMillis) {
            0
        } else {
            interstitialAdFreeWatchedCount.coerceIn(0, 2)
        }

    fun formattedAdFreeRemaining(nowMillis: Long = System.currentTimeMillis()): String {
        val remainingMs = (interstitialAdFreeUntilMillis - nowMillis).coerceAtLeast(0L)
        if (remainingMs <= 0L) return ""
        val totalMinutes = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (hours > 0L) "${hours}h ${mins}m" else "${mins}m"
    }

    private fun hasActiveAllPass(nowMillis: Long): Boolean =
        (activeRewardedUnlocks[ProFeatureKeys.ALL_PRO_PASS] ?: 0L) > nowMillis

    fun isFeatureUnlocked(featureKey: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isPro || hasActiveAllPass(nowMillis)) return true
        return (activeRewardedUnlocks[featureKey] ?: 0L) > nowMillis
    }

    fun isFilterUnlocked(filter: FilterSpec, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!filter.isPremium || isPro || hasActiveAllPass(nowMillis)) return true
        val expiry = activeRewardedUnlocks[filter.id] ?: activeRewardedUnlocks["pack:${filter.packId}"] ?: 0L
        return expiry > nowMillis
    }

    fun isVintageCameraUnlocked(profile: VintageCameraProfile, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!profile.isPremium || isPro || hasActiveAllPass(nowMillis)) return true
        val expiry = maxOf(
            activeRewardedUnlocks[profile.unlockKey] ?: 0L,
            activeRewardedUnlocks["pack:pack_vintage_cameras"] ?: 0L,
        )
        return expiry > nowMillis
    }

    fun isLensUnlocked(lens: LensEffect, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!lens.isPremium || isPro || hasActiveAllPass(nowMillis)) return true
        return (activeRewardedUnlocks[lens.unlockKey] ?: 0L) > nowMillis
    }

    fun isFrameUnlocked(frame: PhotoFrameStyle, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!frame.isPremium || isPro || hasActiveAllPass(nowMillis)) return true
        val expiry = maxOf(
            activeRewardedUnlocks[frame.unlockKey] ?: 0L,
            activeRewardedUnlocks[ProFeatureKeys.PRO_FRAMES_PACK] ?: 0L,
        )
        return expiry > nowMillis
    }

    fun isDateStampUnlocked(stamp: DateStampStyle, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!stamp.isPremium || isPro || hasActiveAllPass(nowMillis)) return true
        val expiry = maxOf(
            activeRewardedUnlocks[stamp.unlockKey] ?: 0L,
            activeRewardedUnlocks[ProFeatureKeys.PRO_FRAMES_PACK] ?: 0L,
        )
        return expiry > nowMillis
    }

    fun remainingUnlockHours(filterId: String, packId: String, nowMillis: Long = System.currentTimeMillis()): Int {
        val expiry = maxOf(
            activeRewardedUnlocks[ProFeatureKeys.ALL_PRO_PASS] ?: 0L,
            activeRewardedUnlocks[filterId] ?: 0L,
            activeRewardedUnlocks["pack:$packId"] ?: 0L,
        )
        if (expiry <= nowMillis) return 0
        return (((expiry - nowMillis) / (1000L * 60L * 60L)) + 1L).toInt()
    }

    fun remainingUnlockHoursForKey(key: String, nowMillis: Long = System.currentTimeMillis()): Int {
        val expiry = maxOf(
            activeRewardedUnlocks[ProFeatureKeys.ALL_PRO_PASS] ?: 0L,
            activeRewardedUnlocks[key] ?: 0L,
        )
        if (expiry <= nowMillis) return 0
        return (((expiry - nowMillis) / (1000L * 60L * 60L)) + 1L).toInt()
    }
}
