package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppPreferences
import com.example.data.model.TermsPolicy
import com.example.ui.components.VyboraGradientButton
import com.example.ui.theme.VyboraSuccessGreen

/**
 * Dedicated, readable, scrollable Terms & Conditions screen.
 * Used both as the explicit consent step after onboarding (requireAcceptance = true)
 * and as a reference document reachable anytime from Settings & About.
 */
@Composable
fun TermsAndConditionsScreen(
    preferences: AppPreferences,
    requireAcceptance: Boolean,
    onOpenPrivacyPolicy: () -> Unit,
    onAccept: () -> Unit,
    onDeclineExit: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var agreedTerms by rememberSaveable { mutableStateOf(preferences.hasAcceptedCurrentTerms) }
    var understoodPrivacy by rememberSaveable { mutableStateOf(preferences.hasAcceptedCurrentTerms) }
    val scrollState = rememberScrollState()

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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("terms_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 8.dp).size(24.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Terms & Conditions",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Version ${TermsPolicy.CURRENT_VERSION} • Updated ${TermsPolicy.LAST_UPDATED}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (preferences.hasAcceptedCurrentTerms) {
                Surface(
                    color = VyboraSuccessGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Accepted",
                            tint = VyboraSuccessGreen,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Accepted",
                            style = MaterialTheme.typography.labelSmall,
                            color = VyboraSuccessGreen,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        // Scrollable Summary + Full Terms body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Plain-language summary
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Summary in Plain Language",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "• All camera filters, vintage profiles, lens effects, and photo edits run locally on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "• Your original photos remain untouched when editing — VYBORA saves a separate edited copy.",
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "• Camera and microphone permissions are requested only when you use those features.",
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "• Optional rewarded ads can unlock premium presets temporarily; ad privacy can be managed anytime in Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Separate, clearly visible Privacy Policy link
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenPrivacyPolicy)
                    .testTag("terms_privacy_policy_link"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PrivacyTip,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Read Privacy Policy",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "How VYBORA handles permissions, local storage, and ad privacy",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Complete Terms & Conditions with clear headings and readable typography
            TermsSection(
                heading = "1. Acceptance of Terms",
                body = "By selecting Accept and using VYBORA, you agree to these Terms & Conditions and acknowledge our Privacy Policy. You may review these documents at any time from Settings > About & Support. If you decline, you will not be able to proceed into the application.",
            )
            TermsSection(
                heading = "2. License & Permitted Use",
                body = "VYBORA grants you a personal, non-exclusive, revocable license to use the camera, filter library, vintage camera simulations, lens effects, and photo/video editing tools on your Android device for lawful personal and creative purposes.",
            )
            TermsSection(
                heading = "3. Your Content & Local Processing",
                body = "You retain full ownership of all photos and videos you capture or edit. Real-time camera rendering and photo editing happen locally on your device. Edited photos are saved as separate copies to Pictures/VYBORA so your originals are preserved. Clearing app cache only removes temporary cache files and never deletes saved user photos.",
            )
            TermsSection(
                heading = "4. Visual Style Presets & Camera Simulations",
                body = "Vintage camera profiles and filter collection names (including Kodak-inspired and Fuji-inspired collections) describe software-based color grading and grain aesthetics only. They are not hardware optical lenses and imply no official affiliation, sponsorship, or licensing from any camera or film manufacturer.",
            )
            TermsSection(
                heading = "5. Advertisements & Optional Unlocks",
                body = "VYBORA may display non-intrusive banner advertisements on browsing screens and offer optional rewarded video ads to temporarily unlock premium filter packs. You can control ad personalization and age-appropriate non-behavioral ad settings in Settings > Privacy & Permissions.",
            )
            TermsSection(
                heading = "6. Permissions & Device Capabilities",
                body = "Camera access is required only when using the live camera. Microphone access is optional and requested only for recording videos with audio. Photo selection uses Android's built-in Photo Picker without broad storage access. Certain video resolutions or flash features depend on your device hardware.",
            )
            TermsSection(
                heading = "7. Updates & Renewed Consent",
                body = "We may update these Terms & Conditions when features or legal requirements materially change. VYBORA stores your accepted Terms version locally; when a newer version is published, you will be asked to review and explicitly accept the updated terms before continuing.",
            )

            // Footer metadata
            Text(
                text = "Terms Version ${TermsPolicy.CURRENT_VERSION} • Effective ${TermsPolicy.LAST_UPDATED}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
        }

        // Bottom explicit consent action bar (only when acceptance is required or not yet accepted)
        if (requireAcceptance || !preferences.hasAcceptedCurrentTerms) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { agreedTerms = !agreedTerms }
                        .testTag("terms_checkbox_agree"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = agreedTerms,
                        onCheckedChange = { agreedTerms = it },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                    )
                    Text(
                        text = "I have read and agree to the Terms & Conditions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { understoodPrivacy = !understoodPrivacy }
                        .testTag("terms_checkbox_privacy"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = understoodPrivacy,
                        onCheckedChange = { understoodPrivacy = it },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                    )
                    Text(
                        text = "I understand the Privacy Policy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenPrivacyPolicy) {
                        Text("View", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                VyboraGradientButton(
                    text = "Accept & Continue",
                    enabled = agreedTerms && understoodPrivacy,
                    onClick = onAccept,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terms_accept_button"),
                )

                OutlinedButton(
                    onClick = onDeclineExit,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("terms_decline_button"),
                ) {
                    Text(
                        text = "Decline & Exit",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun TermsSection(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            lineHeight = 22.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
