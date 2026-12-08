package com.example.ads

import com.example.BuildConfig

data class UnityAdsConfig(
    val gameId: String,
    val testMode: Boolean,
    val rewardedPlacementId: String = BuildConfig.UNITY_AD_UNIT_REWARDED,
    val interstitialPlacementId: String = BuildConfig.UNITY_AD_UNIT_INTERSTITIAL,
    val bannerPlacementId: String = BuildConfig.UNITY_AD_UNIT_BANNER,
) {
    companion object {
        // Ultra-light, user-friendly ad pacing constants
        const val GLOBAL_INTERSTITIAL_COOLDOWN_MS = 180_000L       // Minimum 3 min between any two interstitials
        const val GALLERY_MIN_ENTRIES = 5                          // Show 1 interstitial only after 5..6 Gallery entries
        const val GALLERY_MAX_ENTRIES = 6

        const val EDITOR_TOOL_MIN_CHANGES = 18                     // Rare threshold between 18..24 tool/effect changes
        const val EDITOR_TOOL_MAX_CHANGES = 24
        const val EDITOR_INTERSTITIAL_COOLDOWN_MS = 270_000L       // At least 4.5 min between editor interstitials
        const val EDITOR_TOOL_RANDOM_CHANCE = 0.55f                // ~55% chance at threshold; naturally 1-3 max in long edits
        const val MAX_EDITOR_INTERSTITIALS_PER_SESSION = 3

        const val LONG_SESSION_INTERVAL_MS = 540_000L              // 9 min continuous usage before rare random check
        const val LONG_SESSION_RETRY_DELAY_MS = 180_000L           // Wait 3 min before rolling again if skipped
        const val LONG_SESSION_RANDOM_CHANCE = 0.25f               // Low ~25% chance on natural transitions

        const val VIDEO_STOP_MIN_COUNT = 5                         // 1 Rewarded Ad only after 5..6 recorded videos
        const val VIDEO_STOP_MAX_COUNT = 6
        const val MAX_INTERSTITIALS_PER_SESSION = 5

        fun resolve(customGameId: String = "", @Suppress("UNUSED_PARAMETER") testModeOverride: Boolean = false): UnityAdsConfig {
            val prodId = BuildConfig.UNITY_ADS_GAME_ID_PROD.trim()
            val effectiveGameId = when {
                customGameId.isNotBlank() -> customGameId.trim()
                prodId.isNotBlank() -> prodId
                else -> BuildConfig.UNITY_ADS_GAME_ID_TEST
            }
            // Test mode is OFF whenever a live Unity Game ID is configured so APKs serve real ads
            val effectiveTestMode = prodId.isBlank()
            return UnityAdsConfig(
                gameId = effectiveGameId,
                testMode = effectiveTestMode,
            )
        }
    }
}
