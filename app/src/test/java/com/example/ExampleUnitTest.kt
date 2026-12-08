package com.example

import com.example.ads.UnityAdsConfig
import com.example.data.model.AdjustmentParams
import com.example.data.model.AppPreferences
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterCategory
import com.example.data.model.HslBand
import com.example.data.model.HslShift
import com.example.data.model.LensEffect
import com.example.data.model.MembershipState
import com.example.data.model.MembershipTier
import com.example.data.model.TermsPolicy
import com.example.gpu.ResolvedUniforms
import com.example.gpu.VyboraGlShader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun filterCatalog_preservesLegacyIdsAndProvidesDistinctExpandedCollections() {
        val filters = FilterCatalog.filters
        assertTrue("Expected at least 40 filters", filters.size >= 40)
        assertEquals("Filter IDs must be unique", filters.size, filters.map { it.id }.toSet().size)

        // All 19 original filter IDs must remain intact for user favorites & history
        val legacyIds = listOf(
            "original",
            "retro_kodak_94",
            "vintage_amber",
            "film_grain_raw",
            "cinema_teal",
            "anamorphic_leak",
            "polaroid_instant",
            "analog_400",
            "dreamy_mist",
            "velvet_dream_pro",
            "mono_noir",
            "silver_cinema_pro",
            "golden_warm",
            "arctic_cool",
            "y2k_flash",
            "vhs_camcorder",
            "rgb_split_pulse",
            "cyber_glitch",
            "mirror_kaleido",
        )
        legacyIds.forEach { legacyId ->
            assertEquals("Legacy filter missing: $legacyId", legacyId, FilterCatalog.byId(legacyId).id)
        }

        val requiredCategories = listOf(
            FilterCategory.VINTAGE_FILM,
            FilterCategory.KODAK_INSPIRED,
            FilterCategory.FUJI_INSPIRED,
            FilterCategory.CINEMATIC,
            FilterCategory.FLASH_DISPOSABLE,
            FilterCategory.PORTRAIT,
            FilterCategory.AESTHETIC,
            FilterCategory.MONOCHROME,
            FilterCategory.SUMMER_TRAVEL,
            FilterCategory.NIGHT,
            FilterCategory.VHS_Y2K,
        )
        requiredCategories.forEach { category ->
            val inCategory = FilterCatalog.filters.filter { it.category == category }
            assertTrue("Category ${category.label} should have at least 2 filters", inCategory.size >= 2)
        }

        assertTrue(FilterCatalog.packs.size >= 4)
        assertTrue(FilterCatalog.trendingFilters().isNotEmpty())
        assertTrue(FilterCatalog.weeklyFeaturedFilters().isNotEmpty())
        assertTrue(FilterCatalog.videoFxFilters().isNotEmpty())
        assertTrue(FilterCatalog.VISUAL_STYLE_DISCLAIMER.contains("no official affiliation", ignoreCase = true))
    }

    @Test
    fun vintageCameras_areDistinctAndLinkedToValidFilters() {
        val cameras = FilterCatalog.vintageCameras
        assertTrue("Expected at least 10 vintage camera profiles", cameras.size >= 10)
        assertEquals("Vintage camera IDs must be unique", cameras.size, cameras.map { it.id }.toSet().size)
        cameras.forEach { camera ->
            assertTrue(camera.name.isNotBlank())
            assertTrue(camera.subtitle.isNotBlank())
            assertTrue(camera.filterId.isNotBlank())
            assertEquals(camera.filterId, camera.toFilterSpec().id)
        }
    }

    @Test
    fun resolvedUniforms_mapsExtendedAdjustmentsHslAndLensEffects() {
        val cinematic = FilterCatalog.byId("cinema_teal")
        val compared = ResolvedUniforms.from(
            filter = cinematic,
            intensity = 1f,
            adjustments = AdjustmentParams(
                brightness = 0.5f,
                contrast = 0.4f,
                highlights = -0.3f,
                shadows = 0.4f,
                dust = 0.5f,
                scratches = 0.4f,
            ),
            lensEffect = LensEffect.FISHEYE,
            lensStrength = 0.8f,
            compareOriginal = true,
        )
        assertEquals(0f, compared.intensity, 0.0001f)
        assertEquals(1f, compared.contrast, 0.0001f)
        assertEquals(0, compared.lensType)
        assertEquals(0f, compared.dust, 0.0001f)

        val adjusted = ResolvedUniforms.from(
            filter = FilterCatalog.byId("original"),
            intensity = 0.9f,
            adjustments = AdjustmentParams(
                exposure = 0.5f,
                highlights = -0.35f,
                shadows = 0.45f,
                whites = 0.2f,
                blacks = -0.2f,
                tint = 0.25f,
                vibrance = 0.4f,
                sharpness = 0.5f,
                clarity = 0.6f,
                blur = 0.25f,
                dust = 0.35f,
                scratches = 0.45f,
                hslShifts = mapOf(HslBand.RED to HslShift(hue = 0.5f, saturation = 0.3f, luminance = -0.2f)),
            ),
            lensEffect = LensEffect.SWIRL,
            lensStrength = 0.7f,
            compareOriginal = false,
        )
        assertEquals(1f, adjusted.intensity, 0.0001f)
        assertTrue(adjusted.exposure > 0f)
        assertTrue(adjusted.highlights < 0f)
        assertTrue(adjusted.shadows > 0f)
        assertTrue(adjusted.clarity > 0f)
        assertTrue(adjusted.blur > 0f)
        assertTrue(adjusted.dust > 0f)
        assertTrue(adjusted.scratches > 0f)
        assertEquals(LensEffect.SWIRL.shaderType, adjusted.lensType)
        assertEquals(0.7f, adjusted.lensStrength, 0.0001f)
        assertTrue(adjusted.hslActive)
        assertEquals(21, adjusted.hslPacked.size)
        assertEquals(0.5f, adjusted.hslPacked[0], 0.0001f)
        assertEquals(0.3f, adjusted.hslPacked[1], 0.0001f)
        assertEquals(-0.2f, adjusted.hslPacked[2], 0.0001f)
    }

    @Test
    fun termsPolicy_requiresCurrentVersionAcceptance() {
        val defaultPrefs = AppPreferences()
        assertFalse(defaultPrefs.hasAcceptedCurrentTerms)

        val outdatedPrefs = AppPreferences(acceptedTermsVersion = "0.9")
        assertFalse(outdatedPrefs.hasAcceptedCurrentTerms)

        val acceptedPrefs = AppPreferences(
            acceptedTermsVersion = TermsPolicy.CURRENT_VERSION,
            termsAcceptedAtMillis = 1_700_000_000_000L,
        )
        assertTrue(acceptedPrefs.hasAcceptedCurrentTerms)
    }

    @Test
    fun membershipState_gatesPremiumAndHonorsRewardedUnlockWindow() {
        val now = 1_700_000_000_000L
        val freeFilter = FilterCatalog.filters.first { !it.isPremium }
        val premiumFilter = FilterCatalog.filters.first { it.isPremium }

        val freeState = MembershipState(tier = MembershipTier.FREE)
        assertTrue(freeState.isFilterUnlocked(freeFilter, now))
        assertFalse(freeState.isFilterUnlocked(premiumFilter, now))
        assertEquals(0, freeState.remainingUnlockHours(premiumFilter.id, premiumFilter.packId, now))

        val unlockedByFilter = freeState.copy(
            activeRewardedUnlocks = mapOf(premiumFilter.id to now + (3L * 60L * 60L * 1000L)),
        )
        assertTrue(unlockedByFilter.isFilterUnlocked(premiumFilter, now))
        assertTrue(unlockedByFilter.remainingUnlockHours(premiumFilter.id, premiumFilter.packId, now) >= 3)

        val unlockedByPack = freeState.copy(
            activeRewardedUnlocks = mapOf("pack:${premiumFilter.packId}" to now + (2L * 60L * 60L * 1000L)),
        )
        assertTrue(unlockedByPack.isFilterUnlocked(premiumFilter, now))

        val expired = freeState.copy(
            activeRewardedUnlocks = mapOf(premiumFilter.id to now - 1000L),
        )
        assertFalse(expired.isFilterUnlocked(premiumFilter, now))
    }

    @Test
    fun unityAdsConfig_usesLiveGameIdAndDisablesTestMode() {
        val defaultConfig = UnityAdsConfig.resolve(customGameId = "", testModeOverride = true)
        assertEquals("6240405", defaultConfig.gameId)
        assertFalse("Test mode must be disabled when live Game ID is configured", defaultConfig.testMode)
        assertTrue(defaultConfig.rewardedPlacementId.isNotBlank())
        assertEquals("Fi", defaultConfig.interstitialPlacementId)
        assertTrue(defaultConfig.bannerPlacementId.isNotBlank())

        val customConfig = UnityAdsConfig.resolve(customGameId = "5999999", testModeOverride = false)
        assertEquals("5999999", customConfig.gameId)
        assertFalse(customConfig.testMode)
    }

    @Test
    fun interstitialPacingController_enforcesUltraLightGalleryVideoEditorAndLongSessionRules() {
        var nextRandomRoll = 0.20f
        val pacing = com.example.ads.InterstitialPacingController(
            globalCooldownMs = 180_000L,
            galleryMinEntries = 5,
            galleryMaxEntries = 6,
            editorMinChanges = 18,
            editorMaxChanges = 24,
            editorCooldownMs = 270_000L,
            editorRandomChance = 0.55f,
            maxEditorPerSession = 3,
            longSessionIntervalMs = 540_000L,
            longSessionRetryDelayMs = 180_000L,
            longSessionRandomChance = 0.25f,
            videoStopMinCount = 5,
            videoStopMaxCount = 6,
            maxPerSession = 5,
            randomFloat = { nextRandomRoll },
            randomThreshold = { min, _ -> min },
        )
        var now = 1_000_000L

        // 1. Camera photo capture NEVER shows any ad
        repeat(10) {
            assertFalse("Photo capture must never trigger ads", pacing.recordCameraCapture(now))
            now += 2_000L
        }

        // 2. Video stop: 1..4 = no ad, 5th (every 5..6) = Rewarded Ad
        repeat(4) {
            assertFalse("Videos 1..4 must not show ad", pacing.recordVideoStopShouldShowRewarded())
        }
        assertTrue("5th video stop must trigger Rewarded Ad", pacing.recordVideoStopShouldShowRewarded())
        repeat(4) {
            assertFalse("Next 1..4 videos must not show ad", pacing.recordVideoStopShouldShowRewarded())
        }
        assertTrue("10th video stop must trigger Rewarded Ad", pacing.recordVideoStopShouldShowRewarded())

        // 3. Gallery entry: NO ad on 1..4 entries, 1 Interstitial on 5th entry
        repeat(4) {
            assertFalse("Gallery entries 1..4 must not trigger interstitial", pacing.shouldShowGalleryEntryInterstitial(now))
            now += 10_000L
        }
        assertTrue("5th Gallery entry should trigger 1 interstitial", pacing.shouldShowGalleryEntryInterstitial(now))
        pacing.markGalleryInterstitialShown(now)

        // 4. Photo Editor tool/effect changes: 18..24 changes + 4.5m cooldown + random roll
        now += 200_000L // beyond 3m global cooldown
        repeat(17) {
            assertFalse("Editor changes below 18 should not trigger", pacing.recordEditorToolChange(now))
        }
        nextRandomRoll = 0.25f // < 0.55 -> triggers on 18th change
        assertTrue("18th editor change should trigger when random roll passes", pacing.recordEditorToolChange(now))
        pacing.markEditorInterstitialShown(now)

        // Blocked during 4.5m editor cooldown even after 18 changes
        now += 190_000L
        repeat(18) { assertFalse("Blocked during 4.5m editor cooldown", pacing.recordEditorToolChange(now)) }

        // 5. Long session natural transition: blocked before 9m, triggers rarely (~25%) after 9m
        assertFalse("Long session ad blocked before 9m", pacing.recordLongSessionTransition(now + 120_000L))
        now += 560_000L
        nextRandomRoll = 0.15f // < 0.25 -> triggers
        assertTrue("Long session ad triggers rarely after 9m", pacing.recordLongSessionTransition(now))
        pacing.markShown(now)
    }

    @Test
    fun membershipState_tracksThreeAdTwentyFourHourInterstitialFreePass() {
        val now = 1_700_000_000_000L
        val step0 = MembershipState(interstitialAdFreeWatchedCount = 0, interstitialAdFreeUntilMillis = 0L)
        assertFalse(step0.isInterstitialAdFreeActive(now))
        assertEquals(0, step0.effectiveAdFreeProgress(now))

        val step2 = MembershipState(interstitialAdFreeWatchedCount = 2, interstitialAdFreeUntilMillis = 0L)
        assertFalse(step2.isInterstitialAdFreeActive(now))
        assertEquals(2, step2.effectiveAdFreeProgress(now))

        val active24h = MembershipState(
            interstitialAdFreeWatchedCount = 3,
            interstitialAdFreeUntilMillis = now + 24L * 60L * 60L * 1000L,
        )
        assertTrue(active24h.isInterstitialAdFreeActive(now))
        assertEquals(3, active24h.effectiveAdFreeProgress(now))
        assertTrue(active24h.formattedAdFreeRemaining(now).contains("24h"))

        // After 24h expires, pass turns off and progress resets cleanly to 0/3
        val expired = active24h.copy(interstitialAdFreeUntilMillis = now - 1_000L)
        assertFalse(expired.isInterstitialAdFreeActive(now))
        assertEquals(0, expired.effectiveAdFreeProgress(now))
    }

    @Test
    fun cameraAspectMode_containsPopularPhotoAndVideoRatios() {
        val labels = com.example.camera.CameraAspectMode.entries.map { it.label }
        assertEquals(listOf("9:16", "16:9", "4:5", "3:4", "1:1", "Full"), labels)
    }

    @Test
    fun membershipState_curatedProSetAndAllPassUnlock() {
        val now = 1_700_000_000_000L
        val freeState = MembershipState(tier = MembershipTier.FREE)

        // Curated PRO counts: keep majority free while highlighting signature PRO filters up front
        assertEquals(18, FilterCatalog.filters.count { it.isPremium })
        assertEquals(18, FilterCatalog.proFilters().size)
        assertEquals(2, FilterCatalog.vintageCameras.count { it.isPremium })
        assertEquals(2, LensEffect.entries.count { it.isPremium })
        assertEquals(1, com.example.data.model.PhotoFrameStyle.entries.count { it.isPremium })
        assertEquals(0, com.example.data.model.DateStampStyle.entries.count { it.isPremium })

        val proCamera = FilterCatalog.vintageCameras.first { it.isPremium }
        val freeCamera = FilterCatalog.vintageCameras.first { !it.isPremium }
        val proLens = LensEffect.entries.first { it.isPremium }
        val freeLens = LensEffect.entries.first { !it.isPremium }

        assertTrue(freeState.isVintageCameraUnlocked(freeCamera, now))
        assertFalse(freeState.isVintageCameraUnlocked(proCamera, now))
        assertTrue(freeState.isLensUnlocked(freeLens, now))
        assertFalse(freeState.isLensUnlocked(proLens, now))
        assertFalse(freeState.isFrameUnlocked(com.example.data.model.PhotoFrameStyle.POLAROID, now))
        assertTrue(freeState.isFrameUnlocked(com.example.data.model.PhotoFrameStyle.CLASSIC_WHITE, now))
        assertTrue(freeState.isDateStampUnlocked(com.example.data.model.DateStampStyle.RETRO_ORANGE, now))
        assertFalse(freeState.isFeatureUnlocked(com.example.data.model.ProFeatureKeys.HSL_MIXER, now))

        // 24h All-PRO Pass unlocks every gated feature at once
        val allPassState = freeState.copy(
            activeRewardedUnlocks = mapOf(
                com.example.data.model.ProFeatureKeys.ALL_PRO_PASS to now + (24L * 60L * 60L * 1000L),
            ),
        )
        assertTrue(allPassState.isVintageCameraUnlocked(proCamera, now))
        assertTrue(allPassState.isLensUnlocked(proLens, now))
        assertTrue(allPassState.isFrameUnlocked(com.example.data.model.PhotoFrameStyle.POLAROID, now))
        assertTrue(allPassState.isFeatureUnlocked(com.example.data.model.ProFeatureKeys.HSL_MIXER, now))
        assertTrue(allPassState.isFeatureUnlocked(com.example.data.model.ProFeatureKeys.FILM_FX_PRO, now))
    }

    @Test
    fun rotaryZoomMath_logarithmicRoundTripAndPresets() {
        val norm = com.example.ui.components.RotaryZoomMath.zoomToNormalized(2.0f, 0.5f, 8.0f)
        assertEquals(0.5f, norm, 0.001f)
        val roundTrip = com.example.ui.components.RotaryZoomMath.normalizedToZoom(norm, 0.5f, 8.0f)
        assertEquals(2.0f, roundTrip, 0.001f)

        val presets = com.example.ui.components.RotaryZoomMath.buildPresets(0.5f, 5.0f)
        assertEquals(listOf(0.5f, 1f, 2f, 3f), presets)
        assertEquals(".5x", com.example.ui.components.RotaryZoomMath.formatZoomLabel(0.5f, compact = true))
        assertEquals("1.4x", com.example.ui.components.RotaryZoomMath.formatZoomLabel(1.4f, compact = false))
    }

    @Test
    fun glShaders_compileValidUniformDeclarationsForOesAnd2d() {
        val oes = VyboraGlShader.buildFragmentShader(externalOes = true)
        val tex2d = VyboraGlShader.buildFragmentShader(externalOes = false)
        assertTrue(oes.contains("GL_OES_EGL_image_external"))
        assertTrue(oes.contains("samplerExternalOES uTexture"))
        assertTrue(tex2d.contains("sampler2D uTexture"))
        assertTrue(oes.contains("uniform float uIntensity"))
        assertTrue(oes.contains("uniform int uLensType"))
        assertTrue(oes.contains("uniform vec3 uHslBands[7]"))
        assertTrue(tex2d.contains("uniform float uScanlines"))
        assertTrue(tex2d.contains("uniform float uDust"))
        assertTrue(tex2d.contains("uniform float uScratches"))
        assertTrue(tex2d.contains("uniform float uClarity"))
        assertTrue(tex2d.contains("uniform float uBlur"))
        assertTrue(tex2d.contains("uniform float uSepia"))
        assertTrue(tex2d.contains("uniform float uInfrared"))
        assertTrue(tex2d.contains("uniform float uHalation"))
        assertTrue(tex2d.contains("uniform float uSplitTealOrange"))
    }

    @Test
    fun signature22Filters_areAllPresentInterleavedUpFrontAndMappedToShaderUniforms() {
        val signature22Ids = listOf(
            "portra_400_pro",
            "cinestill_800t_pro",
            "superia_400",
            "ilford_hp5_plus",
            "polaroid_600",
            "disposable_90s",
            "kodachrome_64_pro",
            "golden_hour_leak_pro",
            "super_8mm_cinema_pro",
            "vhs_glitch_1995",
            "dreamy_halation_pro",
            "lomo_lca_pro",
            "teal_orange_blockbuster_pro",
            "moody_noir",
            "anamorphic_night_pro",
            "dune_desert_pro",
            "nordic_cold",
            "wes_pastel_pro",
            "y2k_cyber_cam",
            "sepia_antique_1920",
            "infrared_aerochrome_pro",
            "faded_matte",
        )
        signature22Ids.forEach { id ->
            assertEquals("Signature filter missing: $id", id, FilterCatalog.byId(id).id)
        }

        // Verify PRO filters are interleaved near the front right after Original
        val firstTen = FilterCatalog.filters.take(11).drop(1)
        val proInFirstTen = firstTen.count { it.isPremium }
        val freeInFirstTen = firstTen.count { !it.isPremium }
        assertEquals(5, proInFirstTen)
        assertEquals(5, freeInFirstTen)

        // Verify dedicated shader parameters resolve cleanly
        val cineUniforms = ResolvedUniforms.from(FilterCatalog.byId("cinestill_800t_pro"), 1f)
        assertTrue(cineUniforms.halation > 0.5f)
        val aeroUniforms = ResolvedUniforms.from(FilterCatalog.byId("infrared_aerochrome_pro"), 1f)
        assertTrue(aeroUniforms.infrared > 0.8f)
        val sepiaUniforms = ResolvedUniforms.from(FilterCatalog.byId("sepia_antique_1920"), 1f)
        assertTrue(sepiaUniforms.sepia > 0.8f)
        val tealOrangeUniforms = ResolvedUniforms.from(FilterCatalog.byId("teal_orange_blockbuster_pro"), 1f)
        assertTrue(tealOrangeUniforms.splitTealOrange > 0.8f)
        val anamorphicUniforms = ResolvedUniforms.from(FilterCatalog.byId("anamorphic_night_pro"), 1f)
        assertTrue(anamorphicUniforms.splitTealOrange < -0.7f)
    }
}
