package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ads.UnityAdManager
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.data.model.MembershipState
import com.example.data.model.VideoQualityPreset
import com.example.gpu.OffscreenPhotoRenderer
import com.example.gpu.VyboraMedia3GlEffect
import com.example.media.MediaStoreHelper
import com.example.ui.components.VyboraGradientButton
import com.example.ui.theme.VyboraBorderSubtle
import com.example.ui.theme.VyboraCyan
import com.example.ui.theme.VyboraGraphite
import com.example.ui.theme.VyboraNearBlack
import com.example.ui.theme.VyboraSuccessGreen
import com.example.ui.theme.VyboraViolet
import com.example.viewmodel.VideoEditorViewModel
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    viewModel: VideoEditorViewModel,
    initialUriString: String?,
    membershipState: MembershipState,
    adManager: UnityAdManager,
    onRequestRewardedUnlock: (FilterSpec, () -> Unit) -> Unit,
    onOpenProMembership: () -> Unit,
    onPostExportTransition: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val videoFxList = remember { FilterCatalog.videoFxFilters() }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.setSourceVideo(uri)
        }
    }

    LaunchedEffect(initialUriString) {
        if (!initialUriString.isNullOrBlank()) {
            viewModel.setSourceVideo(Uri.parse(initialUriString))
        }
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    // Bind imported video + live Media3 GPU GlEffect into ExoPlayer preview
    LaunchedEffect(state.sourceUri, state.selectedFilter.id, state.intensity) {
        val uri = state.sourceUri ?: return@LaunchedEffect
        val effects = if (state.selectedFilter.id != "original" && state.intensity > 0.01f) {
            listOf(VyboraMedia3GlEffect(state.selectedFilter, state.intensity))
        } else {
            emptyList()
        }
        exoPlayer.stop()
        exoPlayer.setVideoEffects(effects)
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VyboraNearBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        viewModel.cancelExport()
                        onBack()
                    },
                    modifier = Modifier.testTag("video_editor_back"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text("Video FX Editor", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Media3 GPU Preview & Hardware Export",
                        style = MaterialTheme.typography.labelSmall,
                        color = VyboraCyan,
                    )
                }
            }

            Button(
                onClick = {
                    viewModel.startExport {
                        onPostExportTransition()
                    }
                },
                enabled = state.sourceUri != null && !state.isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = VyboraViolet),
                modifier = Modifier.testTag("video_editor_export_button"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export MP4")
            }
        }

        // Export Progress Bar
        if (state.isExporting) {
            Surface(
                color = VyboraGraphite,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Encoding filtered video (${(state.exportProgress * 100).roundToInt()}%)...",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        IconButton(
                            onClick = { viewModel.cancelExport() },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel export", tint = Color.White)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { state.exportProgress },
                        color = VyboraViolet,
                        trackColor = VyboraBorderSubtle,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Status / Error banners
        state.statusMessage?.let { msg ->
            Surface(
                color = VyboraSuccessGreen.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, VyboraSuccessGreen),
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
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = Color.White, modifier = Modifier.weight(1f))
                    state.exportedUri?.let { uri ->
                        IconButton(
                            onClick = {
                                val intent = MediaStoreHelper.createShareIntent(context, uri, "video/mp4")
                                context.startActivity(Intent.createChooser(intent, "Share VYBORA Video"))
                            },
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share exported video", tint = VyboraCyan)
                        }
                    }
                }
            }
        }

        state.errorMessage?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // Video Preview Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(VyboraGraphite),
            contentAlignment = Alignment.Center,
        ) {
            if (state.sourceUri != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = VyboraViolet,
                        modifier = Modifier.size(56.dp),
                    )
                    Text("Import a Video Clip", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Apply VHS, Glitch, RGB Split, Film Grain, Dreamy Glow, or Mirror effects and export a new MP4 copy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    VyboraGradientButton(
                        text = "Pick Video",
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.testTag("video_editor_pick_button"),
                    )
                }
            }
        }

        // Video FX Dock
        Surface(
            color = VyboraGraphite,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Quality selector + Replace Clip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VideoQualityPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = state.exportQuality == preset,
                                onClick = { viewModel.selectExportQuality(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VyboraViolet,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Intensity Slider
                if (state.selectedFilter.id != "original") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(state.selectedFilter.name, style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = state.intensity,
                            onValueChange = { viewModel.updateIntensity(it) },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = VyboraViolet, activeTrackColor = VyboraViolet),
                            modifier = Modifier.weight(1f),
                        )
                        Text("${(state.intensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = VyboraCyan)
                    }
                }

                // Video FX Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(videoFxList, key = { it.id }) { fx ->
                        val selected = state.selectedFilter.id == fx.id
                        val unlocked = membershipState.isFilterUnlocked(fx)
                        val cm = remember(fx.id) { OffscreenPhotoRenderer.buildComposeColorMatrix(fx) }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(68.dp)
                                .clickable {
                                    if (unlocked) {
                                        viewModel.selectFilter(fx)
                                    } else {
                                        onRequestRewardedUnlock(fx) {
                                            viewModel.selectFilter(fx)
                                        }
                                    }
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) VyboraViolet else VyboraBorderSubtle,
                                        RoundedCornerShape(14.dp),
                                    ),
                            ) {
                                Image(
                                    painter = painterResource(id = fx.previewRes),
                                    contentDescription = fx.name,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = if (fx.id == "original") null else ColorFilter.colorMatrix(cm),
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (!unlocked) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(VyboraNearBlack.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                fx.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) VyboraViolet else Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
