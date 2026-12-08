package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.ads.UnityAdManager
import com.example.data.model.AccentColorStyle
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeMode
import com.example.data.model.FlashPreference
import com.example.data.model.MembershipState
import com.example.data.model.ProFeatureKeys
import com.example.data.model.TermsPolicy
import com.example.data.model.VideoQualityPreset
import com.example.ui.components.VyboraGradientButton
import com.example.ui.theme.VyboraSuccessGreen
import com.example.ui.theme.VyboraWarningAmber
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    adManager: UnityAdManager,
    isPro: Boolean = false,
    cacheSizeMb: Float,
    cachedPacksCount: Int,
    onUpdateDefaultFrontCamera: (Boolean) -> Unit,
    onToggleGrid: () -> Unit,
    onUpdateDefaultFlash: (FlashPreference) -> Unit,
    onUpdateTimerSeconds: (Int) -> Unit,
    onUpdateMirrorFront: (Boolean) -> Unit,
    onUpdateShutterSound: (Boolean) -> Unit,
    onUpdatePhotoQuality: (Int) -> Unit,
    onUpdateVideoQuality: (VideoQualityPreset) -> Unit,
    onUpdateSaveOriginal: (Boolean) -> Unit,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onUpdateAccentStyle: (AccentColorStyle) -> Unit,
    onUpdateHapticFeedback: (Boolean) -> Unit,
    onUpdateAdPrivacy: (Boolean, Boolean) -> Unit,
    onClearCache: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenProMembership: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var showClearCacheConfirm by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val audioGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. CAMERA SETTINGS
            item {
                SettingsGroup(title = "Camera Settings") {
                    SettingsSwitchRow(
                        icon = Icons.Filled.FlipCameraAndroid,
                        title = "Start on Front Camera",
                        subtitle = if (preferences.defaultFrontCamera) "Opens with front selfie lens" else "Opens with main rear camera",
                        checked = preferences.defaultFrontCamera,
                        onCheckedChange = onUpdateDefaultFrontCamera,
                        testTag = "setting_default_camera",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Filled.GridOn,
                        title = "Grid Lines",
                        subtitle = "Show 3×3 rule-of-thirds composition guide",
                        checked = preferences.cameraGridEnabled,
                        onCheckedChange = { onToggleGrid() },
                        testTag = "setting_grid_lines",
                    )
                    SettingsDivider()
                    SettingsChoiceRow(
                        icon = Icons.Filled.FlashOn,
                        title = "Flash Preference",
                        options = FlashPreference.entries.map { it.label },
                        selectedIndex = FlashPreference.entries.indexOf(preferences.defaultFlashMode),
                        onSelect = { idx -> onUpdateDefaultFlash(FlashPreference.entries[idx]) },
                    )
                    SettingsDivider()
                    val timers = listOf(0 to "Off", 3 to "3s", 10 to "10s")
                    SettingsChoiceRow(
                        icon = Icons.Filled.Timer,
                        title = "Default Timer",
                        options = timers.map { it.second },
                        selectedIndex = timers.indexOfFirst { it.first == preferences.cameraTimerSeconds }.coerceAtLeast(0),
                        onSelect = { idx -> onUpdateTimerSeconds(timers[idx].first) },
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Filled.CameraAlt,
                        title = "Mirror Front Selfies",
                        subtitle = "Match preview orientation on saved front photos",
                        checked = preferences.mirrorFrontPhoto,
                        onCheckedChange = onUpdateMirrorFront,
                        testTag = "setting_mirror_selfie",
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Filled.VolumeUp,
                        title = "Shutter Sound",
                        subtitle = "Play tactile camera shutter audio on capture",
                        checked = preferences.shutterSoundEnabled,
                        onCheckedChange = onUpdateShutterSound,
                        testTag = "setting_shutter_sound",
                    )
                }
            }

            // 2. CAPTURE & SAVE
            item {
                SettingsGroup(title = "Capture & Save") {
                    val qualities = listOf(80 to "80%", 92 to "92%", 100 to "100%")
                    SettingsChoiceRow(
                        icon = Icons.Filled.HighQuality,
                        title = "Photo JPEG Quality",
                        options = qualities.map { it.second },
                        selectedIndex = qualities.indexOfFirst { it.first == preferences.photoJpegQuality }.coerceAtLeast(1),
                        onSelect = { idx -> onUpdatePhotoQuality(qualities[idx].first) },
                    )
                    SettingsDivider()
                    SettingsChoiceRow(
                        icon = Icons.Filled.Videocam,
                        title = "Video Quality",
                        options = VideoQualityPreset.entries.map { it.label },
                        selectedIndex = VideoQualityPreset.entries.indexOf(preferences.videoQuality),
                        onSelect = { idx -> onUpdateVideoQuality(VideoQualityPreset.entries[idx]) },
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Filled.Save,
                        title = "Save Original Photo",
                        subtitle = "Also keep an unfiltered copy when capturing with filters",
                        checked = preferences.saveOriginalPhoto,
                        onCheckedChange = onUpdateSaveOriginal,
                        testTag = "setting_save_original",
                    )
                    SettingsDivider()
                    SettingsInfoRow(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "Save Location",
                        subtitle = "Photos: Pictures/VYBORA • Videos: Movies/VYBORA",
                    )
                }
            }

            // 3. APPEARANCE
            item {
                SettingsGroup(title = "Appearance") {
                    SettingsChoiceRow(
                        icon = Icons.Filled.Palette,
                        title = "Dark Theme Surface",
                        options = AppThemeMode.entries.map { it.label },
                        selectedIndex = AppThemeMode.entries.indexOf(preferences.themeMode),
                        onSelect = { idx -> onUpdateThemeMode(AppThemeMode.entries[idx]) },
                    )
                    SettingsDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Accent Color",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AccentColorStyle.entries.forEach { style ->
                                val selected = style == preferences.accentStyle
                                Surface(
                                    onClick = { onUpdateAccentStyle(style) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        Color(style.hex).copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) Color(style.hex) else MaterialTheme.colorScheme.outline,
                                    ),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(style.hex)),
                                        )
                                        Text(
                                            text = style.label.substringAfter(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Filled.Vibration,
                        title = "Haptic Feedback",
                        subtitle = "Subtle vibration on shutter and editing taps",
                        checked = preferences.hapticFeedbackEnabled,
                        onCheckedChange = onUpdateHapticFeedback,
                        testTag = "setting_haptics",
                    )
                }
            }

            // 4. STORAGE
            item {
                SettingsGroup(title = "Storage") {
                    SettingsInfoRow(
                        icon = Icons.Filled.DeleteSweep,
                        title = "Cache & Offline Packs",
                        subtitle = String.format(
                            Locale.US,
                            "%.2f MB temporary cache • %d cached filter pack(s)",
                            cacheSizeMb,
                            cachedPacksCount,
                        ),
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Filled.DeleteSweep,
                        title = "Clear App Cache",
                        subtitle = "Frees temporary files without deleting saved photos",
                        trailingLabel = "Clear",
                        onClick = { showClearCacheConfirm = true },
                        testTag = "clear_cache_button",
                    )
                }
            }

            // 5. PRIVACY & PERMISSIONS
            item {
                SettingsGroup(title = "Privacy & Permissions") {
                    SettingsActionRow(
                        icon = Icons.Filled.CameraAlt,
                        title = "Camera Permission",
                        subtitle = if (cameraGranted) "Granted — live filters & capture active" else "Not granted — tap to manage in Android Settings",
                        trailingLabel = if (cameraGranted) "Allowed" else "Manage",
                        trailingTint = if (cameraGranted) VyboraSuccessGreen else VyboraWarningAmber,
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Filled.Mic,
                        title = "Microphone Permission",
                        subtitle = if (audioGranted) "Granted — video audio recording enabled" else "Optional — requested only when recording video",
                        trailingLabel = if (audioGranted) "Allowed" else "Optional",
                        trailingTint = if (audioGranted) VyboraSuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        },
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Filled.Shield,
                        title = "Personalized Ads (GDPR / CCPA)",
                        subtitle = if (preferences.ageRestrictedNonBehavioral) "Disabled while Age Safeguard is enabled" else "Allow personalized Unity Ads",
                        checked = preferences.personalizedAdsEnabled && !preferences.ageRestrictedNonBehavioral,
                        enabled = !preferences.ageRestrictedNonBehavioral,
                        onCheckedChange = { onUpdateAdPrivacy(it, preferences.ageRestrictedNonBehavioral) },
                    )
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Filled.PrivacyTip,
                        title = "Age Safeguard (Non-Behavioral Ads)",
                        subtitle = "Serve strictly non-personalized ads",
                        checked = preferences.ageRestrictedNonBehavioral,
                        onCheckedChange = { onUpdateAdPrivacy(false, it) },
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.PrivacyTip,
                        title = "Privacy Policy",
                        subtitle = "Permissions, local storage & ad privacy disclosure",
                        onClick = onOpenPrivacyPolicy,
                        testTag = "settings_privacy_policy",
                    )
                }
            }

            // 6. ABOUT & SUPPORT
            item {
                SettingsGroup(title = "About & Support") {
                    SettingsNavRow(
                        icon = Icons.Filled.Gavel,
                        title = "Terms & Conditions",
                        subtitle = if (preferences.hasAcceptedCurrentTerms) {
                            "Accepted • Version ${TermsPolicy.CURRENT_VERSION} (${TermsPolicy.LAST_UPDATED})"
                        } else {
                            "Review Terms & Conditions"
                        },
                        onClick = onOpenTerms,
                        testTag = "settings_terms",
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.Replay,
                        title = "Replay Onboarding",
                        subtitle = "Revisit the 3-step VYBORA introduction",
                        onClick = onReplayOnboarding,
                        testTag = "settings_replay_onboarding",
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        title = "Help & FAQ",
                        subtitle = "Saving photos, permissions & filter tips",
                        onClick = { showHelpDialog = true },
                        testTag = "settings_help",
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.WorkspacePremium,
                        title = "VYBORA Pro Info",
                        subtitle = "Billing under construction • 24h ad unlocks active",
                        onClick = onOpenProMembership,
                    )
                    SettingsDivider()
                    SettingsNavRow(
                        icon = Icons.Filled.Info,
                        title = "About VYBORA",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        onClick = onOpenAbout,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Clear App Cache?") },
            text = {
                Text(
                    "This removes temporary cache files (${String.format(Locale.US, "%.2f", cacheSizeMb)} MB) and resets offline pack cache markers. Your saved photos and videos in Gallery will never be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCacheConfirm = false
                        onClearCache()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_clear_cache_button"),
                ) {
                    Text("Clear Cache")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Help & Quick Guide") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "• Where are photos saved?\nCaptured and edited photos save to Pictures/VYBORA. Videos save to Movies/VYBORA.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "• Are original photos modified?\nNo. Photo Edit always saves a separate edited copy so your original image stays safe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "• How do I unlock Pro filters?\nTap any Pro filter to unlock it for 24 hours by watching an optional rewarded ad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Got It")
                }
            },
        )
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        modifier = Modifier.padding(horizontal = 14.dp),
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SettingsChoiceRow(
    icon: ImageVector,
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { index, label ->
                FilterChip(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
    }
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingLabel: String,
    trailingTint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = trailingLabel,
            style = MaterialTheme.typography.labelMedium,
            color = trailingTint,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun ProMembershipScreen(
    membershipState: MembershipState,
    adManager: UnityAdManager,
    onUnlockFeaturedPackWithAd: () -> Unit,
    onBack: () -> Unit,
) {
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
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("pro_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("VYBORA Pro", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Construction, contentDescription = null, tint = VyboraWarningAmber)
                            Text(
                                text = "Pro Billing — Under Construction",
                                style = MaterialTheme.typography.titleMedium,
                                color = VyboraWarningAmber,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "Google Play subscription checkout is currently under construction and will arrive in a future release. No payments are collected right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Current Plan: ${membershipState.tier.displayName} • Active 24h Unlocks: ${membershipState.activeRewardedUnlocks.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            item {
                val allPassHours = membershipState.remainingUnlockHoursForKey(ProFeatureKeys.ALL_PRO_PASS)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("What's Included in VYBORA Pro", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        listOf(
                            "Ad-free experience across Home, Filters, Photo Edit, Gallery & Settings",
                            "All PRO Filters, Kodak & Fuji-inspired looks, Vintage Cameras & Lens FX",
                            "7-Band HSL Mixer, Analog Film FX (Light Leak, Bloom, Dust, Scratches) & Curated Frames",
                        ).forEach { benefit ->
                            Text("• $benefit", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (allPassHours > 0) {
                            Text(
                                text = "24h All-PRO Access active (~${allPassHours}h remaining)",
                                style = MaterialTheme.typography.labelMedium,
                                color = VyboraSuccessGreen,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            item {
                VyboraGradientButton(
                    text = "Watch Ad for 24h All-PRO Access",
                    leadingIcon = { Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = Color.White) },
                    onClick = onUnlockFeaturedPackWithAd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pro_rewarded_unlock_button"),
                )
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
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
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("privacy_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Privacy Policy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                PolicyBlock(
                    title = "1. On-Device Camera & Photo Editing",
                    body = "All live camera filters, vintage camera simulations, lens effects, and Photo Edit adjustments run locally on your Android device. VYBORA does not upload your camera roll or edited photos to any server.",
                )
            }
            item {
                PolicyBlock(
                    title = "2. Minimal Permissions",
                    body = "Camera permission is requested only when opening the Camera. Microphone permission is optional and requested only when recording video with sound. Photo selection uses Android's zero-permission Photo Picker.",
                )
            }
            item {
                PolicyBlock(
                    title = "3. Local Storage & Safe Cache Cleanup",
                    body = "Saved photos are stored in Pictures/VYBORA and videos in Movies/VYBORA via Android Scoped MediaStore. Edited images always create a new copy so your original photos are preserved. Clearing cache only deletes temporary files.",
                )
            }
            item {
                PolicyBlock(
                    title = "4. Unity Ads & Privacy Controls",
                    body = "VYBORA uses Unity Ads SDK for optional rewarded filter unlocks and non-intrusive banners on browsing screens. You can control GDPR/CCPA personalization and Age Safeguard non-behavioral ad flags anytime in Settings > Privacy & Permissions.",
                )
            }
            item {
                PolicyBlock(
                    title = "5. Billing Disclosure",
                    body = "Pro subscription billing is currently under construction. VYBORA does not collect payment cards or charge users.",
                )
            }
        }
    }
}

@Composable
fun AboutVyboraScreen(onBack: () -> Unit) {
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
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("About VYBORA", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                PolicyBlock(
                    title = "VYBORA — Camera & Creative Photo Studio",
                    body = "Version ${BuildConfig.VERSION_NAME}\n\nBuilt natively with Jetpack Compose, CameraX, OpenGL ES GPU shaders, Room, and DataStore for fast real-time film photography and non-destructive photo editing.",
                )
            }
            item {
                PolicyBlock(
                    title = "Visual Style Disclaimer",
                    body = "Filter collections such as Kodak-inspired and Fuji-inspired, as well as Vintage Camera Profiles, are software color and texture simulations. They imply no official affiliation, endorsement, or licensing from any camera or film brand.",
                )
            }
        }
    }
}

@Composable
private fun PolicyBlock(title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
