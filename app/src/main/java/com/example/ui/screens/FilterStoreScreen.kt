package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ads.UnityAdManager
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterCategory
import com.example.data.model.FilterSpec
import com.example.data.model.MembershipState
import com.example.ui.components.FilterPreviewCard
import kotlin.math.roundToInt

private enum class QuickFilterScope { ALL, PRO, FAVORITES, RECENT }

@Composable
fun FilterStoreScreen(
    favoriteFilterIds: Set<String>,
    recentFilterIds: List<String>,
    cachedPackIds: Set<String>,
    membershipState: MembershipState,
    adManager: UnityAdManager,
    onToggleFavorite: (String) -> Unit,
    onCachePack: (String) -> Unit,
    onApplyToCamera: (FilterSpec, Float) -> Unit,
    onApplyToEditor: (FilterSpec) -> Unit,
    onUnlockWithRewardedAd: (String, String, () -> Unit) -> Unit,
    onOpenProMembership: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedScope by remember { mutableStateOf(QuickFilterScope.ALL) }
    var selectedCategory by remember { mutableStateOf(FilterCategory.ALL) }
    var selectedFilter by remember { mutableStateOf<FilterSpec?>(null) }
    var lastSelectedFilter by remember { mutableStateOf<FilterSpec?>(null) }
    var previewIntensity by remember { mutableFloatStateOf(0.88f) }

    val proFilters = remember { FilterCatalog.proFilters() }

    val selectOrToggleFilter: (FilterSpec, Boolean) -> Unit = { filter, unlocked ->
        if (unlocked) {
            if (selectedFilter?.id == filter.id) {
                selectedFilter = null
            } else {
                selectedFilter = filter
                lastSelectedFilter = filter
                previewIntensity = filter.defaultIntensity
            }
        } else {
            onUnlockWithRewardedAd(filter.id, filter.name) {
                selectedFilter = filter
                lastSelectedFilter = filter
                previewIntensity = filter.defaultIntensity
            }
        }
    }

    val displayedFilters = remember(searchQuery, selectedScope, selectedCategory, favoriteFilterIds, recentFilterIds) {
        val base = when (selectedScope) {
            QuickFilterScope.PRO -> proFilters
            QuickFilterScope.FAVORITES -> FilterCatalog.filters.filter { favoriteFilterIds.contains(it.id) }
            QuickFilterScope.RECENT -> recentFilterIds.mapNotNull { id -> FilterCatalog.filters.firstOrNull { it.id == id } }
            QuickFilterScope.ALL -> FilterCatalog.byCategory(selectedCategory)
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) base else base.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.category.label.contains(q, ignoreCase = true) ||
                it.description.contains(q, ignoreCase = true)
        }
    }

    val showTopProShowcase = selectedScope == QuickFilterScope.ALL &&
        selectedCategory == FilterCategory.ALL &&
        searchQuery.isBlank()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        // Unified scrollable grid: Header, Search, Category Chips, PRO Showcase & Filter Cards all scroll together
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = if (selectedFilter != null) 184.dp else 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Header + Search (scrolls away cleanly when scrolling down)
            item(
                key = "filters_header_and_search",
                span = { GridItemSpan(2) },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column {
                        Text(
                            text = "Filters Library",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${FilterCatalog.filters.size - 1} film & cinema presets • ${proFilters.size} PRO looks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search filters, film styles, moods...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("filter_search_input"),
                    )
                }
            }

            // 2. PRO + Favorites + Recent + Category Chip Strip (scrolls with page)
            item(
                key = "filters_category_chips",
                span = { GridItemSpan(2) },
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    item {
                        FilterChip(
                            selected = selectedScope == QuickFilterScope.PRO,
                            onClick = {
                                selectedScope = if (selectedScope == QuickFilterScope.PRO) QuickFilterScope.ALL else QuickFilterScope.PRO
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (selectedScope == QuickFilterScope.PRO) Color.White else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text("PRO (${proFilters.size})", fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiary,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier.testTag("filter_chip_pro"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedScope == QuickFilterScope.FAVORITES,
                            onClick = {
                                selectedScope = if (selectedScope == QuickFilterScope.FAVORITES) QuickFilterScope.ALL else QuickFilterScope.FAVORITES
                            },
                            leadingIcon = { Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Favorites") },
                            modifier = Modifier.testTag("filter_chip_favorites"),
                        )
                    }
                    if (recentFilterIds.isNotEmpty()) {
                        item {
                            FilterChip(
                                selected = selectedScope == QuickFilterScope.RECENT,
                                onClick = {
                                    selectedScope = if (selectedScope == QuickFilterScope.RECENT) QuickFilterScope.ALL else QuickFilterScope.RECENT
                                },
                                leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Recent") },
                                modifier = Modifier.testTag("filter_chip_recent"),
                            )
                        }
                    }
                    items(FilterCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedScope == QuickFilterScope.ALL && selectedCategory == cat,
                            onClick = {
                                selectedScope = QuickFilterScope.ALL
                                selectedCategory = cat
                            },
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("filter_cat_${cat.name.lowercase()}"),
                        )
                    }
                }
            }

            // 3. Subtle non-affiliation visual style disclaimer (scrolls with page)
            if (selectedCategory == FilterCategory.KODAK_INSPIRED ||
                selectedCategory == FilterCategory.FUJI_INSPIRED ||
                selectedCategory == FilterCategory.ALL
            ) {
                item(
                    key = "filters_visual_disclaimer",
                    span = { GridItemSpan(2) },
                ) {
                    Text(
                        text = FilterCatalog.VISUAL_STYLE_DISCLAIMER,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 4. Dedicated PRO Signature Collection Showcase right at the top
            if (showTopProShowcase) {
                item(
                    key = "pro_signature_top_section",
                    span = { GridItemSpan(2) },
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pro_filters_top_section"),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = "PRO Signature Filters",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier
                                                .padding(6.dp)
                                                .size(18.dp),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "PRO Signature Filters",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Portra, CineStill, Teal & Orange, Aerochrome & more",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { selectedScope = QuickFilterScope.PRO },
                                    modifier = Modifier.testTag("pro_section_see_all"),
                                ) {
                                    Text(
                                        text = "See All",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                            }

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(proFilters, key = { "pro_top_${it.id}" }) { filter ->
                                    val unlocked = membershipState.isFilterUnlocked(filter)
                                    FilterPreviewCard(
                                        filter = filter,
                                        isFavorite = favoriteFilterIds.contains(filter.id),
                                        isUnlocked = unlocked,
                                        remainingHours = membershipState.remainingUnlockHours(filter.id, filter.packId),
                                        isSelected = selectedFilter?.id == filter.id,
                                        onSelect = { selectOrToggleFilter(filter, unlocked) },
                                        onToggleFavorite = { onToggleFavorite(filter.id) },
                                        modifier = Modifier.width(154.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                item(
                    key = "all_filters_section_header",
                    span = { GridItemSpan(2) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "All Filters (Free & PRO)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${displayedFilters.size} presets",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 5. Filter Grid or Empty State
            if (displayedFilters.isEmpty()) {
                item(
                    key = "filters_empty_state",
                    span = { GridItemSpan(2) },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "No matching filters",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Try another keyword or clear your category filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(displayedFilters, key = { it.id }) { filter ->
                    val unlocked = membershipState.isFilterUnlocked(filter)
                    FilterPreviewCard(
                        filter = filter,
                        isFavorite = favoriteFilterIds.contains(filter.id),
                        isUnlocked = unlocked,
                        remainingHours = membershipState.remainingUnlockHours(filter.id, filter.packId),
                        isSelected = selectedFilter?.id == filter.id,
                        onSelect = { selectOrToggleFilter(filter, unlocked) },
                        onToggleFavorite = { onToggleFavorite(filter.id) },
                    )
                }
            }
        }

        // Docked Live Adjustment & Apply Bar — appears ONLY after user taps/selects a filter
        val dockFilter = selectedFilter ?: lastSelectedFilter
        AnimatedVisibility(
            visible = selectedFilter != null && dockFilter != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            if (dockFilter != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("filter_selected_action_bar"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dockFilter.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = dockFilter.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${(previewIntensity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                            IconButton(
                                onClick = { selectedFilter = null },
                                modifier = Modifier.testTag("filter_dismiss_action_bar"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close filter options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Slider(
                            value = previewIntensity,
                            onValueChange = { previewIntensity = it },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onApplyToEditor(dockFilter) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("filter_apply_editor"),
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Photo Edit")
                            }
                            Button(
                                onClick = { onApplyToCamera(dockFilter, previewIntensity) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("filter_apply_camera"),
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Use in Camera", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
