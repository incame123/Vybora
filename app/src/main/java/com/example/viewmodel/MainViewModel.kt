package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ads.RewardedAdOutcome
import com.example.ads.UnityAdManager
import com.example.ads.UnityAdsStatus
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VyboraRepository
import com.example.data.model.AccentColorStyle
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeMode
import com.example.data.model.CreationItem
import com.example.data.model.CreationType
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.data.model.FlashPreference
import com.example.data.model.LensEffect
import com.example.data.model.MembershipState
import com.example.data.model.MembershipTier
import com.example.data.model.TermsPolicy
import com.example.data.model.VideoQualityPreset
import com.example.data.model.VintageCameraProfile
import com.example.media.MediaStoreHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActiveCameraFilterState(
    val selectedFilter: FilterSpec = FilterCatalog.byId("retro_kodak_94"),
    val intensity: Float = 0.85f,
    val activeVintageCamera: VintageCameraProfile? = null,
    val selectedLens: LensEffect = LensEffect.NONE,
    val lensStrength: Float = 0.65f,
    val compareOriginal: Boolean = false,
)

class MainViewModel(
    private val appContext: Context,
    private val preferencesRepo: UserPreferencesRepository,
    private val repository: VyboraRepository,
    val adManager: UnityAdManager,
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = preferencesRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    val favoriteFilterIds: StateFlow<Set<String>> = repository.favoriteFilterIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val cachedPackIds: StateFlow<Set<String>> = repository.cachedPackIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), setOf("pack_core_free"))

    val creations: StateFlow<List<CreationItem>> = repository.creations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val membershipState: StateFlow<MembershipState> = repository.observeActiveRewardedUnlocks()
        .combine(preferences) { unlocks, prefs ->
            MembershipState(
                tier = MembershipTier.FREE,
                billingStatus = "Under Construction",
                activeRewardedUnlocks = unlocks,
                interstitialAdFreeWatchedCount = prefs.interstitialAdFreeWatchedCount,
                interstitialAdFreeUntilMillis = prefs.interstitialAdFreeUntilMillis,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MembershipState())

    val adStatus: StateFlow<UnityAdsStatus> = adManager.status

    private val _cameraFilterState = MutableStateFlow(ActiveCameraFilterState())
    val cameraFilterState: StateFlow<ActiveCameraFilterState> = _cameraFilterState.asStateFlow()

    private val _cacheSizeMb = MutableStateFlow(0f)
    val cacheSizeMb: StateFlow<Float> = _cacheSizeMb.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            val initialPrefs = preferencesRepo.preferencesFlow.first()
            _prefsLoaded.value = true
            adManager.initialize(
                customGameId = initialPrefs.customUnityGameId,
                testModeOverride = initialPrefs.unityTestModeOverride,
                personalizedAds = initialPrefs.personalizedAdsEnabled,
                ageRestricted = initialPrefs.ageRestrictedNonBehavioral,
            )
            refreshCacheSize()
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun postMessage(message: String) {
        _statusBanner.value = message
    }

    fun selectCameraFilter(filter: FilterSpec, intensity: Float = filter.defaultIntensity) {
        _cameraFilterState.update {
            it.copy(
                selectedFilter = filter,
                intensity = intensity.coerceIn(0f, 1f),
                activeVintageCamera = null,
                compareOriginal = false,
            )
        }
        viewModelScope.launch { preferencesRepo.recordRecentFilter(filter.id) }
    }

    fun selectVintageCamera(profile: VintageCameraProfile) {
        val spec = profile.toFilterSpec()
        _cameraFilterState.update {
            it.copy(
                selectedFilter = spec,
                intensity = profile.defaultIntensity,
                activeVintageCamera = profile,
                compareOriginal = false,
            )
        }
    }

    fun selectCameraLens(lens: LensEffect, strength: Float = lens.defaultStrength) {
        _cameraFilterState.update {
            it.copy(
                selectedLens = lens,
                lensStrength = strength.coerceIn(0f, 1f),
                compareOriginal = false,
            )
        }
    }

    fun updateCameraLensStrength(strength: Float) {
        _cameraFilterState.update { it.copy(lensStrength = strength.coerceIn(0f, 1f)) }
    }

    fun updateCameraFilterIntensity(intensity: Float) {
        _cameraFilterState.update { it.copy(intensity = intensity.coerceIn(0f, 1f)) }
    }

    fun setCameraCompareOriginal(comparing: Boolean) {
        _cameraFilterState.update { it.copy(compareOriginal = comparing) }
    }

    fun toggleFavorite(filterId: String) {
        viewModelScope.launch {
            val isFav = favoriteFilterIds.value.contains(filterId)
            repository.toggleFavorite(filterId, isFav)
        }
    }

    fun toggleFavoriteCamera(cameraId: String) {
        viewModelScope.launch { preferencesRepo.toggleFavoriteCamera(cameraId) }
    }

    fun toggleFavoriteCreation(creationId: Long) {
        viewModelScope.launch { preferencesRepo.toggleFavoriteCreation(creationId) }
    }

    fun downloadAndCachePack(packId: String) {
        viewModelScope.launch {
            repository.cacheFilterPack(packId)
            refreshCacheSize()
            _statusBanner.value = "Filter pack cached locally for instant offline use."
        }
    }

    fun unlockWithRewardedAd(
        activity: Activity,
        unlockKey: String,
        displayLabel: String,
        onUnlocked: () -> Unit = {},
    ) {
        adManager.showRewardedAd(activity) { outcome ->
            when (outcome) {
                is RewardedAdOutcome.VerifiedReward -> {
                    viewModelScope.launch {
                        val granted = repository.grantVerifiedRewardedUnlock(
                            unlockKey = unlockKey,
                            transactionId = outcome.transactionId,
                        )
                        if (granted) {
                            _statusBanner.value = "Unlocked $displayLabel for 24 hours!"
                            onUnlocked()
                        } else {
                            _statusBanner.value = "Reward already redeemed."
                        }
                    }
                }
                RewardedAdOutcome.Skipped -> {
                    _statusBanner.value = "Ad was skipped. Complete the full video to unlock $displayLabel."
                }
                is RewardedAdOutcome.Failed -> {
                    _statusBanner.value = outcome.reason
                }
            }
        }
    }

    /**
     * Watches 1 Rewarded Ad toward the 3-ad 24h Interstitial-Free Pass on Home.
     * Only verified full ad completion increments the persisted 0/3 -> 3/3 counter.
     */
    fun watchAdForInterstitialFreePass(activity: Activity) {
        if (membershipState.value.isInterstitialAdFreeActive()) {
            val remaining = membershipState.value.formattedAdFreeRemaining()
            _statusBanner.value = "24h Interstitial-Free Pass is already active ($remaining left)!"
            return
        }
        adManager.showRewardedAd(activity) { outcome ->
            when (outcome) {
                is RewardedAdOutcome.VerifiedReward -> {
                    viewModelScope.launch {
                        val (newCount, _) = preferencesRepo.recordAdFreePassRewardedAdWatched()
                        _statusBanner.value = when (newCount) {
                            1 -> "1/3 watched! Watch 2 more short ads for 24h No Interstitial Ads."
                            2 -> "2/3 watched! Just 1 more ad to unlock 24h No Interstitial Ads."
                            else -> "3/3 Complete! Interstitial pop-up ads are now OFF for 24 hours!"
                        }
                    }
                }
                RewardedAdOutcome.Skipped -> {
                    _statusBanner.value = "Ad was skipped. Watch the full video to count toward 3/3."
                }
                is RewardedAdOutcome.Failed -> {
                    _statusBanner.value = outcome.reason
                }
            }
        }
    }

    fun saveCapturedPhoto(
        bitmap: Bitmap,
        originalBitmap: Bitmap? = null,
        filterName: String,
        onDone: (Result<Uri>) -> Unit,
    ) {
        viewModelScope.launch {
            val prefs = preferences.value
            val quality = prefs.photoJpegQuality

            // Optionally save raw original photo alongside filtered capture when enabled
            if (prefs.saveOriginalPhoto && originalBitmap != null) {
                MediaStoreHelper.saveBitmapToGallery(
                    context = appContext,
                    bitmap = originalBitmap,
                    prefix = "VYBORA_RAW",
                    jpegQuality = quality,
                ).onSuccess { rawSaved ->
                    repository.recordCreation(
                        uri = rawSaved.uri,
                        displayName = rawSaved.displayName,
                        type = CreationType.PHOTO,
                        filterName = "Original",
                    )
                }
            }

            val result = MediaStoreHelper.saveBitmapToGallery(
                context = appContext,
                bitmap = bitmap,
                prefix = "VYBORA_CAM",
                jpegQuality = quality,
            )
            result.onSuccess { saved ->
                repository.recordCreation(
                    uri = saved.uri,
                    displayName = saved.displayName,
                    type = CreationType.PHOTO,
                    filterName = filterName,
                )
                onDone(Result.success(saved.uri))
            }.onFailure { err ->
                onDone(Result.failure(err))
            }
        }
    }

    fun recordCapturedVideo(uri: Uri, displayName: String, filterName: String) {
        viewModelScope.launch {
            repository.recordCreation(
                uri = uri,
                displayName = displayName,
                type = CreationType.VIDEO,
                filterName = filterName,
            )
            _statusBanner.value = "Video saved to Movies/VYBORA ($displayName)."
        }
    }

    fun deleteCreation(item: CreationItem) {
        viewModelScope.launch {
            repository.deleteCreation(item)
            _statusBanner.value = "Removed ${item.displayName}."
        }
    }

    // Onboarding & Terms
    fun completeOnboarding() {
        viewModelScope.launch { preferencesRepo.setOnboardingCompleted(true) }
    }

    fun acceptCurrentTerms() {
        viewModelScope.launch {
            preferencesRepo.recordTermsAccepted(TermsPolicy.CURRENT_VERSION)
            preferencesRepo.setPermissionsReviewed(true)
        }
    }

    fun completePermissionSetup() {
        viewModelScope.launch { preferencesRepo.setPermissionsReviewed(true) }
    }

    // Settings Controls (every setting wired to persistent state)
    fun updateDefaultFrontCamera(front: Boolean) {
        viewModelScope.launch { preferencesRepo.setDefaultFrontCamera(front) }
    }

    fun toggleCameraGrid() {
        viewModelScope.launch {
            preferencesRepo.setCameraGridEnabled(!preferences.value.cameraGridEnabled)
        }
    }

    fun updateDefaultFlashMode(flash: FlashPreference) {
        viewModelScope.launch { preferencesRepo.setDefaultFlashMode(flash) }
    }

    fun updateCameraTimerSeconds(seconds: Int) {
        viewModelScope.launch { preferencesRepo.setCameraTimerSeconds(seconds) }
    }

    fun cycleCameraTimer() {
        val next = when (preferences.value.cameraTimerSeconds) {
            0 -> 3
            3 -> 10
            else -> 0
        }
        viewModelScope.launch { preferencesRepo.setCameraTimerSeconds(next) }
    }

    fun updateMirrorFrontPhoto(mirror: Boolean) {
        viewModelScope.launch { preferencesRepo.setMirrorFrontPhoto(mirror) }
    }

    fun updateShutterSound(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setShutterSoundEnabled(enabled) }
    }

    fun updatePhotoQuality(quality: Int) {
        viewModelScope.launch { preferencesRepo.setPhotoJpegQuality(quality) }
    }

    fun updateVideoQuality(preset: VideoQualityPreset) {
        viewModelScope.launch { preferencesRepo.setVideoQuality(preset) }
    }

    fun updateSaveOriginalPhoto(saveOriginal: Boolean) {
        viewModelScope.launch { preferencesRepo.setSaveOriginalPhoto(saveOriginal) }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepo.setThemeMode(mode) }
    }

    fun updateAccentStyle(style: AccentColorStyle) {
        viewModelScope.launch { preferencesRepo.setAccentStyle(style) }
    }

    fun updateHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setHapticFeedbackEnabled(enabled) }
    }

    fun updateAdPrivacy(personalized: Boolean, ageRestricted: Boolean) {
        viewModelScope.launch {
            preferencesRepo.updateAdPrivacy(
                consentReviewed = true,
                personalizedAds = personalized,
                ageRestricted = ageRestricted,
            )
            adManager.applyPrivacySettings(
                personalizedAds = personalized,
                ageRestrictedNonBehavioral = ageRestricted,
            )
        }
    }

    fun updateUnityConfigAndReinit(customGameId: String, testMode: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setCustomUnityConfig(customGameId, testMode)
            val prefs = preferences.value
            adManager.initialize(
                customGameId = customGameId,
                testModeOverride = testMode,
                personalizedAds = prefs.personalizedAdsEnabled,
                ageRestricted = prefs.ageRestrictedNonBehavioral,
            )
        }
    }

    fun retryUnityAdsInit() {
        val prefs = preferences.value
        adManager.initialize(
            customGameId = prefs.customUnityGameId,
            testModeOverride = prefs.unityTestModeOverride,
            personalizedAds = prefs.personalizedAdsEnabled,
            ageRestricted = prefs.ageRestrictedNonBehavioral,
        )
    }

    fun refreshCacheSize() {
        val bytes = MediaStoreHelper.getCacheSizeBytes(appContext)
        _cacheSizeMb.value = bytes / (1024f * 1024f)
    }

    fun clearCache() {
        viewModelScope.launch {
            MediaStoreHelper.clearAppCache(appContext)
            repository.clearPackCache()
            refreshCacheSize()
            _statusBanner.value = "App cache cleared. Your saved photos were untouched."
        }
    }

    companion object {
        fun factory(context: Context, container: VyboraAppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    MainViewModel(
                        appContext = context.applicationContext,
                        preferencesRepo = container.preferencesRepository,
                        repository = container.vyboraRepository,
                        adManager = container.unityAdManager,
                    )
                }
            }
    }
}
