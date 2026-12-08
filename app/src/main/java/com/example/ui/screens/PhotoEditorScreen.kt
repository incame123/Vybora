package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterFrames
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ads.UnityAdManager
import com.example.data.model.CreationItem
import com.example.data.model.CreationType
import com.example.data.model.CropAspectPreset
import com.example.data.model.DateStampStyle
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterCategory
import com.example.data.model.FilterSpec
import com.example.data.model.HslBand
import com.example.data.model.HslShift
import com.example.data.model.LensEffect
import com.example.data.model.MembershipState
import com.example.data.model.PhotoFrameStyle
import com.example.data.model.ProFeatureKeys
import com.example.gpu.OffscreenPhotoRenderer
import com.example.media.MediaStoreHelper
import com.example.ui.components.ProBadgeChip
import com.example.ui.components.VyboraGradientButton
import com.example.ui.theme.VyboraErrorRed
import com.example.ui.theme.VyboraSuccessGreen
import com.example.viewmodel.PhotoEditorViewModel
import kotlin.math.roundToInt

private enum class EditorToolGroup(val label: String, val icon: ImageVector) {
    BASIC("Crop", Icons.Filled.Crop),
    FILTERS("Filters", Icons.Filled.FilterVintage),
    LIGHT("Light", Icons.Filled.WbSunny),
    COLOR("Color", Icons.Filled.ColorLens),
    DETAIL("Detail", Icons.Filled.Tune),
    FILM_FX("Film FX", Icons.Filled.Grain),
    DESIGN("Design", Icons.Filled.FilterFrames),
}

private enum class DesignSubTab(val label: String) {
    FRAMES("Frames"),
    DATE("Date Stamp"),
    TEXT("Text"),
    STICKERS("Stickers"),
}

private val stickerPalette = listOf(
    "★" to "Star",
    "✦" to "Spark",
    "♥" to "Heart",
    "☾" to "Moon",
    "☀" to "Sun",
    "✿" to "Bloom",
    "⚡" to "Flash",
    "🎞" to "Film",
    "✨" to "Glow",
    "📷" to "Cam",
)

private val accentColorSwatches = listOf(
    0xFFFFFFFFL,
    0xFF11131BL,
    0xFFF5F2EBL,
    0xFF8B5CF6L,
    0xFF06B6D4L,
    0xFFF59E0BL,
    0xFFEF4444L,
    0xFFF472B6L,
)

@Composable
fun PhotoEditorScreen(
    viewModel: PhotoEditorViewModel,
    initialUriString: String?,
    initialFilterId: String?,
    initialLensId: String? = null,
    recentCreations: List<CreationItem> = emptyList(),
    membershipState: MembershipState,
    adManager: UnityAdManager,
    showBackButton: Boolean = false,
    onRequestRewardedUnlock: (String, String, () -> Unit) -> Unit,
    onOpenProMembership: () -> Unit,
    onPhotoSaved: () -> Unit = {},
    onToolOrEffectChanged: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var activeTool by remember { mutableStateOf(EditorToolGroup.FILTERS) }
    var filterCategory by remember { mutableStateOf(FilterCategory.ALL) }
    var selectedHslBand by remember { mutableStateOf(HslBand.RED) }
    var showHslPanel by remember { mutableStateOf(false) }
    var designSubTab by remember { mutableStateOf(DesignSubTab.FRAMES) }
    var newTextInput by remember { mutableStateOf("") }
    var newTextColor by remember { mutableStateOf(0xFFFFFFFFL) }
    var newTextMono by remember { mutableStateOf(false) }

    val hslUnlocked = membershipState.isFeatureUnlocked(ProFeatureKeys.HSL_MIXER)
    val filmFxProUnlocked = membershipState.isFeatureUnlocked(ProFeatureKeys.FILM_FX_PRO)

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.loadImage(uri, initialFilterId, initialLensId)
        }
    }

    LaunchedEffect(initialUriString, initialFilterId, initialLensId) {
        if (!initialUriString.isNullOrBlank()) {
            val parsed = Uri.parse(initialUriString)
            if (state.sourceUri != parsed) {
                viewModel.loadImage(parsed, initialFilterId, initialLensId)
            }
        } else if (!initialFilterId.isNullOrBlank() && state.previewBitmap != null) {
            viewModel.selectFilter(initialFilterId)
        }
    }

    val recentPhotos = remember(recentCreations) {
        recentCreations.filter { it.type != CreationType.VIDEO }.take(10)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .then(if (showBackButton) Modifier.navigationBarsPadding() else Modifier),
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("photo_editor_back"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.testTag("photo_editor_pick_top"),
                    ) {
                        Icon(
                            Icons.Filled.PhotoLibrary,
                            contentDescription = "Choose photo from gallery",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "Photo Edit",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (state.previewBitmap != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = state.canUndo,
                        modifier = Modifier.testTag("photo_editor_undo"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = state.canRedo,
                        modifier = Modifier.testTag("photo_editor_redo"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { viewModel.setCompareOriginal(!state.isComparingOriginal) },
                        modifier = Modifier.testTag("photo_editor_compare"),
                    ) {
                        Icon(
                            Icons.Filled.Compare,
                            contentDescription = "Before and after compare",
                            tint = if (state.isComparingOriginal) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { viewModel.resetAll() },
                        modifier = Modifier.testTag("photo_editor_reset"),
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Reset edits",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Button(
                        onClick = { viewModel.exportNewCopy { onPhotoSaved() } },
                        enabled = !state.isSaving,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("photo_editor_save"),
                    ) {
                        Text(
                            text = if (state.isSaving) "Saving..." else "Save",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Status / Error Feedback Banner
        state.statusMessage?.let { msg ->
            Surface(
                color = VyboraSuccessGreen.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = VyboraSuccessGreen,
                        modifier = Modifier.weight(1f),
                    )
                    state.savedUri?.let { uri ->
                        TextButton(
                            onClick = {
                                val intent = MediaStoreHelper.createShareIntent(context, uri, "image/jpeg")
                                runCatching { context.startActivity(Intent.createChooser(intent, "Share photo")) }
                            },
                            modifier = Modifier.testTag("photo_editor_share"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        state.errorMessage?.let { err ->
            Surface(
                color = VyboraErrorRed.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = VyboraErrorRed,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { viewModel.clearMessages() }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = VyboraErrorRed, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Empty / Gallery Picker State OR Active Photo Canvas
        if (state.previewBitmap == null && !state.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "Open a Photo to Edit",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Crop, adjust light, color & HSL, add film grain, light leaks, frames, stickers, text, and date stamps — your original photo stays untouched.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        VyboraGradientButton(
                            text = "Select from Gallery",
                            leadingIcon = {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("photo_editor_pick_button"),
                        )
                    }
                }

                if (recentPhotos.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    Text(
                        text = "Reopen Recent Photos",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(recentPhotos, key = { it.id }) { item ->
                            Surface(
                                onClick = { viewModel.loadImage(Uri.parse(item.uriString)) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.size(76.dp),
                            ) {
                                AsyncImage(
                                    model = item.uriString,
                                    contentDescription = item.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Spacious Live Photo Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                state.previewBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Edited photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (state.isLoading || state.isSaving) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }

                if (state.isComparingOriginal) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "BEFORE (ORIGINAL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Tool Controls Panel
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)) {
                    // Tool-specific workspace
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(172.dp),
                    ) {
                        when (activeTool) {
                            EditorToolGroup.BASIC -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.rotate90()
                                                onToolOrEffectChanged()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f).testTag("edit_rotate_90"),
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Rotate", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.toggleFlipHorizontal()
                                                onToolOrEffectChanged()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f).testTag("edit_flip_h"),
                                        ) {
                                            Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Flip H", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.toggleFlipVertical()
                                                onToolOrEffectChanged()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f).testTag("edit_flip_v"),
                                        ) {
                                            Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Flip V", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }

                                    EditorSlider(
                                        label = "Straighten",
                                        value = state.editState.straightenDegrees,
                                        valueRange = -45f..45f,
                                        valueText = "${state.editState.straightenDegrees.roundToInt()}°",
                                        onDragStart = { viewModel.snapshotBeforeSliderDrag() },
                                        onValueChange = { viewModel.updateStraighten(it) },
                                    )

                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(CropAspectPreset.entries) { preset ->
                                            FilterChip(
                                                selected = state.editState.cropPreset == preset,
                                                onClick = {
                                                    viewModel.selectCropPreset(preset)
                                                    onToolOrEffectChanged()
                                                },
                                                label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) },
                                            )
                                        }
                                    }
                                }
                            }

                            EditorToolGroup.FILTERS -> {
                                val filters = remember(filterCategory) { FilterCatalog.byCategory(filterCategory) }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        items(FilterCategory.entries) { cat ->
                                            FilterChip(
                                                selected = filterCategory == cat,
                                                onClick = { filterCategory = cat },
                                                label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.height(30.dp),
                                            )
                                        }
                                    }

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        items(filters, key = { it.id }) { filter ->
                                            val selected = state.editState.filterId == filter.id
                                            val unlocked = membershipState.isFilterUnlocked(filter)
                                            val matrix = remember(filter.id) { OffscreenPhotoRenderer.buildComposeColorMatrix(filter) }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .width(66.dp)
                                                    .clickable {
                                                        if (unlocked) {
                                                            viewModel.selectFilter(filter.id)
                                                            onToolOrEffectChanged()
                                                        } else {
                                                            onRequestRewardedUnlock(filter.id, filter.name) {
                                                                viewModel.selectFilter(filter.id)
                                                            }
                                                        }
                                                    },
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(58.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .border(
                                                            width = if (selected) 2.dp else 1.dp,
                                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                            shape = RoundedCornerShape(12.dp),
                                                        ),
                                                ) {
                                                    Image(
                                                        painter = painterResource(id = filter.previewRes),
                                                        contentDescription = filter.name,
                                                        contentScale = ContentScale.Crop,
                                                        colorFilter = if (filter.id == "original") null else ColorFilter.colorMatrix(matrix),
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                    if (!unlocked) {
                                                        Icon(
                                                            Icons.Filled.Lock,
                                                            contentDescription = "Locked",
                                                            tint = Color.White,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(4.dp)
                                                                .size(12.dp),
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = filter.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }

                                    if (state.editState.filterId != "original") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text("Intensity", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Slider(
                                                value = state.editState.filterIntensity,
                                                onValueChange = {
                                                    viewModel.snapshotBeforeSliderDrag()
                                                    viewModel.updateFilterIntensity(it)
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text("${(state.editState.filterIntensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            EditorToolGroup.LIGHT -> {
                                val adj = state.editState.adjustments
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    EditorSlider("Brightness", adj.brightness, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(brightness = it))
                                    }
                                    EditorSlider("Exposure", adj.exposure, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(exposure = it))
                                    }
                                    EditorSlider("Contrast", adj.contrast, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(contrast = it))
                                    }
                                    EditorSlider("Highlights", adj.highlights, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(highlights = it))
                                    }
                                    EditorSlider("Shadows", adj.shadows, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(shadows = it))
                                    }
                                    EditorSlider("Whites", adj.whites, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(whites = it))
                                    }
                                    EditorSlider("Blacks", adj.blacks, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(blacks = it))
                                    }
                                }
                            }

                            EditorToolGroup.COLOR -> {
                                val adj = state.editState.adjustments
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = !showHslPanel,
                                            onClick = { showHslPanel = false },
                                            label = { Text("Balance", style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.height(30.dp),
                                        )
                                        FilterChip(
                                            selected = showHslPanel,
                                            onClick = {
                                                if (hslUnlocked) {
                                                    showHslPanel = true
                                                    onToolOrEffectChanged()
                                                } else {
                                                    onRequestRewardedUnlock(
                                                        ProFeatureKeys.HSL_MIXER,
                                                        "7-Band HSL Color Mixer",
                                                    ) {
                                                        showHslPanel = true
                                                    }
                                                }
                                            },
                                            leadingIcon = if (!hslUnlocked) {
                                                { Icon(Icons.Filled.Lock, contentDescription = "PRO", modifier = Modifier.size(13.dp)) }
                                            } else null,
                                            label = { Text("HSL Channels", style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.height(30.dp),
                                        )
                                    }

                                    if (!showHslPanel) {
                                        EditorSlider("Saturation", adj.saturation, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(saturation = it))
                                        }
                                        EditorSlider("Temperature", adj.temperature, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(temperature = it))
                                        }
                                        EditorSlider("Tint", adj.tint, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(tint = it))
                                        }
                                        EditorSlider("Vibrance", adj.vibrance, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(vibrance = it))
                                        }
                                    } else {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(HslBand.entries) { band ->
                                                val sel = band == selectedHslBand
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(band.swatchColor))
                                                        .border(
                                                            width = if (sel) 2.5.dp else 1.dp,
                                                            color = if (sel) Color.White else Color.Transparent,
                                                            shape = CircleShape,
                                                        )
                                                        .clickable { selectedHslBand = band },
                                                )
                                            }
                                        }
                                        val currentShift = adj.hslShifts[selectedHslBand] ?: HslShift()
                                        EditorSlider("${selectedHslBand.label} Hue", currentShift.hue, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateHslBand(selectedHslBand, currentShift.copy(hue = it))
                                        }
                                        EditorSlider("${selectedHslBand.label} Sat", currentShift.saturation, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateHslBand(selectedHslBand, currentShift.copy(saturation = it))
                                        }
                                        EditorSlider("${selectedHslBand.label} Lum", currentShift.luminance, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateHslBand(selectedHslBand, currentShift.copy(luminance = it))
                                        }
                                    }
                                }
                            }

                            EditorToolGroup.DETAIL -> {
                                val adj = state.editState.adjustments
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    EditorSlider("Sharpness", adj.sharpness, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(sharpness = it))
                                    }
                                    EditorSlider("Clarity", adj.clarity, -1f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(clarity = it))
                                    }
                                    EditorSlider("Blur", adj.blur, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(blur = it))
                                    }
                                    EditorSlider("Vignette", adj.vignette, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(vignette = it))
                                    }
                                }
                            }

                            EditorToolGroup.FILM_FX -> {
                                val adj = state.editState.adjustments
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text("Lens Effect", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(LensEffect.entries) { lens ->
                                            val lensUnlocked = membershipState.isLensUnlocked(lens)
                                            FilterChip(
                                                selected = state.editState.lensEffect == lens,
                                                onClick = {
                                                    if (lensUnlocked) {
                                                        viewModel.selectLensEffect(lens)
                                                        onToolOrEffectChanged()
                                                    } else {
                                                        onRequestRewardedUnlock(lens.unlockKey, "${lens.label} Lens") {
                                                            viewModel.selectLensEffect(lens)
                                                        }
                                                    }
                                                },
                                                leadingIcon = if (!lensUnlocked) {
                                                    { Icon(Icons.Filled.Lock, contentDescription = "PRO lens", modifier = Modifier.size(13.dp)) }
                                                } else null,
                                                label = { Text(lens.label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.height(30.dp),
                                            )
                                        }
                                    }
                                    if (state.editState.lensEffect != LensEffect.NONE) {
                                        EditorSlider("Lens Strength", state.editState.lensStrength, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateLensStrength(it)
                                        }
                                    }
                                    EditorSlider("Film Grain", adj.grain, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(grain = it))
                                    }
                                    EditorSlider("Film Fade", adj.fade, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                        viewModel.updateAdjustments(adj.copy(fade = it))
                                    }
                                    if (filmFxProUnlocked) {
                                        EditorSlider("Light Leak", adj.lightLeak, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(lightLeak = it))
                                        }
                                        EditorSlider("Bloom Glow", adj.bloom, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(bloom = it))
                                        }
                                        EditorSlider("Film Dust", adj.dust, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(dust = it))
                                        }
                                        EditorSlider("Film Scratches", adj.scratches, 0f..1f, onDragStart = { viewModel.snapshotBeforeSliderDrag() }) {
                                            viewModel.updateAdjustments(adj.copy(scratches = it))
                                        }
                                    } else {
                                        Surface(
                                            onClick = {
                                                onRequestRewardedUnlock(
                                                    ProFeatureKeys.FILM_FX_PRO,
                                                    "Analog Film FX Suite",
                                                ) {}
                                            },
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Light Leak, Bloom, Dust & Scratches",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        "Watch a short video to unlock for 24h",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                ProBadgeChip(isUnlocked = false)
                                            }
                                        }
                                    }
                                }
                            }

                            EditorToolGroup.DESIGN -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        DesignSubTab.entries.forEach { tab ->
                                            FilterChip(
                                                selected = designSubTab == tab,
                                                onClick = {
                                                    if (designSubTab != tab) {
                                                        designSubTab = tab
                                                        onToolOrEffectChanged()
                                                    }
                                                },
                                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.height(30.dp),
                                            )
                                        }
                                    }

                                    when (designSubTab) {
                                        DesignSubTab.FRAMES -> {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(PhotoFrameStyle.entries) { style ->
                                                    val frameUnlocked = membershipState.isFrameUnlocked(style)
                                                    FilterChip(
                                                        selected = state.editState.frameStyle == style,
                                                        onClick = {
                                                            if (frameUnlocked) {
                                                                viewModel.selectFrameStyle(style)
                                                                onToolOrEffectChanged()
                                                            } else {
                                                                onRequestRewardedUnlock(
                                                                    style.unlockKey,
                                                                    "${style.label} Frame",
                                                                ) {
                                                                    viewModel.selectFrameStyle(style)
                                                                }
                                                            }
                                                        },
                                                        leadingIcon = if (!frameUnlocked) {
                                                            { Icon(Icons.Filled.Lock, contentDescription = "PRO frame", modifier = Modifier.size(13.dp)) }
                                                        } else null,
                                                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                                                    )
                                                }
                                            }
                                            if (state.editState.frameStyle != PhotoFrameStyle.NONE) {
                                                EditorSlider(
                                                    label = "Border Width",
                                                    value = state.editState.borderWidthFraction,
                                                    valueRange = 0.02f..0.12f,
                                                    valueText = "${(state.editState.borderWidthFraction * 100).roundToInt()}%",
                                                    onDragStart = { viewModel.snapshotBeforeSliderDrag() },
                                                    onValueChange = { viewModel.updateBorderWidth(it) },
                                                )
                                                if (state.editState.frameStyle == PhotoFrameStyle.CLASSIC_WHITE) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        accentColorSwatches.forEach { argb ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(26.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color(argb))
                                                                    .border(
                                                                        width = if (state.editState.borderColorArgb == argb) 2.dp else 1.dp,
                                                                        color = MaterialTheme.colorScheme.primary,
                                                                        shape = CircleShape,
                                                                    )
                                                                    .clickable { viewModel.updateBorderColor(argb) },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        DesignSubTab.DATE -> {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(DateStampStyle.entries) { style ->
                                                    val stampUnlocked = membershipState.isDateStampUnlocked(style)
                                                    FilterChip(
                                                        selected = state.editState.dateStampStyle == style,
                                                        onClick = {
                                                            if (stampUnlocked) {
                                                                viewModel.selectDateStamp(style)
                                                                onToolOrEffectChanged()
                                                            } else {
                                                                onRequestRewardedUnlock(
                                                                    style.unlockKey,
                                                                    "${style.label} Stamp",
                                                                ) {
                                                                    viewModel.selectDateStamp(style)
                                                                }
                                                            }
                                                        },
                                                        leadingIcon = if (!stampUnlocked) {
                                                            { Icon(Icons.Filled.Lock, contentDescription = "PRO date stamp", modifier = Modifier.size(13.dp)) }
                                                        } else null,
                                                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                                                    )
                                                }
                                            }
                                        }

                                        DesignSubTab.TEXT -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                OutlinedTextField(
                                                    value = newTextInput,
                                                    onValueChange = { newTextInput = it },
                                                    placeholder = { Text("Add caption...", style = MaterialTheme.typography.bodySmall) },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Button(
                                                    onClick = {
                                                        viewModel.addTextOverlay(newTextInput, newTextColor, newTextMono)
                                                        newTextInput = ""
                                                    },
                                                    enabled = newTextInput.isNotBlank(),
                                                    shape = RoundedCornerShape(12.dp),
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = "Add text", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                accentColorSwatches.take(6).forEach { argb ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(argb))
                                                            .border(
                                                                if (newTextColor == argb) 2.dp else 1.dp,
                                                                MaterialTheme.colorScheme.primary,
                                                                CircleShape,
                                                            )
                                                            .clickable { newTextColor = argb },
                                                    )
                                                }
                                                FilterChip(
                                                    selected = newTextMono,
                                                    onClick = { newTextMono = !newTextMono },
                                                    label = { Text("Mono", style = MaterialTheme.typography.labelSmall) },
                                                    modifier = Modifier.height(28.dp),
                                                )
                                            }
                                            state.editState.textOverlays.forEach { item ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = "\"${item.text}\"",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Slider(
                                                        value = item.yFraction,
                                                        onValueChange = { y ->
                                                            viewModel.updateTextOverlay(item.id) { it.copy(yFraction = y) }
                                                        },
                                                        valueRange = 0.12f..0.92f,
                                                        modifier = Modifier.width(110.dp),
                                                    )
                                                    IconButton(
                                                        onClick = { viewModel.removeTextOverlay(item.id) },
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Remove text", tint = VyboraErrorRed, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }

                                        DesignSubTab.STICKERS -> {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(stickerPalette) { (symbol, label) ->
                                                    Surface(
                                                        onClick = { viewModel.addStickerOverlay(symbol, label) },
                                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                                        shape = RoundedCornerShape(12.dp),
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                        ) {
                                                            Text(symbol, style = MaterialTheme.typography.titleMedium)
                                                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                }
                                            }
                                            state.editState.stickerOverlays.forEach { sticker ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text("${sticker.symbol} ${sticker.label}", style = MaterialTheme.typography.labelSmall)
                                                    Slider(
                                                        value = sticker.scale,
                                                        onValueChange = { s ->
                                                            viewModel.updateStickerOverlay(sticker.id) { it.copy(scale = s) }
                                                        },
                                                        valueRange = 0.5f..2.2f,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    IconButton(
                                                        onClick = { viewModel.removeStickerOverlay(sticker.id) },
                                                        modifier = Modifier.size(28.dp),
                                                    ) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "Remove sticker", tint = VyboraErrorRed, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom 7-category Tool Rail
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    ) {
                        items(EditorToolGroup.entries) { group ->
                            val selected = activeTool == group
                            Surface(
                                onClick = {
                                    if (activeTool != group) {
                                        activeTool = group
                                        onToolOrEffectChanged()
                                    }
                                },
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("photo_editor_tool_${group.name.lowercase()}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = group.icon,
                                        contentDescription = group.label,
                                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = group.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String? = null,
    onDragStart: () -> Unit,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Slider(
            value = value,
            valueRange = valueRange,
            onValueChange = {
                onDragStart()
                onValueChange(it)
            },
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText ?: "${(value * 100).roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(36.dp),
            textAlign = TextAlign.End,
        )
    }
}
