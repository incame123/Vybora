package com.example.ads

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.unity3d.ads.IUnityAdsInitializationListener
import com.unity3d.ads.IUnityAdsLoadListener
import com.unity3d.ads.IUnityAdsShowListener
import com.unity3d.ads.UnityAds
import com.unity3d.ads.UnityAdsLoadOptions
import com.unity3d.ads.UnityAdsShowOptions
import com.unity3d.ads.metadata.MetaData
import com.unity3d.services.banners.BannerErrorInfo
import com.unity3d.services.banners.BannerView
import com.unity3d.services.banners.UnityBannerSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

private const val TAG = "VyboraUnityAds"

enum class AdInitStatus {
    NOT_INITIALIZED,
    INITIALIZING,
    READY,
    FAILED,
    OFFLINE,
}

enum class AdLoadState {
    IDLE,
    LOADING,
    READY,
    FAILED,
}

data class UnityAdsStatus(
    val initStatus: AdInitStatus = AdInitStatus.NOT_INITIALIZED,
    val gameId: String = BuildConfig.UNITY_ADS_GAME_ID_PROD.ifBlank { BuildConfig.UNITY_ADS_GAME_ID_TEST },
    val testMode: Boolean = false,
    val rewardedState: AdLoadState = AdLoadState.IDLE,
    val interstitialState: AdLoadState = AdLoadState.IDLE,
    val interstitialsShownThisSession: Int = 0,
    val personalizedAds: Boolean = false,
    val ageRestricted: Boolean = false,
    val lastMessage: String? = null,
)

sealed interface RewardedAdOutcome {
    data class VerifiedReward(val transactionId: String, val placementId: String) : RewardedAdOutcome
    data object Skipped : RewardedAdOutcome
    data class Failed(val reason: String) : RewardedAdOutcome
}

/**
 * Pure, testable ad pacing controller enforcing VYBORA's ultra-light, user-friendly ad rules:
 * - Zero ads on app launch and zero ads while capturing photos in Camera.
 * - Gallery entry: NO ad on first visits; 1 Interstitial only every 5-6 entries.
 * - Video recording stops: NO ad for 1-4 videos; 1 Rewarded Ad every 5-6 recorded videos.
 * - Photo Editor tool/effect changes: rare Interstitial (18-24 changes + 4.5m cooldown, max 3/session).
 * - Long-session natural transitions: very rare random Interstitial only after 9+ minutes (~25%).
 * - All Interstitials are completely suppressed when the user's 24h Interstitial-Free Pass is active.
 */
class InterstitialPacingController(
    private val globalCooldownMs: Long = UnityAdsConfig.GLOBAL_INTERSTITIAL_COOLDOWN_MS,
    private val galleryMinEntries: Int = UnityAdsConfig.GALLERY_MIN_ENTRIES,
    private val galleryMaxEntries: Int = UnityAdsConfig.GALLERY_MAX_ENTRIES,
    private val editorMinChanges: Int = UnityAdsConfig.EDITOR_TOOL_MIN_CHANGES,
    private val editorMaxChanges: Int = UnityAdsConfig.EDITOR_TOOL_MAX_CHANGES,
    private val editorCooldownMs: Long = UnityAdsConfig.EDITOR_INTERSTITIAL_COOLDOWN_MS,
    private val editorRandomChance: Float = UnityAdsConfig.EDITOR_TOOL_RANDOM_CHANCE,
    private val maxEditorPerSession: Int = UnityAdsConfig.MAX_EDITOR_INTERSTITIALS_PER_SESSION,
    private val longSessionIntervalMs: Long = UnityAdsConfig.LONG_SESSION_INTERVAL_MS,
    private val longSessionRetryDelayMs: Long = UnityAdsConfig.LONG_SESSION_RETRY_DELAY_MS,
    private val longSessionRandomChance: Float = UnityAdsConfig.LONG_SESSION_RANDOM_CHANCE,
    private val videoStopMinCount: Int = UnityAdsConfig.VIDEO_STOP_MIN_COUNT,
    private val videoStopMaxCount: Int = UnityAdsConfig.VIDEO_STOP_MAX_COUNT,
    private val maxPerSession: Int = UnityAdsConfig.MAX_INTERSTITIALS_PER_SESSION,
    private val randomFloat: () -> Float = { Random.nextFloat() },
    private val randomThreshold: (Int, Int) -> Int = { min, max ->
        if (max <= min) min else Random.nextInt(min, max + 1)
    },
) {
    private var sessionStartAtMs = 0L
    private var lastShownAtMs = 0L
    private var shownCount = 0

    // Gallery entry tracking (1 interstitial every 5..6 entries; never on 1st entry)
    private var galleryEntryCount = 0
    private var nextGalleryThreshold = randomThreshold(galleryMinEntries, galleryMaxEntries)

    // Photo editor tool/effect switch tracking (1..3 rare interstitials over long edits)
    private var editorToolChangeCount = 0
    private var nextEditorToolThreshold = randomThreshold(editorMinChanges, editorMaxChanges)
    private var editorInterstitialsShown = 0
    private var lastEditorInterstitialAtMs = 0L

    // Long session transition check
    private var lastLongSessionRollAtMs = 0L

    // Video recording stop counter (1 Rewarded Ad every 5..6 videos)
    private var videoStopCount = 0
    private var nextVideoRewardedThreshold = randomThreshold(videoStopMinCount, videoStopMaxCount)

    /**
     * Photo capture NEVER triggers any ad.
     */
    fun recordCameraCapture(@Suppress("UNUSED_PARAMETER") nowMs: Long): Boolean = false

    /**
     * Video recording stop/cancel rule:
     * Shows 1 Rewarded Ad only after every 5..6 recorded videos.
     */
    fun recordVideoStopShouldShowRewarded(): Boolean {
        videoStopCount++
        if (videoStopCount < nextVideoRewardedThreshold) return false
        videoStopCount = 0
        nextVideoRewardedThreshold = randomThreshold(videoStopMinCount, videoStopMaxCount)
        return true
    }

    /**
     * Gallery entry rule:
     * Never triggers on first 1..4 entries; triggers 1 Interstitial after 5..6 entries.
     */
    fun shouldShowGalleryEntryInterstitial(nowMs: Long): Boolean {
        ensureSessionStarted(nowMs)
        galleryEntryCount++
        if (galleryEntryCount < nextGalleryThreshold) return false

        // Reset counter & choose next 5..6 target
        galleryEntryCount = 0
        nextGalleryThreshold = randomThreshold(galleryMinEntries, galleryMaxEntries)

        return isEligible(nowMs)
    }

    fun markGalleryInterstitialShown(nowMs: Long) {
        markShown(nowMs)
    }

    /**
     * Photo Editor tool/filter/effect change rule:
     * Counts changes up to 18..24; after 4.5m cooldown and under max 3/session,
     * rolls ~55% chance to show 1 short Interstitial.
     */
    fun recordEditorToolChange(nowMs: Long): Boolean {
        ensureSessionStarted(nowMs)
        if (editorInterstitialsShown >= maxEditorPerSession) return false
        editorToolChangeCount++
        if (editorToolChangeCount < nextEditorToolThreshold) return false

        // Reset counter & pick next randomized 18..24 threshold
        editorToolChangeCount = 0
        nextEditorToolThreshold = randomThreshold(editorMinChanges, editorMaxChanges)

        if (!isEligible(nowMs)) return false
        if (lastEditorInterstitialAtMs != 0L && (nowMs - lastEditorInterstitialAtMs) < editorCooldownMs) {
            return false
        }
        return randomFloat() < editorRandomChance
    }

    fun markEditorInterstitialShown(nowMs: Long) {
        editorInterstitialsShown++
        lastEditorInterstitialAtMs = nowMs
        markShown(nowMs)
    }

    /**
     * Rare long-session natural transition check:
     * Never fires early; only after 9+ minutes since session start or last interstitial,
     * with low random probability (~25%).
     */
    fun recordLongSessionTransition(nowMs: Long): Boolean {
        ensureSessionStarted(nowMs)
        if (!isEligible(nowMs)) return false

        val referenceTime = if (lastShownAtMs > 0L) lastShownAtMs else sessionStartAtMs
        if ((nowMs - referenceTime) < longSessionIntervalMs) return false
        if (lastLongSessionRollAtMs != 0L && (nowMs - lastLongSessionRollAtMs) < longSessionRetryDelayMs) {
            return false
        }

        lastLongSessionRollAtMs = nowMs
        return randomFloat() < longSessionRandomChance
    }

    fun isEligible(nowMs: Long): Boolean {
        if (shownCount >= maxPerSession) return false
        return isGlobalCooldownMet(nowMs)
    }

    private fun isGlobalCooldownMet(nowMs: Long): Boolean =
        lastShownAtMs == 0L || (nowMs - lastShownAtMs) >= globalCooldownMs

    private fun ensureSessionStarted(nowMs: Long) {
        if (sessionStartAtMs == 0L) {
            sessionStartAtMs = nowMs
        }
    }

    fun markShown(nowMs: Long) {
        ensureSessionStarted(nowMs)
        lastShownAtMs = nowMs
        shownCount++
    }
}

/**
 * Centralized Unity Ads 4.x SDK manager handling privacy MetaData (GDPR/CCPA/Age),
 * initialization lifecycle, preloading, balanced Gallery/Editor/Long-Session interstitials,
 * mandatory Photo Edit Save & 2nd Video Stop rewarded ads, 1-tap 24h PRO unlocks,
 * and BannerView creation.
 */
class UnityAdManager(private val appContext: Context) {

    private val _status = MutableStateFlow(UnityAdsStatus())
    val status: StateFlow<UnityAdsStatus> = _status.asStateFlow()

    val pacingController = InterstitialPacingController()

    private var currentConfig: UnityAdsConfig = UnityAdsConfig.resolve()
    private val isShowingFullscreenAd = AtomicBoolean(false)
    private val rewardedLoadInFlight = AtomicBoolean(false)
    private val interstitialLoadInFlight = AtomicBoolean(false)
    @Volatile
    private var loadedRewardedObjectId: String? = null
    @Volatile
    private var loadedInterstitialObjectId: String? = null
    private val pendingRewardedCallbacks = mutableListOf<(Boolean, String?) -> Unit>()

    fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun applyPrivacySettings(
        personalizedAds: Boolean,
        ageRestrictedNonBehavioral: Boolean,
    ) {
        val allowPersonalized = personalizedAds && !ageRestrictedNonBehavioral
        runCatching {
            val gdpr = MetaData(appContext)
            gdpr.set("gdpr.consent", allowPersonalized)
            gdpr.commit()

            val ccpa = MetaData(appContext)
            ccpa.set("privacy.consent", allowPersonalized)
            ccpa.commit()

            val behavioral = MetaData(appContext)
            behavioral.set("user.nonbehavioral", !allowPersonalized || ageRestrictedNonBehavioral)
            behavioral.commit()
        }.onFailure { err ->
            Log.w(TAG, "Failed to commit Unity Ads privacy MetaData", err)
        }

        _status.update {
            it.copy(
                personalizedAds = allowPersonalized,
                ageRestricted = ageRestrictedNonBehavioral,
            )
        }
    }

    /**
     * Initializes Unity Ads silently in the background. NEVER displays an ad on app launch.
     */
    fun initialize(
        customGameId: String = "",
        testModeOverride: Boolean = false,
        personalizedAds: Boolean = false,
        ageRestricted: Boolean = false,
    ) {
        currentConfig = UnityAdsConfig.resolve(customGameId, testModeOverride)
        applyPrivacySettings(personalizedAds, ageRestricted)

        if (!isNetworkAvailable()) {
            _status.update {
                it.copy(
                    initStatus = AdInitStatus.OFFLINE,
                    gameId = currentConfig.gameId,
                    testMode = currentConfig.testMode,
                    lastMessage = "Offline: Unity Ads will initialize once connected.",
                )
            }
            return
        }

        if (UnityAds.isInitialized) {
            _status.update {
                it.copy(
                    initStatus = AdInitStatus.READY,
                    gameId = currentConfig.gameId,
                    testMode = currentConfig.testMode,
                    lastMessage = "Unity Ads SDK ready.",
                )
            }
            preloadRewarded()
            preloadInterstitial()
            return
        }

        _status.update {
            it.copy(
                initStatus = AdInitStatus.INITIALIZING,
                gameId = currentConfig.gameId,
                testMode = currentConfig.testMode,
                lastMessage = "Initializing Unity Ads SDK...",
            )
        }

        UnityAds.debugMode = false

        UnityAds.initialize(
            appContext,
            currentConfig.gameId,
            currentConfig.testMode,
            object : IUnityAdsInitializationListener {
                override fun onInitializationComplete() {
                    Log.d(TAG, "Unity Ads initialized (gameId=${currentConfig.gameId}, testMode=${currentConfig.testMode})")
                    _status.update {
                        it.copy(
                            initStatus = AdInitStatus.READY,
                            lastMessage = "Unity Ads initialized.",
                        )
                    }
                    preloadRewarded()
                    preloadInterstitial()
                }

                override fun onInitializationFailed(
                    error: UnityAds.UnityAdsInitializationError?,
                    message: String?,
                ) {
                    Log.e(TAG, "Unity Ads init failed: $error - $message")
                    _status.update {
                        it.copy(
                            initStatus = AdInitStatus.FAILED,
                            lastMessage = "Unity Ads init failed: ${message ?: error?.name ?: "Unknown error"}",
                        )
                    }
                }
            },
        )
    }

    fun preloadRewarded(onResult: ((Boolean, String?) -> Unit)? = null) {
        if (!isNetworkAvailable()) {
            _status.update { it.copy(rewardedState = AdLoadState.FAILED, lastMessage = "No internet connection for ads.") }
            onResult?.invoke(false, "You appear to be offline. Connect to load a rewarded ad.")
            return
        }
        if (!UnityAds.isInitialized) {
            initialize(
                customGameId = currentConfig.gameId,
                testModeOverride = currentConfig.testMode,
                personalizedAds = _status.value.personalizedAds,
                ageRestricted = _status.value.ageRestricted,
            )
            onResult?.invoke(false, "Ad service is still initializing. Please try again in a moment.")
            return
        }
        if (onResult != null) {
            synchronized(pendingRewardedCallbacks) {
                pendingRewardedCallbacks.add(onResult)
            }
        }
        if (!rewardedLoadInFlight.compareAndSet(false, true)) {
            return
        }

        val loadObjectId = UUID.randomUUID().toString()
        val loadOptions = UnityAdsLoadOptions().apply {
            objectId = loadObjectId
        }
        _status.update { it.copy(rewardedState = AdLoadState.LOADING) }
        UnityAds.load(
            currentConfig.rewardedPlacementId,
            loadOptions,
            object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(placementId: String?) {
                    loadedRewardedObjectId = loadObjectId
                    rewardedLoadInFlight.set(false)
                    _status.update {
                        it.copy(
                            rewardedState = AdLoadState.READY,
                            lastMessage = "Rewarded video ready.",
                        )
                    }
                    drainRewardedCallbacks(true, null)
                }

                override fun onUnityAdsFailedToLoad(
                    placementId: String?,
                    error: UnityAds.UnityAdsLoadError?,
                    message: String?,
                ) {
                    loadedRewardedObjectId = null
                    rewardedLoadInFlight.set(false)
                    Log.e(TAG, "Rewarded load failed ($placementId): $error - $message")
                    val reason = message ?: error?.name ?: "Failed to load rewarded ad."
                    _status.update {
                        it.copy(
                            rewardedState = AdLoadState.FAILED,
                            lastMessage = "Rewarded ad load failed: $reason",
                        )
                    }
                    drainRewardedCallbacks(false, reason)
                }
            },
        )
    }

    private fun drainRewardedCallbacks(success: Boolean, error: String?) {
        val callbacks = synchronized(pendingRewardedCallbacks) {
            val copy = pendingRewardedCallbacks.toList()
            pendingRewardedCallbacks.clear()
            copy
        }
        callbacks.forEach { it(success, error) }
    }

    fun preloadInterstitial() {
        if (!isNetworkAvailable() || !UnityAds.isInitialized) return
        if (!interstitialLoadInFlight.compareAndSet(false, true)) return

        val loadObjectId = UUID.randomUUID().toString()
        val loadOptions = UnityAdsLoadOptions().apply {
            objectId = loadObjectId
        }
        _status.update { it.copy(interstitialState = AdLoadState.LOADING) }
        UnityAds.load(
            currentConfig.interstitialPlacementId,
            loadOptions,
            object : IUnityAdsLoadListener {
                override fun onUnityAdsAdLoaded(placementId: String?) {
                    loadedInterstitialObjectId = loadObjectId
                    interstitialLoadInFlight.set(false)
                    _status.update { it.copy(interstitialState = AdLoadState.READY) }
                }

                override fun onUnityAdsFailedToLoad(
                    placementId: String?,
                    error: UnityAds.UnityAdsLoadError?,
                    message: String?,
                ) {
                    loadedInterstitialObjectId = null
                    interstitialLoadInFlight.set(false)
                    Log.w(TAG, "Interstitial load failed ($placementId): $error - $message")
                    _status.update { it.copy(interstitialState = AdLoadState.FAILED) }
                }
            },
        )
    }

    fun showRewardedAd(
        activity: Activity,
        onOutcome: (RewardedAdOutcome) -> Unit,
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onOutcome(RewardedAdOutcome.Failed("Unable to display ad right now."))
            return
        }
        if (!isNetworkAvailable()) {
            onOutcome(RewardedAdOutcome.Failed("Offline: an internet connection is needed to watch a rewarded ad."))
            return
        }
        if (!UnityAds.isInitialized) {
            initialize(
                customGameId = currentConfig.gameId,
                testModeOverride = currentConfig.testMode,
                personalizedAds = _status.value.personalizedAds,
                ageRestricted = _status.value.ageRestricted,
            )
            onOutcome(RewardedAdOutcome.Failed("Unity Ads is initializing. Please try again in a few seconds."))
            return
        }
        if (!isShowingFullscreenAd.compareAndSet(false, true)) {
            onOutcome(RewardedAdOutcome.Failed("An ad is already being displayed."))
            return
        }

        val showNow = {
            val matchedObjectId = loadedRewardedObjectId
            loadedRewardedObjectId = null
            if (matchedObjectId == null) {
                isShowingFullscreenAd.set(false)
                _status.update { it.copy(rewardedState = AdLoadState.IDLE) }
                preloadRewarded()
                onOutcome(RewardedAdOutcome.Failed("Rewarded ad expired. Please tap again to reload."))
            } else {
                val transactionId = matchedObjectId
                val rewardDelivered = AtomicBoolean(false)
                val options = UnityAdsShowOptions().apply {
                    objectId = matchedObjectId
                }
                UnityAds.show(
                    activity,
                    currentConfig.rewardedPlacementId,
                    options,
                    object : IUnityAdsShowListener {
                        override fun onUnityAdsShowFailure(
                            placementId: String?,
                            error: UnityAds.UnityAdsShowError?,
                            message: String?,
                        ) {
                            isShowingFullscreenAd.set(false)
                            _status.update {
                                it.copy(
                                    rewardedState = AdLoadState.IDLE,
                                    lastMessage = "Rewarded show failed: ${message ?: error?.name}",
                                )
                            }
                            preloadRewarded()
                            onOutcome(RewardedAdOutcome.Failed(message ?: error?.name ?: "Ad could not be shown."))
                        }

                        override fun onUnityAdsShowStart(placementId: String?) {
                            Log.d(TAG, "Rewarded ad started: $placementId")
                        }

                        override fun onUnityAdsShowClick(placementId: String?) = Unit

                        override fun onUnityAdsShowComplete(
                            placementId: String?,
                            state: UnityAds.UnityAdsShowCompletionState?,
                        ) {
                            isShowingFullscreenAd.set(false)
                            _status.update { it.copy(rewardedState = AdLoadState.IDLE) }
                            preloadRewarded()
                            if (state == UnityAds.UnityAdsShowCompletionState.COMPLETED) {
                                if (rewardDelivered.compareAndSet(false, true)) {
                                    onOutcome(
                                        RewardedAdOutcome.VerifiedReward(
                                            transactionId = transactionId,
                                            placementId = placementId ?: currentConfig.rewardedPlacementId,
                                        ),
                                    )
                                }
                            } else {
                                onOutcome(RewardedAdOutcome.Skipped)
                            }
                        }
                    },
                )
            }
        }

        if (_status.value.rewardedState == AdLoadState.READY && loadedRewardedObjectId != null) {
            showNow()
        } else {
            preloadRewarded { loaded, error ->
                if (loaded && !activity.isFinishing && !activity.isDestroyed) {
                    activity.runOnUiThread { showNow() }
                } else {
                    isShowingFullscreenAd.set(false)
                    onOutcome(RewardedAdOutcome.Failed(error ?: "Rewarded ad unavailable. Please retry."))
                }
            }
        }
    }

    /**
     * Photo capture in Camera NEVER shows an ad. Quietly ensures interstitial/rewarded stay preloaded.
     */
    fun onCameraPhotoCaptured(@Suppress("UNUSED_PARAMETER") activity: Activity?, isPro: Boolean = false) {
        if (isPro) return
        ensureAdsPreloaded()
    }

    /**
     * Video recording stop/cancel in Camera:
     * Shows 1 Rewarded Ad only after every 5..6 recorded videos.
     */
    fun onVideoStoppedInCamera(activity: Activity?, isPro: Boolean = false) {
        if (isPro || activity == null) return
        if (pacingController.recordVideoStopShouldShowRewarded()) {
            showRewardedAd(activity) {
                // Non-blocking: video is already safely saved/stopped
            }
        } else {
            ensureAdsPreloaded()
        }
    }

    /**
     * Gallery entry:
     * Skipped completely when 24h Interstitial-Free pass is active; otherwise 1 Interstitial every 5..6 entries.
     */
    fun onGalleryEntered(
        activity: Activity?,
        isInterstitialFree: Boolean = false,
        onFinished: () -> Unit = {},
    ) {
        if (isInterstitialFree || activity == null) {
            onFinished()
            return
        }
        val now = System.currentTimeMillis()
        if (pacingController.shouldShowGalleryEntryInterstitial(now)) {
            showInterstitialIfReady(
                activity = activity,
                onAdStarted = { pacingController.markGalleryInterstitialShown(System.currentTimeMillis()) },
                onFinished = onFinished,
            )
        } else {
            ensureAdsPreloaded()
            onFinished()
        }
    }

    /**
     * Photo Editor Save:
     * Mandatory Rewarded Ad after EVERY save (gracefully completes if offline or ad fails to load).
     */
    fun onPhotoSavedInEditor(isPro: Boolean = false, activity: Activity? = null, onFinished: () -> Unit = {}) {
        if (isPro || activity == null) {
            onFinished()
            return
        }
        showRewardedAd(activity) {
            onFinished()
        }
    }

    /**
     * Photo Editor tool/filter/effect change:
     * Skipped completely when 24h Interstitial-Free pass is active; otherwise rare (18..24 changes, 4.5m cooldown, max 3).
     */
    fun onEditorToolChanged(activity: Activity?, isInterstitialFree: Boolean = false) {
        if (isInterstitialFree || activity == null) return
        val now = System.currentTimeMillis()
        if (pacingController.recordEditorToolChange(now)) {
            showInterstitialIfReady(
                activity = activity,
                onAdStarted = { pacingController.markEditorInterstitialShown(System.currentTimeMillis()) },
            )
        } else {
            ensureAdsPreloaded()
        }
    }

    /**
     * Rare long-session natural transition check (9+ minutes, ~25% chance).
     * Skipped completely when 24h Interstitial-Free pass is active.
     */
    fun onLongSessionTransition(
        activity: Activity?,
        isInterstitialFree: Boolean = false,
        onFinished: () -> Unit = {},
    ) {
        if (isInterstitialFree || activity == null) {
            onFinished()
            return
        }
        val now = System.currentTimeMillis()
        if (pacingController.recordLongSessionTransition(now)) {
            showInterstitialIfReady(activity, onFinished = onFinished)
        } else {
            ensureAdsPreloaded()
            onFinished()
        }
    }

    private fun ensureAdsPreloaded() {
        val current = _status.value
        if (current.interstitialState != AdLoadState.READY && current.interstitialState != AdLoadState.LOADING) {
            preloadInterstitial()
        }
        if (current.rewardedState != AdLoadState.READY && current.rewardedState != AdLoadState.LOADING) {
            preloadRewarded()
        }
    }

    private fun showInterstitialIfReady(
        activity: Activity,
        onAdStarted: () -> Unit = { pacingController.markShown(System.currentTimeMillis()) },
        onFinished: () -> Unit = {},
    ) {
        val current = _status.value
        val matchedObjectId = loadedInterstitialObjectId
        if (activity.isFinishing ||
            activity.isDestroyed ||
            !isNetworkAvailable() ||
            !UnityAds.isInitialized ||
            current.interstitialState != AdLoadState.READY ||
            matchedObjectId == null
        ) {
            if (current.interstitialState != AdLoadState.READY && current.interstitialState != AdLoadState.LOADING) {
                preloadInterstitial()
            }
            onFinished()
            return
        }

        if (!isShowingFullscreenAd.compareAndSet(false, true)) {
            onFinished()
            return
        }
        loadedInterstitialObjectId = null

        val showOptions = UnityAdsShowOptions().apply {
            objectId = matchedObjectId
        }
        UnityAds.show(
            activity,
            currentConfig.interstitialPlacementId,
            showOptions,
            object : IUnityAdsShowListener {
                override fun onUnityAdsShowFailure(
                    placementId: String?,
                    error: UnityAds.UnityAdsShowError?,
                    message: String?,
                ) {
                    isShowingFullscreenAd.set(false)
                    _status.update { it.copy(interstitialState = AdLoadState.IDLE) }
                    preloadInterstitial()
                    onFinished()
                }

                override fun onUnityAdsShowStart(placementId: String?) {
                    onAdStarted()
                    _status.update {
                        it.copy(interstitialsShownThisSession = it.interstitialsShownThisSession + 1)
                    }
                }

                override fun onUnityAdsShowClick(placementId: String?) = Unit

                override fun onUnityAdsShowComplete(
                    placementId: String?,
                    state: UnityAds.UnityAdsShowCompletionState?,
                ) {
                    isShowingFullscreenAd.set(false)
                    _status.update { it.copy(interstitialState = AdLoadState.IDLE) }
                    preloadInterstitial()
                    onFinished()
                }
            },
        )
    }

    /**
     * Creates a configured Unity BannerView (320x50) for non-camera / non-video screens.
     * Dispatches all listener callbacks strictly on the Android main UI thread.
     */
    fun createBannerView(
        activity: Activity,
        onLoaded: () -> Unit,
        onFailed: (String) -> Unit,
    ): BannerView? {
        if (!isNetworkAvailable() || !UnityAds.isInitialized) {
            activity.runOnUiThread {
                onFailed("Banner unavailable offline or before SDK init.")
            }
            return null
        }
        return BannerView(activity, currentConfig.bannerPlacementId, UnityBannerSize(320, 50)).apply {
            listener = object : BannerView.IListener {
                override fun onBannerLoaded(bannerAdView: BannerView?) {
                    Log.d(TAG, "Unity Banner loaded (${currentConfig.bannerPlacementId})")
                    activity.runOnUiThread { onLoaded() }
                }

                override fun onBannerShown(bannerAdView: BannerView?) = Unit
                override fun onBannerClick(bannerAdView: BannerView?) = Unit

                override fun onBannerFailedToLoad(bannerAdView: BannerView?, errorInfo: BannerErrorInfo?) {
                    val msg = errorInfo?.errorMessage ?: "Banner failed to load."
                    Log.w(TAG, "Unity Banner load failed (${currentConfig.bannerPlacementId}): $msg")
                    activity.runOnUiThread { onFailed(msg) }
                }

                override fun onBannerLeftApplication(bannerAdView: BannerView?) = Unit
            }
        }
    }
}
