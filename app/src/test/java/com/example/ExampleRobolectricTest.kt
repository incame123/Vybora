package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.VyboraDatabase
import com.example.data.local.VyboraRepository
import com.example.data.model.AccentColorStyle
import com.example.data.model.AdjustmentParams
import com.example.data.model.AppThemeMode
import com.example.data.model.CreationType
import com.example.data.model.CropAspectPreset
import com.example.data.model.DateStampStyle
import com.example.data.model.FlashPreference
import com.example.data.model.LensEffect
import com.example.data.model.PhotoEditState
import com.example.data.model.PhotoFrameStyle
import com.example.data.model.StickerOverlayItem
import com.example.data.model.TermsPolicy
import com.example.data.model.TextOverlayItem
import com.example.gpu.OffscreenPhotoRenderer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: VyboraDatabase
    private lateinit var repository: VyboraRepository
    private lateinit var preferencesRepository: UserPreferencesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, VyboraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = VyboraRepository(context, database)
        preferencesRepository = UserPreferencesRepository(context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun appNameMatchesVyboraIdentity() {
        val appName = context.getString(R.string.app_name)
        assertEquals("VYBORA", appName)
    }

    @Test
    fun repository_persistsFavoritesAndPackCache() = runBlocking {
        repository.toggleFavorite("retro_kodak_94", currentlyFavorite = false)
        assertTrue(repository.favoriteFilterIds.first().contains("retro_kodak_94"))

        repository.toggleFavorite("retro_kodak_94", currentlyFavorite = true)
        assertFalse(repository.favoriteFilterIds.first().contains("retro_kodak_94"))

        repository.cacheFilterPack("pack_cinema_pro")
        assertTrue(repository.cachedPackIds.first().contains("pack_cinema_pro"))

        repository.clearPackCache()
        assertFalse(repository.cachedPackIds.first().contains("pack_cinema_pro"))
    }

    @Test
    fun repository_enforcesSingleUseRewardedAdTransactions() = runBlocking {
        val firstGrant = repository.grantVerifiedRewardedUnlock(
            unlockKey = "vhs_camcorder",
            transactionId = "unity_tx_001",
            durationMillis = 24L * 60L * 60L * 1000L,
        )
        assertTrue("First verified reward should be granted", firstGrant)

        val duplicateGrant = repository.grantVerifiedRewardedUnlock(
            unlockKey = "vhs_camcorder",
            transactionId = "unity_tx_001",
            durationMillis = 24L * 60L * 60L * 1000L,
        )
        assertFalse("Duplicate reward transaction must be rejected", duplicateGrant)

        val activeUnlocks = repository.observeActiveRewardedUnlocks().first()
        assertTrue(activeUnlocks.containsKey("vhs_camcorder"))
    }

    @Test
    fun repository_recordsCreations() = runBlocking {
        repository.recordCreation(
            uri = Uri.parse("content://media/external/images/media/101"),
            displayName = "VYBORA_2026_TEST.jpg",
            type = CreationType.PHOTO,
            filterName = "Cine Teal",
            notes = "Captured with VYBORA Camera",
        )
        val creations = repository.creations.first()
        assertEquals(1, creations.size)
        assertEquals("VYBORA_2026_TEST.jpg", creations.first().displayName)
        assertEquals(CreationType.PHOTO, creations.first().type)
        assertEquals("Cine Teal", creations.first().filterName)
    }

    @Test
    fun preferences_persistsTermsVersionSettingsAndFavorites() = runBlocking {
        preferencesRepository.recordTermsAccepted(TermsPolicy.CURRENT_VERSION)
        preferencesRepository.setThemeMode(AppThemeMode.AMOLED_BLACK)
        preferencesRepository.setAccentStyle(AccentColorStyle.STUDIO_CYAN)
        preferencesRepository.setDefaultFlashMode(FlashPreference.AUTO)
        preferencesRepository.setSaveOriginalPhoto(true)
        preferencesRepository.setShutterSoundEnabled(false)
        preferencesRepository.setHapticFeedbackEnabled(false)
        preferencesRepository.recordRecentFilter("kodak_golden_warm")
        preferencesRepository.toggleFavoriteCamera("cam_golden_film")
        preferencesRepository.toggleFavoriteCreation(101L)

        val prefs = preferencesRepository.preferencesFlow.first()
        assertTrue(prefs.hasAcceptedCurrentTerms)
        assertEquals(TermsPolicy.CURRENT_VERSION, prefs.acceptedTermsVersion)
        assertEquals(AppThemeMode.AMOLED_BLACK, prefs.themeMode)
        assertEquals(AccentColorStyle.STUDIO_CYAN, prefs.accentStyle)
        assertEquals(FlashPreference.AUTO, prefs.defaultFlashMode)
        assertTrue(prefs.saveOriginalPhoto)
        assertFalse(prefs.shutterSoundEnabled)
        assertFalse(prefs.hapticFeedbackEnabled)
        assertEquals("kodak_golden_warm", prefs.recentFilterIds.firstOrNull())
        assertTrue(prefs.favoriteCameraIds.contains("cam_golden_film"))
        assertTrue(prefs.favoriteCreationIds.contains(101L))
    }

    @Test
    fun offscreenPhotoRenderer_rendersFullPhotoEditPipelineSafely() = runBlocking {
        val source = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(90, 130, 180))

        val editState = PhotoEditState(
            filterId = "kodak_golden_warm",
            filterIntensity = 0.85f,
            lensEffect = LensEffect.FISHEYE,
            lensStrength = 0.4f,
            adjustments = AdjustmentParams(
                brightness = 0.1f,
                contrast = 0.15f,
                highlights = -0.1f,
                shadows = 0.2f,
                vibrance = 0.25f,
                grain = 0.2f,
                vignette = 0.3f,
                fade = 0.1f,
            ),
            rotationDegrees = 0,
            straightenDegrees = 5f,
            flipHorizontal = true,
            flipVertical = false,
            cropPreset = CropAspectPreset.SQUARE,
            frameStyle = PhotoFrameStyle.POLAROID,
            borderWidthFraction = 0.04f,
            borderColorArgb = 0xFFF5F2EC,
            dateStampStyle = DateStampStyle.RETRO_ORANGE,
            textOverlays = listOf(TextOverlayItem(id = 1L, text = "VYBORA")),
            stickerOverlays = listOf(StickerOverlayItem(id = 2L, symbol = "✦", label = "Spark")),
        )

        val rendered = OffscreenPhotoRenderer.renderPhoto(
            source = source,
            editState = editState,
            compareOriginal = false,
            includeExportDecorations = true,
        )

        assertTrue("Rendered bitmap width should be positive", rendered.width > 0)
        assertTrue("Rendered bitmap height should be positive", rendered.height > 0)
        assertTrue("Polaroid frame should add vertical margin", rendered.height > rendered.width)
        rendered.recycle()

        // Verify all DateStampStyles and PhotoFrameStyles render cleanly with valid date formats
        DateStampStyle.entries.forEach { stamp ->
            val out = OffscreenPhotoRenderer.renderPhoto(
                source = source,
                editState = PhotoEditState(dateStampStyle = stamp),
            )
            assertTrue(out.width > 0 && out.height > 0)
            if (out !== source) out.recycle()
        }
        PhotoFrameStyle.entries.forEach { frame ->
            val out = OffscreenPhotoRenderer.renderPhoto(
                source = source,
                editState = PhotoEditState(frameStyle = frame),
            )
            assertTrue(out.width > 0 && out.height > 0)
            if (out !== source) out.recycle()
        }

        source.recycle()
    }
}
