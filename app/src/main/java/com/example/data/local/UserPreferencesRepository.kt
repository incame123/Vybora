package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AccentColorStyle
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeMode
import com.example.data.model.FlashPreference
import com.example.data.model.VideoQualityPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vyboraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vybora_preferences",
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val HAS_REVIEWED_PERMISSIONS = booleanPreferencesKey("has_reviewed_permissions")
        val ACCEPTED_TERMS_VERSION = stringPreferencesKey("accepted_terms_version")
        val TERMS_ACCEPTED_AT = longPreferencesKey("terms_accepted_at")
        val AD_CONSENT_REVIEWED = booleanPreferencesKey("ad_consent_reviewed")
        val PERSONALIZED_ADS_ENABLED = booleanPreferencesKey("personalized_ads_enabled")
        val AGE_RESTRICTED_NON_BEHAVIORAL = booleanPreferencesKey("age_restricted_non_behavioral")

        // Camera Settings
        val DEFAULT_FRONT_CAMERA = booleanPreferencesKey("default_front_camera")
        val CAMERA_GRID_ENABLED = booleanPreferencesKey("camera_grid_enabled")
        val DEFAULT_FLASH_MODE = stringPreferencesKey("default_flash_mode")
        val CAMERA_TIMER_SECONDS = intPreferencesKey("camera_timer_seconds")
        val MIRROR_FRONT_PHOTO = booleanPreferencesKey("mirror_front_photo")
        val SHUTTER_SOUND_ENABLED = booleanPreferencesKey("shutter_sound_enabled")

        // Capture & Save
        val PHOTO_JPEG_QUALITY = intPreferencesKey("photo_jpeg_quality")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val SAVE_ORIGINAL_PHOTO = booleanPreferencesKey("save_original_photo")

        // Appearance
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_STYLE = stringPreferencesKey("accent_style")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")

        // Collections
        val RECENT_FILTER_IDS = stringPreferencesKey("recent_filter_ids")
        val FAVORITE_CAMERA_IDS = stringPreferencesKey("favorite_camera_ids")
        val FAVORITE_CREATION_IDS = stringPreferencesKey("favorite_creation_ids")

        // 3-Ad 24h Interstitial-Free Pass
        val INTERSTITIAL_AD_FREE_WATCHED_COUNT = intPreferencesKey("interstitial_ad_free_watched_count")
        val INTERSTITIAL_AD_FREE_UNTIL = longPreferencesKey("interstitial_ad_free_until")

        // Debug Unity Config
        val CUSTOM_UNITY_GAME_ID = stringPreferencesKey("custom_unity_game_id")
        val UNITY_TEST_MODE_OVERRIDE = booleanPreferencesKey("unity_test_mode_override")
    }

    val preferencesFlow: Flow<AppPreferences> = context.vyboraDataStore.data.map { prefs ->
        val videoQuality = runCatching {
            VideoQualityPreset.valueOf(prefs[Keys.VIDEO_QUALITY] ?: VideoQualityPreset.FHD_1080P.name)
        }.getOrDefault(VideoQualityPreset.FHD_1080P)

        val flashMode = runCatching {
            FlashPreference.valueOf(prefs[Keys.DEFAULT_FLASH_MODE] ?: FlashPreference.OFF.name)
        }.getOrDefault(FlashPreference.OFF)

        val themeMode = runCatching {
            AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.DARK_CHARCOAL.name)
        }.getOrDefault(AppThemeMode.DARK_CHARCOAL)

        val accentStyle = runCatching {
            AccentColorStyle.valueOf(prefs[Keys.ACCENT_STYLE] ?: AccentColorStyle.VYBORA_PURPLE.name)
        }.getOrDefault(AccentColorStyle.VYBORA_PURPLE)

        val recentFilters = (prefs[Keys.RECENT_FILTER_IDS] ?: "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val favoriteCameras = (prefs[Keys.FAVORITE_CAMERA_IDS] ?: "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val favoriteCreations = (prefs[Keys.FAVORITE_CREATION_IDS] ?: "")
            .split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .toSet()

        AppPreferences(
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            hasReviewedPermissions = prefs[Keys.HAS_REVIEWED_PERMISSIONS] ?: false,
            acceptedTermsVersion = prefs[Keys.ACCEPTED_TERMS_VERSION] ?: "",
            termsAcceptedAtMillis = prefs[Keys.TERMS_ACCEPTED_AT] ?: 0L,
            adConsentReviewed = prefs[Keys.AD_CONSENT_REVIEWED] ?: false,
            personalizedAdsEnabled = prefs[Keys.PERSONALIZED_ADS_ENABLED] ?: false,
            ageRestrictedNonBehavioral = prefs[Keys.AGE_RESTRICTED_NON_BEHAVIORAL] ?: false,
            defaultFrontCamera = prefs[Keys.DEFAULT_FRONT_CAMERA] ?: false,
            cameraGridEnabled = prefs[Keys.CAMERA_GRID_ENABLED] ?: false,
            defaultFlashMode = flashMode,
            cameraTimerSeconds = prefs[Keys.CAMERA_TIMER_SECONDS] ?: 0,
            mirrorFrontPhoto = prefs[Keys.MIRROR_FRONT_PHOTO] ?: true,
            shutterSoundEnabled = prefs[Keys.SHUTTER_SOUND_ENABLED] ?: true,
            photoJpegQuality = (prefs[Keys.PHOTO_JPEG_QUALITY] ?: 92).coerceIn(70, 100),
            videoQuality = videoQuality,
            saveOriginalPhoto = prefs[Keys.SAVE_ORIGINAL_PHOTO] ?: false,
            themeMode = themeMode,
            accentStyle = accentStyle,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true,
            recentFilterIds = recentFilters,
            favoriteCameraIds = favoriteCameras,
            favoriteCreationIds = favoriteCreations,
            interstitialAdFreeWatchedCount = (prefs[Keys.INTERSTITIAL_AD_FREE_WATCHED_COUNT] ?: 0).coerceIn(0, 3),
            interstitialAdFreeUntilMillis = prefs[Keys.INTERSTITIAL_AD_FREE_UNTIL] ?: 0L,
            customUnityGameId = prefs[Keys.CUSTOM_UNITY_GAME_ID] ?: "",
            unityTestModeOverride = prefs[Keys.UNITY_TEST_MODE_OVERRIDE] ?: false,
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.vyboraDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun setPermissionsReviewed(reviewed: Boolean) {
        context.vyboraDataStore.edit { it[Keys.HAS_REVIEWED_PERMISSIONS] = reviewed }
    }

    suspend fun recordTermsAccepted(version: String) {
        context.vyboraDataStore.edit {
            it[Keys.ACCEPTED_TERMS_VERSION] = version
            it[Keys.TERMS_ACCEPTED_AT] = System.currentTimeMillis()
        }
    }

    suspend fun updateAdPrivacy(
        consentReviewed: Boolean,
        personalizedAds: Boolean,
        ageRestricted: Boolean,
    ) {
        context.vyboraDataStore.edit {
            it[Keys.AD_CONSENT_REVIEWED] = consentReviewed
            it[Keys.PERSONALIZED_ADS_ENABLED] = if (ageRestricted) false else personalizedAds
            it[Keys.AGE_RESTRICTED_NON_BEHAVIORAL] = ageRestricted
        }
    }

    suspend fun setDefaultFrontCamera(front: Boolean) {
        context.vyboraDataStore.edit { it[Keys.DEFAULT_FRONT_CAMERA] = front }
    }

    suspend fun setCameraGridEnabled(enabled: Boolean) {
        context.vyboraDataStore.edit { it[Keys.CAMERA_GRID_ENABLED] = enabled }
    }

    suspend fun setDefaultFlashMode(flash: FlashPreference) {
        context.vyboraDataStore.edit { it[Keys.DEFAULT_FLASH_MODE] = flash.name }
    }

    suspend fun setCameraTimerSeconds(seconds: Int) {
        context.vyboraDataStore.edit { it[Keys.CAMERA_TIMER_SECONDS] = seconds }
    }

    suspend fun setMirrorFrontPhoto(mirror: Boolean) {
        context.vyboraDataStore.edit { it[Keys.MIRROR_FRONT_PHOTO] = mirror }
    }

    suspend fun setShutterSoundEnabled(enabled: Boolean) {
        context.vyboraDataStore.edit { it[Keys.SHUTTER_SOUND_ENABLED] = enabled }
    }

    suspend fun setPhotoJpegQuality(quality: Int) {
        context.vyboraDataStore.edit { it[Keys.PHOTO_JPEG_QUALITY] = quality.coerceIn(70, 100) }
    }

    suspend fun setVideoQuality(preset: VideoQualityPreset) {
        context.vyboraDataStore.edit { it[Keys.VIDEO_QUALITY] = preset.name }
    }

    suspend fun setSaveOriginalPhoto(saveOriginal: Boolean) {
        context.vyboraDataStore.edit { it[Keys.SAVE_ORIGINAL_PHOTO] = saveOriginal }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.vyboraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentStyle(style: AccentColorStyle) {
        context.vyboraDataStore.edit { it[Keys.ACCENT_STYLE] = style.name }
    }

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        context.vyboraDataStore.edit { it[Keys.HAPTIC_FEEDBACK_ENABLED] = enabled }
    }

    suspend fun recordRecentFilter(filterId: String) {
        if (filterId.isBlank() || filterId == "original") return
        context.vyboraDataStore.edit { prefs ->
            val current = (prefs[Keys.RECENT_FILTER_IDS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != filterId }
            val updated = (listOf(filterId) + current).take(12)
            prefs[Keys.RECENT_FILTER_IDS] = updated.joinToString(",")
        }
    }

    suspend fun toggleFavoriteCamera(cameraId: String) {
        context.vyboraDataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_CAMERA_IDS] ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            if (!current.add(cameraId)) current.remove(cameraId)
            prefs[Keys.FAVORITE_CAMERA_IDS] = current.joinToString(",")
        }
    }

    suspend fun toggleFavoriteCreation(creationId: Long) {
        context.vyboraDataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITE_CREATION_IDS] ?: "")
                .split(",")
                .mapNotNull { it.trim().toLongOrNull() }
                .toMutableSet()
            if (!current.add(creationId)) current.remove(creationId)
            prefs[Keys.FAVORITE_CREATION_IDS] = current.joinToString(",")
        }
    }

    suspend fun setCustomUnityConfig(gameId: String, testMode: Boolean) {
        context.vyboraDataStore.edit {
            it[Keys.CUSTOM_UNITY_GAME_ID] = gameId.trim()
            it[Keys.UNITY_TEST_MODE_OVERRIDE] = testMode
        }
    }

    /**
     * Records a completed Rewarded Ad toward the 3-ad 24h Interstitial-Free Pass.
     * Returns Pair(newCount, activeUntilMillis).
     */
    suspend fun recordAdFreePassRewardedAdWatched(
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<Int, Long> {
        var resultCount = 0
        var resultUntil = 0L
        context.vyboraDataStore.edit { prefs ->
            val prevUntil = prefs[Keys.INTERSTITIAL_AD_FREE_UNTIL] ?: 0L
            val prevCount = if (prevUntil > 0L && prevUntil <= nowMillis) {
                // Previous 24h pass expired -> reset counter cleanly
                0
            } else {
                (prefs[Keys.INTERSTITIAL_AD_FREE_WATCHED_COUNT] ?: 0).coerceIn(0, 3)
            }
            val nextCount = (prevCount + 1).coerceAtMost(3)
            val nextUntil = if (nextCount >= 3) {
                nowMillis + 24L * 60L * 60L * 1000L
            } else {
                0L
            }
            prefs[Keys.INTERSTITIAL_AD_FREE_WATCHED_COUNT] = nextCount
            prefs[Keys.INTERSTITIAL_AD_FREE_UNTIL] = nextUntil
            resultCount = nextCount
            resultUntil = nextUntil
        }
        return resultCount to resultUntil
    }
}
