package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BlurCircular
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.LensBlur
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Water
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ads.UnityAdManager
import com.example.data.model.LensEffect
import com.example.data.model.MembershipState
import com.example.ui.components.ProBadgeChip
import kotlin.math.roundToInt

private fun iconForLens(effect: LensEffect): ImageVector = when (effect) {
    LensEffect.NONE -> Icons.Filled.FilterCenterFocus
    LensEffect.FISHEYE -> Icons.Filled.PanoramaFishEye
    LensEffect.PRISM -> Icons.Filled.LensBlur
    LensEffect.SWIRL -> Icons.Filled.Cyclone
    LensEffect.MIRROR -> Icons.Filled.Flip
    LensEffect.WAVE -> Icons.Filled.Waves
    LensEffect.FUNHOUSE -> Icons.Filled.Water
    LensEffect.TILT -> Icons.Filled.BlurCircular
}

@Composable
fun LensEffectsScreen(
    activeLens: LensEffect,
    activeStrength: Float,
    membershipState: MembershipState,
    adManager: UnityAdManager,
    onApplyLensToCamera: (LensEffect, Float) -> Unit,
    onApplyLensToEditor: (LensEffect) -> Unit,
    onRequestRewardedUnlock: (String, String, () -> Unit) -> Unit,
    onOpenProMembership: () -> Unit,
    onBack: () -> Unit,
) {
    var selected by remember { mutableStateOf(activeLens) }
    var strength by remember { mutableFloatStateOf(if (activeLens == LensEffect.NONE) 0.65f else activeStrength) }

    val selectedUnlocked = membershipState.isLensUnlocked(selected)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("lens_effects_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text(
                    text = "Lens & Optical Effects",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Real-time OpenGL ES shader distortions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(LensEffect.entries, key = { it.id }) { effect ->
                val isSelected = selected == effect
                val unlocked = membershipState.isLensUnlocked(effect)
                val remainingHours = membershipState.remainingUnlockHoursForKey(effect.unlockKey)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .clickable {
                            if (unlocked) {
                                selected = effect
                                strength = effect.defaultStrength
                            } else {
                                onRequestRewardedUnlock(effect.unlockKey, "${effect.label} Lens") {
                                    selected = effect
                                    strength = effect.defaultStrength
                                }
                            }
                        }
                        .testTag("lens_effect_${effect.id}"),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (effect.isPremium) {
                            ProBadgeChip(
                                isUnlocked = unlocked,
                                remainingHours = remainingHours,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = iconForLens(effect),
                                    contentDescription = effect.label,
                                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Text(
                                text = effect.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = effect.shortDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (selected != LensEffect.NONE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${selected.label} Strength", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "${(strength * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = strength,
                        onValueChange = { strength = it },
                        valueRange = 0.1f..1f,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (selectedUnlocked) {
                                onApplyLensToEditor(selected)
                            } else {
                                onRequestRewardedUnlock(selected.unlockKey, "${selected.label} Lens") {
                                    onApplyLensToEditor(selected)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (selectedUnlocked) Icons.Filled.Tune else Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Photo Edit")
                    }
                    Button(
                        onClick = {
                            if (selectedUnlocked) {
                                onApplyLensToCamera(selected, strength)
                            } else {
                                onRequestRewardedUnlock(selected.unlockKey, "${selected.label} Lens") {
                                    onApplyLensToCamera(selected, strength)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1f).testTag("lens_apply_camera"),
                    ) {
                        Icon(
                            imageVector = if (selectedUnlocked) Icons.Filled.CameraAlt else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (selectedUnlocked) "Open Camera" else "Unlock PRO", color = Color.White)
                    }
                }
            }
        }
    }
}
