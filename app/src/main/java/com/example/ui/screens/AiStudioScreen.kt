package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiAspectOption
import com.example.ai.AiImagePreset
import com.example.ai.AiVisionMode
import com.example.data.model.FilterCatalog
import com.example.data.model.FilterSpec
import com.example.ui.components.VyboraGradientButton
import com.example.ui.theme.VyboraBorderSubtle
import com.example.ui.theme.VyboraCyan
import com.example.ui.theme.VyboraGraphite
import com.example.ui.theme.VyboraNearBlack
import com.example.ui.theme.VyboraSuccessGreen
import com.example.ui.theme.VyboraViolet
import com.example.ui.theme.VyboraWarningAmber
import com.example.viewmodel.AiStudioTab
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.AiTaskState

@Composable
fun AiStudioScreen(
    viewModel: AiStudioViewModel,
    onApplySuggestedFilter: (FilterSpec, Float) -> Unit,
    onOpenSavedInEditor: (Uri) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshConnectivity()
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.loadSelectedPhoto(uri)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VyboraNearBlack),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = VyboraCyan)
                        Text("VYBORA AI Studio", style = MaterialTheme.typography.headlineSmall)
                    }
                    Text(
                        "Powered securely by Firebase AI Logic • EXIF stripped before upload",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Offline Notice (core camera & local editing remain usable offline)
        if (!state.isOnline) {
            item {
                Surface(
                    color = VyboraWarningAmber.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, VyboraWarningAmber),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.CloudOff, contentDescription = null, tint = VyboraWarningAmber)
                        Text(
                            "Offline: AI Studio needs an internet connection. Your live camera, filters, and local editors work fully offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Mode Tabs (AI Image Studio vs Vision Insights)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AiStudioTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    Surface(
                        color = if (selected) VyboraViolet else VyboraGraphite,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) VyboraViolet else VyboraBorderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.selectTab(tab) }
                            .testTag("ai_tab_${tab.name}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        // Photo Selection Card
        item {
            Surface(
                color = VyboraGraphite,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, VyboraBorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.selectedPhotoBitmap != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                    ) {
                        Image(
                            bitmap = state.selectedPhotoBitmap!!.asImageBitmap(),
                            contentDescription = "Selected photo for AI Studio",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        IconButton(
                            onClick = { viewModel.clearSelectedPhoto() },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(VyboraNearBlack.copy(alpha = 0.7f)),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove photo", tint = Color.White)
                        }
                        Surface(
                            color = VyboraNearBlack.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = if (state.hasConsentedForCurrentPhoto) "Upload consent given" else "Consent required before upload",
                                style = MaterialTheme.typography.labelSmall,
                                color = VyboraCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .padding(18.dp)
                            .testTag("ai_pick_photo_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = null,
                            tint = VyboraCyan,
                            modifier = Modifier.size(34.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Select a Photo (Optional for Prompt Gen)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Pick a photo to transform, enhance, get filter picks, or write captions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Tab-specific Controls
        if (state.activeTab == AiStudioTab.IMAGE_STUDIO) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Style Transformation Presets", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiImagePreset.entries) { preset ->
                            FilterChip(
                                selected = state.selectedPreset == preset,
                                onClick = { viewModel.selectImagePreset(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = VyboraGraphite,
                                    selectedContainerColor = VyboraViolet,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }

                    if (state.selectedPhotoBitmap == null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Ratio:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AiAspectOption.entries.forEach { ratio ->
                                FilterChip(
                                    selected = state.selectedAspect == ratio,
                                    onClick = { viewModel.selectAspect(ratio) },
                                    label = { Text(ratio.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VyboraCyan,
                                        selectedLabelColor = VyboraNearBlack,
                                    ),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.promptText,
                        onValueChange = { viewModel.updatePrompt(it) },
                        label = {
                            Text(
                                if (state.selectedPhotoBitmap != null) {
                                    "Custom edit instruction (optional — overrides preset)"
                                } else {
                                    "Describe the image to create..."
                                },
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_prompt_input"),
                    )

                    VyboraGradientButton(
                        text = if (state.selectedPhotoBitmap != null) {
                            "Transform Photo with AI"
                        } else {
                            "Generate Image with AI"
                        },
                        onClick = { viewModel.requestRunImageGenerationOrEdit() },
                        enabled = state.taskState !is AiTaskState.Loading,
                        leadingIcon = {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_run_image_button"),
                    )
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Creative Vision Assistant", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AiVisionMode.entries) { mode ->
                            FilterChip(
                                selected = state.selectedVisionMode == mode,
                                onClick = { viewModel.selectVisionMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = VyboraGraphite,
                                    selectedContainerColor = VyboraCyan,
                                    selectedLabelColor = VyboraNearBlack,
                                ),
                                modifier = Modifier.testTag("ai_vision_mode_${mode.name}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.promptText,
                        onValueChange = { viewModel.updatePrompt(it) },
                        label = { Text("Optional context (e.g., moody rooftop portrait, vintage summer)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    VyboraGradientButton(
                        text = "Run ${state.selectedVisionMode.label}",
                        onClick = { viewModel.requestRunVisionInsight() },
                        enabled = state.taskState !is AiTaskState.Loading,
                        leadingIcon = {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_run_vision_button"),
                    )
                }
            }
        }

        // Result / Loading / Error Section
        item {
            when (val task = state.taskState) {
                is AiTaskState.Idle -> Unit

                is AiTaskState.Loading -> {
                    Surface(
                        color = VyboraGraphite,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, VyboraViolet.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = VyboraCyan)
                            Text(task.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                is AiTaskState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "AI Request Error",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = task.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                        }
                    }
                }

                is AiTaskState.ImageSuccess -> {
                    Surface(
                        color = VyboraGraphite,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, VyboraCyan.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("AI Studio Output", style = MaterialTheme.typography.titleMedium, color = VyboraCyan)
                            Image(
                                bitmap = task.resultBitmap.asImageBitmap(),
                                contentDescription = "AI generated result",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(300.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                            state.savedMessage?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = VyboraSuccessGreen)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { viewModel.saveGeneratedImage() },
                                    enabled = !state.isSavingResult,
                                    colors = ButtonDefaults.buttonColors(containerColor = VyboraViolet),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_save_image_button"),
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (state.isSavingResult) "Saving..." else "Save to Gallery")
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.saveGeneratedImage { savedUri ->
                                            onOpenSavedInEditor(savedUri)
                                        }
                                    },
                                    enabled = !state.isSavingResult,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Edit Photo")
                                }
                            }
                        }
                    }
                }

                is AiTaskState.VisionSuccess -> {
                    val result = task.result
                    Surface(
                        color = VyboraGraphite,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, VyboraViolet.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(result.headline, style = MaterialTheme.typography.titleLarge, color = VyboraCyan)
                            if (result.summary.isNotBlank()) {
                                Text(result.summary, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (result.highlights.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    result.highlights.forEach { bullet ->
                                        Surface(
                                            color = VyboraNearBlack.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = "• $bullet",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (result.suggestedFilters.isNotEmpty()) {
                                Text("Recommended VYBORA Filters", style = MaterialTheme.typography.titleSmall)
                                result.suggestedFilters.forEach { rec ->
                                    Surface(
                                        color = VyboraNearBlack.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, VyboraBorderSubtle),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "${rec.filterName} (${rec.recommendedIntensity}%)",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    rec.reason,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = {
                                                    val spec = FilterCatalog.byId(rec.filterId)
                                                    onApplySuggestedFilter(spec, rec.recommendedIntensity / 100f)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = VyboraViolet),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            ) {
                                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Apply", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Explicit Upload & Privacy Consent Dialog (Required before sending any user photo to Gemini)
    if (state.showConsentDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissConsentDialog() },
            containerColor = VyboraGraphite,
            title = { Text("Send Selected Photo to Gemini AI?") },
            text = {
                Text(
                    "Only the single photo you selected will be uploaded securely through Firebase AI Logic to process your request. Location and EXIF metadata are automatically stripped before upload. Unrelated gallery files are never accessed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmConsentAndProceed() },
                    colors = ButtonDefaults.buttonColors(containerColor = VyboraViolet),
                    modifier = Modifier.testTag("ai_consent_confirm_button"),
                ) {
                    Text("Allow & Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissConsentDialog() }) {
                    Text("Cancel")
                }
            },
        )
    }
}
