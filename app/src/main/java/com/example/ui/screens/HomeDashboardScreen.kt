package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CameraRoll
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.LensBlur
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ads.UnityAdManager
import com.example.data.model.CreationItem
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.data.model.MembershipState
import com.example.data.model.ProFeatureKeys
import com.example.ui.components.FilterPreviewCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.VyboraGradientButton
import com.example.ui.components.VyboraWordmark
import com.example.ui.theme.VyboraSuccessGreen

@Composable
fun HomeDashboardScreen(
    favoriteFilterIds: Set<String>,
    recentFilterIds: List<String>,
    membershipState: MembershipState,
    recentCreations: List<CreationItem>,
    adManager: UnityAdManager,
    onOpenCamera: () -> Unit,
    onOpenPhotoEditor: (String?) -> Unit,
    onOpenFilterStore: () -> Unit,
    onOpenVintageCameras: () -> Unit,
    onOpenLensEffects: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenProMembership: () -> Unit,
    onWatchAdForAdFreePass: () -> Unit = {},
    onUnlockAllProWithAd: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onSelectFilterForCamera: (FilterSpec) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val featuredFilters = remember { FilterCatalog.weeklyFeaturedFilters() }
    val recentFilters = remember(recentFilterIds) {
        recentFilterIds.mapNotNull { id -> FilterCatalog.filters.firstOrNull { it.id == id } }.take(6)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 1. Clean Top Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VyboraWordmark()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onOpenProMembership,
                        modifier = Modifier.testTag("home_pro_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = "VYBORA Pro Info",
                            tint = Color(0xFFF59E0B),
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }

        // 1b. Top 3-Ad 24h Interstitial-Free Pass Card
        if (!membershipState.isPro) {
            item {
                InterstitialAdFreePassCard(
                    membershipState = membershipState,
                    onWatchAd = onWatchAdForAdFreePass,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }

        // 2. Main Hero Section — Capture the Moment
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(196.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenCamera)
                    .testTag("home_hero_card"),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_portrait_1796659405508),
                    contentDescription = "VYBORA Camera Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Black.copy(alpha = 0.25f),
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Capture the Moment",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Real-time film filters, vintage cameras & precision photo editing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxWidth(0.76f),
                        )
                    }

                    VyboraGradientButton(
                        text = "Open Camera",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = onOpenCamera,
                        modifier = Modifier.testTag("home_open_camera_cta"),
                    )
                }
            }
        }

        // 3. 2x3 Main Feature Shortcuts (Camera, Photo Edit, Filters, Vintage Cameras, Lens Effects, Gallery)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HomeShortcutTile(
                        title = "Camera",
                        icon = Icons.Filled.CameraAlt,
                        onClick = onOpenCamera,
                        modifier = Modifier.weight(1f).testTag("home_shortcut_camera"),
                    )
                    HomeShortcutTile(
                        title = "Photo Edit",
                        icon = Icons.Filled.Tune,
                        onClick = { onOpenPhotoEditor(null) },
                        modifier = Modifier.weight(1f).testTag("home_shortcut_photo_edit"),
                    )
                    HomeShortcutTile(
                        title = "Filters",
                        icon = Icons.Filled.FilterVintage,
                        onClick = onOpenFilterStore,
                        modifier = Modifier.weight(1f).testTag("home_shortcut_filters"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HomeShortcutTile(
                        title = "Vintage",
                        icon = Icons.Filled.CameraRoll,
                        onClick = onOpenVintageCameras,
                        modifier = Modifier.weight(1f).testTag("home_shortcut_vintage"),
                    )
                    HomeShortcutTile(
                        title = "Lens FX",
                        icon = Icons.Filled.LensBlur,
                        onClick = onOpenLensEffects,
                        modifier = Modifier.weight(1f).testTag("home_shortcut_lens"),
                    )
                    HomeShortcutTile(
                        title = "Gallery",
                        icon = Icons.Filled.PhotoLibrary,
                        onClick = onOpenGallery,
                        modifier = Modifier.weight(1f).testTag("home_shortcut_gallery"),
                    )
                }
            }
        }

        // 4. Featured Filters Rail
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Featured Filters",
                    actionText = "See All",
                    onActionClick = onOpenFilterStore,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(featuredFilters, key = { it.id }) { filter ->
                        FilterPreviewCard(
                            filter = filter,
                            isFavorite = favoriteFilterIds.contains(filter.id),
                            isUnlocked = membershipState.isFilterUnlocked(filter),
                            remainingHours = membershipState.remainingUnlockHours(filter.id, filter.packId),
                            onSelect = { onSelectFilterForCamera(filter) },
                            onToggleFavorite = { onToggleFavorite(filter.id) },
                            modifier = Modifier.width(142.dp),
                        )
                    }
                }
            }
        }

        // 5. Recently Used Presets (shown when available)
        if (recentFilters.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Recently Used",
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(recentFilters, key = { it.id }) { filter ->
                            Surface(
                                onClick = { onSelectFilterForCamera(filter) },
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FilterVintage,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = filter.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Recent Creations Strip
        if (recentCreations.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Recent Creations",
                        actionText = "Gallery",
                        onActionClick = onOpenGallery,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(recentCreations.take(8), key = { it.id }) { creation ->
                            Surface(
                                onClick = { onOpenPhotoEditor(creation.uriString) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.size(92.dp),
                            ) {
                                AsyncImage(
                                    model = creation.uriString,
                                    contentDescription = creation.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Banner Ad is pinned persistently in the app Scaffold bottom bar
    }
}

@Composable
private fun InterstitialAdFreePassCard(
    membershipState: MembershipState,
    onWatchAd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isActive = membershipState.isInterstitialAdFreeActive()
    val progress = membershipState.effectiveAdFreeProgress()
    val remainingLabel = membershipState.formattedAdFreeRemaining()
    val accentColor = if (isActive) VyboraSuccessGreen else MaterialTheme.colorScheme.primary

    Surface(
        onClick = onWatchAd,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.2.dp,
            color = accentColor.copy(alpha = if (isActive) 0.75f else 0.50f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_ad_free_pass_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            accentColor.copy(alpha = 0.16f),
                            MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ),
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = accentColor.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isActive) Icons.Filled.CheckCircle else Icons.Filled.Shield,
                                contentDescription = "24h No Interstitial Ads",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isActive) "24h No Pop-Up Ads Active" else "24h No Interstitial Ads",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isActive) {
                                "Interstitial ads paused • ${remainingLabel.ifBlank { "24h" }} left"
                            } else {
                                "Watch 3 short ads to remove pop-up ads for 24h ($progress/3)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) VyboraSuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("home_ad_free_watch_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (isActive) Icons.Filled.CheckCircle else Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isActive) "Active" else "$progress/3",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // 3-step visual progress bar (1/3 -> 2/3 -> 3/3)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(3) { stepIndex ->
                    val filled = stepIndex < progress
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (filled) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeShortcutTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.height(84.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
