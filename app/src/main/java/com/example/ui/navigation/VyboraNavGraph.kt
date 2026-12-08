package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ProFeatureKeys
import com.example.ui.components.UnityBannerAdSlot
import com.example.ui.components.findActivity
import com.example.ui.screens.AboutVyboraScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.FilterStoreScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LensEffectsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ProMembershipScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TermsAndConditionsScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.screens.VintageCamerasScreen
import com.example.ui.theme.VyboraTheme
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.PhotoEditorViewModel
import com.example.viewmodel.VideoEditorViewModel
import com.example.viewmodel.VyboraAppContainer

object VyboraRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val TERMS = "terms?fromSettings={fromSettings}"
    const val HOME = "home"
    const val FILTER_STORE = "filter_store"
    const val CAMERA = "camera"
    const val PHOTO_EDIT_TAB = "photo_edit_tab"
    const val GALLERY = "gallery"
    const val VINTAGE_CAMERAS = "vintage_cameras"
    const val LENS_EFFECTS = "lens_effects"
    const val PHOTO_EDITOR = "photo_editor?uri={uri}&filterId={filterId}&lensId={lensId}"
    const val VIDEO_EDITOR = "video_editor?uri={uri}"
    const val PRO_MEMBERSHIP = "pro_membership"
    const val SETTINGS = "settings"
    const val PRIVACY_POLICY = "privacy_policy"
    const val ABOUT = "about"

    fun terms(fromSettings: Boolean = false): String = "terms?fromSettings=$fromSettings"

    fun photoEditor(uri: Uri? = null, filterId: String? = null, lensId: String? = null): String {
        val u = uri?.let { Uri.encode(it.toString()) } ?: ""
        val f = filterId ?: ""
        val l = lensId ?: ""
        return "photo_editor?uri=$u&filterId=$f&lensId=$l"
    }

    fun videoEditor(uri: Uri? = null): String {
        val u = uri?.let { Uri.encode(it.toString()) } ?: ""
        return "video_editor?uri=$u"
    }
}

private data class BottomTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isPrimaryCamera: Boolean = false,
)

@Composable
fun VyboraApp(container: VyboraAppContainer) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.factory(context, container))
    val photoEditorViewModel: PhotoEditorViewModel = viewModel(factory = PhotoEditorViewModel.factory(context, container))
    val videoEditorViewModel: VideoEditorViewModel = viewModel(factory = VideoEditorViewModel.factory(context, container))

    val preferences by mainViewModel.preferences.collectAsStateWithLifecycle()
    val prefsLoaded by mainViewModel.prefsLoaded.collectAsStateWithLifecycle()
    val favoriteIds by mainViewModel.favoriteFilterIds.collectAsStateWithLifecycle()
    val cachedPackIds by mainViewModel.cachedPackIds.collectAsStateWithLifecycle()
    val creations by mainViewModel.creations.collectAsStateWithLifecycle()
    val membershipState by mainViewModel.membershipState.collectAsStateWithLifecycle()
    val cameraFilterState by mainViewModel.cameraFilterState.collectAsStateWithLifecycle()
    val cacheSizeMb by mainViewModel.cacheSizeMb.collectAsStateWithLifecycle()
    val statusBanner by mainViewModel.statusBanner.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearStatusBanner()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Main bottom navigation — Photo Edit replaces AI Studio while keeping all other core slots intact
    val bottomTabs = remember {
        listOf(
            BottomTabItem(VyboraRoutes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
            BottomTabItem(VyboraRoutes.FILTER_STORE, "Filters", Icons.Filled.FilterVintage, Icons.Outlined.FilterVintage),
            BottomTabItem(VyboraRoutes.CAMERA, "Camera", Icons.Filled.CameraAlt, Icons.Filled.CameraAlt, isPrimaryCamera = true),
            BottomTabItem(VyboraRoutes.PHOTO_EDIT_TAB, "Photo Edit", Icons.Filled.Tune, Icons.Outlined.Tune),
            BottomTabItem(VyboraRoutes.GALLERY, "Gallery", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary),
        )
    }

    val showBottomBar = currentRoute in setOf(
        VyboraRoutes.HOME,
        VyboraRoutes.FILTER_STORE,
        VyboraRoutes.PHOTO_EDIT_TAB,
        VyboraRoutes.GALLERY,
    )

    // Persistent Banner Ad shown everywhere EXCEPT Splash, Onboarding, Terms, Live Camera, and Video Editor
    val showBannerAd = currentRoute != null &&
        currentRoute !in setOf(
            VyboraRoutes.SPLASH,
            VyboraRoutes.ONBOARDING,
            VyboraRoutes.TERMS,
            VyboraRoutes.CAMERA,
            VyboraRoutes.VIDEO_EDITOR,
        )

    val isInterstitialFree = membershipState.isInterstitialAdFreeActive()

    val navigateWithLongSessionAd: (() -> Unit) -> Unit = { action ->
        mainViewModel.adManager.onLongSessionTransition(
            activity = activity,
            isInterstitialFree = membershipState.isInterstitialAdFreeActive(),
            onFinished = action,
        )
    }

    val navigateToGallery: (() -> Unit) -> Unit = { action ->
        mainViewModel.adManager.onGalleryEntered(
            activity = activity,
            isInterstitialFree = membershipState.isInterstitialAdFreeActive(),
            onFinished = action,
        )
    }

    VyboraTheme(
        themeMode = preferences.themeMode,
        accentStyle = preferences.accentStyle,
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBannerAd || showBottomBar) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (showBannerAd) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            UnityBannerAdSlot(
                                adManager = mainViewModel.adManager,
                                isPro = membershipState.isPro,
                                modifier = if (showBottomBar) Modifier else Modifier.navigationBarsPadding(),
                            )
                        }
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                bottomTabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (currentRoute == tab.route) return@NavigationBarItem
                                            val goToTab = {
                                                if (tab.isPrimaryCamera) {
                                                    navController.navigate(VyboraRoutes.CAMERA)
                                                } else {
                                                    navController.navigate(tab.route) {
                                                        popUpTo(navController.graph.findStartDestination().id) {
                                                            saveState = true
                                                        }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            }
                                            if (tab.route == VyboraRoutes.GALLERY) {
                                                navigateToGallery(goToTab)
                                            } else {
                                                navigateWithLongSessionAd(goToTab)
                                            }
                                        },
                                        icon = {
                                            if (tab.isPrimaryCamera) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = CircleShape,
                                                    modifier = Modifier.size(44.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = tab.selectedIcon,
                                                            contentDescription = tab.label,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    }
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            }
                                        },
                                        label = if (tab.isPrimaryCamera) null else {
                                            { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        ),
                                        modifier = Modifier.testTag("bottom_nav_${tab.route}"),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = VyboraRoutes.SPLASH,
                ) {
                    composable(VyboraRoutes.SPLASH) {
                        SplashScreen(
                            prefsLoaded = prefsLoaded,
                            preferences = preferences,
                            onNavigateOnboarding = {
                                navController.navigate(VyboraRoutes.ONBOARDING) {
                                    popUpTo(VyboraRoutes.SPLASH) { inclusive = true }
                                }
                            },
                            onNavigateTerms = {
                                navController.navigate(VyboraRoutes.terms(fromSettings = false)) {
                                    popUpTo(VyboraRoutes.SPLASH) { inclusive = true }
                                }
                            },
                            onNavigateHome = {
                                navController.navigate(VyboraRoutes.HOME) {
                                    popUpTo(VyboraRoutes.SPLASH) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(VyboraRoutes.ONBOARDING) {
                        OnboardingScreen(
                            onFinished = {
                                mainViewModel.completeOnboarding()
                                if (preferences.hasAcceptedCurrentTerms) {
                                    navController.navigate(VyboraRoutes.HOME) {
                                        popUpTo(VyboraRoutes.ONBOARDING) { inclusive = true }
                                    }
                                } else {
                                    navController.navigate(VyboraRoutes.terms(fromSettings = false)) {
                                        popUpTo(VyboraRoutes.ONBOARDING) { inclusive = true }
                                    }
                                }
                            },
                        )
                    }

                    composable(
                        route = VyboraRoutes.TERMS,
                        arguments = listOf(
                            navArgument("fromSettings") { type = NavType.BoolType; defaultValue = false },
                        ),
                    ) { entry ->
                        val fromSettings = entry.arguments?.getBoolean("fromSettings") ?: false
                        TermsAndConditionsScreen(
                            preferences = preferences,
                            requireAcceptance = !fromSettings,
                            onOpenPrivacyPolicy = { navController.navigate(VyboraRoutes.PRIVACY_POLICY) },
                            onAccept = {
                                mainViewModel.acceptCurrentTerms()
                                if (fromSettings) {
                                    navController.popBackStack()
                                } else {
                                    navController.navigate(VyboraRoutes.HOME) {
                                        popUpTo(VyboraRoutes.TERMS) { inclusive = true }
                                    }
                                }
                            },
                            onDeclineExit = {
                                if (fromSettings) {
                                    navController.popBackStack()
                                } else {
                                    activity?.finish()
                                }
                            },
                            onBack = if (fromSettings) {
                                { navController.popBackStack() }
                            } else {
                                null
                            },
                        )
                    }

                    composable(VyboraRoutes.HOME) {
                        HomeDashboardScreen(
                            favoriteFilterIds = favoriteIds,
                            recentFilterIds = preferences.recentFilterIds,
                            membershipState = membershipState,
                            recentCreations = creations,
                            adManager = mainViewModel.adManager,
                            onOpenCamera = { navigateWithLongSessionAd { navController.navigate(VyboraRoutes.CAMERA) } },
                            onOpenPhotoEditor = { uriStr ->
                                navigateWithLongSessionAd {
                                    if (uriStr != null) {
                                        navController.navigate(VyboraRoutes.photoEditor(uri = Uri.parse(uriStr)))
                                    } else {
                                        navController.navigate(VyboraRoutes.PHOTO_EDIT_TAB) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                            },
                            onOpenFilterStore = {
                                navigateWithLongSessionAd {
                                    navController.navigate(VyboraRoutes.FILTER_STORE) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            onOpenVintageCameras = { navigateWithLongSessionAd { navController.navigate(VyboraRoutes.VINTAGE_CAMERAS) } },
                            onOpenLensEffects = { navigateWithLongSessionAd { navController.navigate(VyboraRoutes.LENS_EFFECTS) } },
                            onOpenGallery = {
                                navigateToGallery {
                                    navController.navigate(VyboraRoutes.GALLERY) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onWatchAdForAdFreePass = {
                                val act = activity
                                if (act != null) {
                                    mainViewModel.watchAdForInterstitialFreePass(act)
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onUnlockAllProWithAd = {
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(
                                        activity = act,
                                        unlockKey = ProFeatureKeys.ALL_PRO_PASS,
                                        displayLabel = "24h All-PRO Access",
                                    )
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onOpenSettings = { navController.navigate(VyboraRoutes.SETTINGS) },
                            onSelectFilterForCamera = { filter ->
                                if (membershipState.isFilterUnlocked(filter)) {
                                    mainViewModel.selectCameraFilter(filter)
                                    navController.navigate(VyboraRoutes.CAMERA)
                                } else {
                                    val act = activity
                                    if (act != null) {
                                        mainViewModel.unlockWithRewardedAd(act, filter.id, filter.name) {
                                            mainViewModel.selectCameraFilter(filter)
                                            navController.navigate(VyboraRoutes.CAMERA)
                                        }
                                    } else {
                                        mainViewModel.postMessage("Unable to display ad right now.")
                                    }
                                }
                            },
                            onToggleFavorite = { mainViewModel.toggleFavorite(it) },
                        )
                    }

                    composable(VyboraRoutes.FILTER_STORE) {
                        FilterStoreScreen(
                            favoriteFilterIds = favoriteIds,
                            recentFilterIds = preferences.recentFilterIds,
                            cachedPackIds = cachedPackIds,
                            membershipState = membershipState,
                            adManager = mainViewModel.adManager,
                            onToggleFavorite = { mainViewModel.toggleFavorite(it) },
                            onCachePack = { mainViewModel.downloadAndCachePack(it) },
                            onApplyToCamera = { filter, intensity ->
                                mainViewModel.selectCameraFilter(filter, intensity)
                                navigateWithLongSessionAd { navController.navigate(VyboraRoutes.CAMERA) }
                            },
                            onApplyToEditor = { filter ->
                                navigateWithLongSessionAd { navController.navigate(VyboraRoutes.photoEditor(filterId = filter.id)) }
                            },
                            onUnlockWithRewardedAd = { key, label, onUnlocked ->
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(act, key, label, onUnlocked)
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                        )
                    }

                    composable(VyboraRoutes.VINTAGE_CAMERAS) {
                        VintageCamerasScreen(
                            favoriteCameraIds = preferences.favoriteCameraIds,
                            activeCameraId = cameraFilterState.activeVintageCamera?.id,
                            membershipState = membershipState,
                            adManager = mainViewModel.adManager,
                            onToggleFavoriteCamera = { mainViewModel.toggleFavoriteCamera(it) },
                            onUseCameraProfile = { profile ->
                                mainViewModel.selectVintageCamera(profile)
                                navigateWithLongSessionAd { navController.navigate(VyboraRoutes.CAMERA) }
                            },
                            onRequestRewardedUnlock = { key, label, onUnlocked ->
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(act, key, label, onUnlocked)
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onBack = { navigateWithLongSessionAd { navController.popBackStack() } },
                        )
                    }

                    composable(VyboraRoutes.LENS_EFFECTS) {
                        LensEffectsScreen(
                            activeLens = cameraFilterState.selectedLens,
                            activeStrength = cameraFilterState.lensStrength,
                            membershipState = membershipState,
                            adManager = mainViewModel.adManager,
                            onApplyLensToCamera = { lens, strength ->
                                mainViewModel.selectCameraLens(lens, strength)
                                navigateWithLongSessionAd { navController.navigate(VyboraRoutes.CAMERA) }
                            },
                            onApplyLensToEditor = { lens ->
                                navigateWithLongSessionAd { navController.navigate(VyboraRoutes.photoEditor(lensId = lens.id)) }
                            },
                            onRequestRewardedUnlock = { key, label, onUnlocked ->
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(act, key, label, onUnlocked)
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onBack = { navigateWithLongSessionAd { navController.popBackStack() } },
                        )
                    }

                    composable(VyboraRoutes.CAMERA) {
                        CameraScreen(
                            preferences = preferences,
                            filterState = cameraFilterState,
                            membershipState = membershipState,
                            latestCreation = creations.firstOrNull(),
                            onSelectFilter = { mainViewModel.selectCameraFilter(it) },
                            onSelectVintageCamera = { mainViewModel.selectVintageCamera(it) },
                            onSelectLens = { mainViewModel.selectCameraLens(it) },
                            onUpdateIntensity = { mainViewModel.updateCameraFilterIntensity(it) },
                            onSetCompareOriginal = { mainViewModel.setCameraCompareOriginal(it) },
                            onToggleGrid = { mainViewModel.toggleCameraGrid() },
                            onCycleTimer = { mainViewModel.cycleCameraTimer() },
                            onSavePhoto = { bmp, orig, filterName, cb ->
                                mainViewModel.saveCapturedPhoto(bmp, orig, filterName, cb)
                            },
                            onVideoSaved = { uri, name, filterName ->
                                mainViewModel.recordCapturedVideo(uri, name, filterName)
                            },
                            onPhotoCaptureMilestone = {
                                mainViewModel.adManager.onCameraPhotoCaptured(activity, membershipState.isPro)
                            },
                            onVideoRecordedMilestone = {
                                mainViewModel.adManager.onVideoStoppedInCamera(activity, membershipState.isPro)
                            },
                            onRequestRewardedUnlock = { key, label, onUnlocked ->
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(act, key, label, onUnlocked)
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onOpenGallery = { navigateToGallery { navController.navigate(VyboraRoutes.GALLERY) } },
                            onOpenPhotoEditor = { uri -> navigateWithLongSessionAd { navController.navigate(VyboraRoutes.photoEditor(uri = uri)) } },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onOpenSettings = { navController.navigate(VyboraRoutes.SETTINGS) },
                            onClose = { navigateWithLongSessionAd { navController.popBackStack() } },
                        )
                    }

                    // Dedicated Photo Edit bottom-nav destination (replaces AI Studio)
                    composable(VyboraRoutes.PHOTO_EDIT_TAB) {
                        PhotoEditorScreen(
                            viewModel = photoEditorViewModel,
                            initialUriString = null,
                            initialFilterId = null,
                            recentCreations = creations,
                            membershipState = membershipState,
                            adManager = mainViewModel.adManager,
                            showBackButton = false,
                            onRequestRewardedUnlock = { key, label, onUnlocked ->
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(act, key, label, onUnlocked)
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onPhotoSaved = {
                                mainViewModel.adManager.onPhotoSavedInEditor(membershipState.isPro, activity)
                            },
                            onToolOrEffectChanged = {
                                mainViewModel.adManager.onEditorToolChanged(activity, isInterstitialFree)
                            },
                            onBack = { navigateWithLongSessionAd { navController.popBackStack() } },
                        )
                    }

                    composable(VyboraRoutes.GALLERY) {
                        GalleryScreen(
                            creations = creations,
                            favoriteCreationIds = preferences.favoriteCreationIds,
                            adManager = mainViewModel.adManager,
                            isPro = membershipState.isPro,
                            onOpenCamera = { navigateWithLongSessionAd { navController.navigate(VyboraRoutes.CAMERA) } },
                            onEditPhoto = { uri -> navigateWithLongSessionAd { navController.navigate(VyboraRoutes.photoEditor(uri = uri)) } },
                            onEditVideo = { uri -> navigateWithLongSessionAd { navController.navigate(VyboraRoutes.videoEditor(uri = uri)) } },
                            onToggleFavoriteCreation = { mainViewModel.toggleFavoriteCreation(it) },
                            onDeleteCreation = { mainViewModel.deleteCreation(it) },
                        )
                    }

                    composable(
                        route = VyboraRoutes.PHOTO_EDITOR,
                        arguments = listOf(
                            navArgument("uri") { type = NavType.StringType; defaultValue = "" },
                            navArgument("filterId") { type = NavType.StringType; defaultValue = "" },
                            navArgument("lensId") { type = NavType.StringType; defaultValue = "" },
                        ),
                    ) { entry ->
                        val uriArg = entry.arguments?.getString("uri").orEmpty().ifBlank { null }
                        val filterArg = entry.arguments?.getString("filterId").orEmpty().ifBlank { null }
                        val lensArg = entry.arguments?.getString("lensId").orEmpty().ifBlank { null }
                        PhotoEditorScreen(
                            viewModel = photoEditorViewModel,
                            initialUriString = uriArg,
                            initialFilterId = filterArg,
                            initialLensId = lensArg,
                            recentCreations = creations,
                            membershipState = membershipState,
                            adManager = mainViewModel.adManager,
                            showBackButton = true,
                            onRequestRewardedUnlock = { key, label, onUnlocked ->
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(act, key, label, onUnlocked)
                                } else {
                                    mainViewModel.postMessage("Unable to display ad right now.")
                                }
                            },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onPhotoSaved = {
                                mainViewModel.adManager.onPhotoSavedInEditor(membershipState.isPro, activity)
                            },
                            onToolOrEffectChanged = {
                                mainViewModel.adManager.onEditorToolChanged(activity, isInterstitialFree)
                            },
                            onBack = { navigateWithLongSessionAd { navController.popBackStack() } },
                        )
                    }

                    composable(
                        route = VyboraRoutes.VIDEO_EDITOR,
                        arguments = listOf(
                            navArgument("uri") { type = NavType.StringType; defaultValue = "" },
                        ),
                    ) { entry ->
                        val uriArg = entry.arguments?.getString("uri").orEmpty().ifBlank { null }
                        VideoEditorScreen(
                            viewModel = videoEditorViewModel,
                            initialUriString = uriArg,
                            membershipState = membershipState,
                            adManager = mainViewModel.adManager,
                            onRequestRewardedUnlock = { filter, onUnlocked ->
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(act, filter.id, filter.name, onUnlocked)
                                }
                            },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onPostExportTransition = {
                                mainViewModel.adManager.onVideoStoppedInCamera(activity, membershipState.isPro)
                            },
                            onBack = { navigateWithLongSessionAd { navController.popBackStack() } },
                        )
                    }

                    composable(VyboraRoutes.PRO_MEMBERSHIP) {
                        ProMembershipScreen(
                            membershipState = membershipState,
                            adManager = mainViewModel.adManager,
                            onUnlockFeaturedPackWithAd = {
                                val act = activity
                                if (act != null) {
                                    mainViewModel.unlockWithRewardedAd(
                                        activity = act,
                                        unlockKey = ProFeatureKeys.ALL_PRO_PASS,
                                        displayLabel = "24h All-PRO Access",
                                    )
                                }
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(VyboraRoutes.SETTINGS) {
                        SettingsScreen(
                            preferences = preferences,
                            adManager = mainViewModel.adManager,
                            isPro = membershipState.isPro,
                            cacheSizeMb = cacheSizeMb,
                            cachedPacksCount = cachedPackIds.size,
                            onUpdateDefaultFrontCamera = { mainViewModel.updateDefaultFrontCamera(it) },
                            onToggleGrid = { mainViewModel.toggleCameraGrid() },
                            onUpdateDefaultFlash = { mainViewModel.updateDefaultFlashMode(it) },
                            onUpdateTimerSeconds = { mainViewModel.updateCameraTimerSeconds(it) },
                            onUpdateMirrorFront = { mainViewModel.updateMirrorFrontPhoto(it) },
                            onUpdateShutterSound = { mainViewModel.updateShutterSound(it) },
                            onUpdatePhotoQuality = { mainViewModel.updatePhotoQuality(it) },
                            onUpdateVideoQuality = { mainViewModel.updateVideoQuality(it) },
                            onUpdateSaveOriginal = { mainViewModel.updateSaveOriginalPhoto(it) },
                            onUpdateThemeMode = { mainViewModel.updateThemeMode(it) },
                            onUpdateAccentStyle = { mainViewModel.updateAccentStyle(it) },
                            onUpdateHapticFeedback = { mainViewModel.updateHapticFeedback(it) },
                            onUpdateAdPrivacy = { p, a -> mainViewModel.updateAdPrivacy(p, a) },
                            onClearCache = { mainViewModel.clearCache() },
                            onReplayOnboarding = { navController.navigate(VyboraRoutes.ONBOARDING) },
                            onOpenTerms = { navController.navigate(VyboraRoutes.terms(fromSettings = true)) },
                            onOpenPrivacyPolicy = { navController.navigate(VyboraRoutes.PRIVACY_POLICY) },
                            onOpenAbout = { navController.navigate(VyboraRoutes.ABOUT) },
                            onOpenProMembership = { navController.navigate(VyboraRoutes.PRO_MEMBERSHIP) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(VyboraRoutes.PRIVACY_POLICY) {
                        PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                    }

                    composable(VyboraRoutes.ABOUT) {
                        AboutVyboraScreen(onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
