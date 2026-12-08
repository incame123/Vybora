package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ads.AdInitStatus
import com.example.ads.UnityAdManager
import com.example.data.model.FilterSpec
import com.example.gpu.OffscreenPhotoRenderer
import com.example.ui.theme.VyboraSuccessGreen
import com.unity3d.services.banners.BannerView

fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun VyboraWordmark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.vybora_logo_refined_1796742805884),
            contentDescription = "VYBORA logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Text(
            text = "VYBORA",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
        if (actionText != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun VyboraGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val disabledBg = MaterialTheme.colorScheme.surfaceVariant
    val gradient = Brush.horizontalGradient(listOf(primary, tertiary))

    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) gradient else Brush.horizontalGradient(listOf(disabledBg, disabledBg)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leadingIcon?.invoke()
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun FilterPreviewCard(
    filter: FilterSpec,
    isFavorite: Boolean,
    isUnlocked: Boolean,
    remainingHours: Int,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
) {
    val previewMatrix = remember(filter.id) {
        OffscreenPhotoRenderer.buildComposeColorMatrix(filter)
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag("filter_card_${filter.id}"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
            ) {
                Image(
                    painter = painterResource(id = filter.previewRes),
                    contentDescription = "${filter.name} preview",
                    contentScale = ContentScale.Crop,
                    colorFilter = if (filter.id == "original") null else ColorFilter.colorMatrix(previewMatrix),
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                            ),
                        ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (filter.isPremium) {
                        Surface(
                            color = if (isUnlocked) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.9f)
                            } else {
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.92f)
                            },
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (!isUnlocked) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Premium filter locked",
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                                Text(
                                    text = if (isUnlocked && remainingHours > 0) "${remainingHours}h" else "PRO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .testTag("favorite_filter_${filter.id}"),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                Text(
                    text = filter.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = filter.category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Compact crisp PRO / Unlocked badge used consistently across Filters, Vintage Cameras,
 * Lens FX, and advanced Photo Edit tools.
 */
@Composable
fun ProBadgeChip(
    isUnlocked: Boolean,
    remainingHours: Int = 0,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (isUnlocked) VyboraSuccessGreen.copy(alpha = 0.90f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (!isUnlocked) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "PRO feature locked",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp),
                )
            }
            Text(
                text = if (isUnlocked && remainingHours > 0) "${remainingHours}h" else "PRO",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Lifecycle-safe Unity Ads 4.x BannerView container pinned at the bottom of all non-camera,
 * non-video screens (Home, Filters, Photo Edit, Gallery, Vintage Cameras, Lens FX, Settings, Pro).
 * NEVER shown on Camera or Video Editor screens.
 * Loads immediately after mount on the main thread and gently retries if unfilled or offline.
 */
@Composable
fun UnityBannerAdSlot(
    adManager: UnityAdManager,
    modifier: Modifier = Modifier,
    isPro: Boolean = false,
) {
    if (isPro) return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val adStatus by adManager.status.collectAsStateWithLifecycle()
    var adLoaded by remember(adStatus.initStatus, adStatus.gameId) { mutableStateOf(false) }
    var retryAttempt by remember(adStatus.initStatus, adStatus.gameId) { androidx.compose.runtime.mutableIntStateOf(0) }
    var awaitingRetry by remember(adStatus.initStatus, adStatus.gameId) { mutableStateOf(false) }
    var bannerViewRef by remember { mutableStateOf<BannerView?>(null) }

    if (activity == null || activity.isFinishing || activity.isDestroyed || adStatus.initStatus != AdInitStatus.READY) return

    // Gentle exponential backoff before retrying a failed banner load (never permanently locks out)
    androidx.compose.runtime.LaunchedEffect(awaitingRetry, retryAttempt) {
        if (awaitingRetry) {
            val delayMs = when (retryAttempt) {
                0 -> 4_000L
                1 -> 10_000L
                2 -> 20_000L
                else -> 40_000L
            }
            kotlinx.coroutines.delay(delayMs)
            if (adManager.isNetworkAvailable()) {
                retryAttempt += 1
                awaitingRetry = false
            } else {
                // Keep polling gently until connectivity returns
                kotlinx.coroutines.delay(15_000L)
                retryAttempt += 1
                awaitingRetry = false
            }
        }
    }

    // Generous 20s timeout safeguard if SDK stalls silently during load
    androidx.compose.runtime.LaunchedEffect(bannerViewRef, adLoaded, retryAttempt) {
        if (bannerViewRef != null && !adLoaded && !awaitingRetry) {
            kotlinx.coroutines.delay(20_000L)
            if (!adLoaded) {
                bannerViewRef?.listener = null
                bannerViewRef?.destroy()
                bannerViewRef = null
                awaitingRetry = true
            }
        }
    }

    DisposableEffect(activity, adStatus.gameId, retryAttempt) {
        onDispose {
            bannerViewRef?.listener = null
            bannerViewRef?.destroy()
            bannerViewRef = null
        }
    }

    if (awaitingRetry) return

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .height(52.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.runtime.key(adStatus.gameId, retryAttempt) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            val banner = adManager.createBannerView(
                                activity = activity,
                                onLoaded = {
                                    adLoaded = true
                                    awaitingRetry = false
                                },
                                onFailed = {
                                    adLoaded = false
                                    bannerViewRef?.listener = null
                                    bannerViewRef?.destroy()
                                    bannerViewRef = null
                                    awaitingRetry = true
                                },
                            )
                            if (banner != null) {
                                bannerViewRef = banner
                                addView(
                                    banner,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.WRAP_CONTENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT,
                                        Gravity.CENTER,
                                    ),
                                )
                                post {
                                    if (!activity.isFinishing && !activity.isDestroyed && bannerViewRef === banner) {
                                        banner.load()
                                    }
                                }
                            } else {
                                awaitingRetry = true
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("unity_banner_slot"),
                )
            }
        }
    }
}

@Composable
fun RewardedUnlockDialog(
    title: String,
    description: String,
    isLoadingAd: Boolean,
    onWatchAd: () -> Unit,
    onOpenProInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProBadgeChip(isUnlocked = false)
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Watch a short rewarded video ad to unlock this PRO feature free for 24 hours. When VYBORA Pro Subscription launches, Pro members will unlock all PRO tools ad-free.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onWatchAd,
                enabled = !isLoadingAd,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("confirm_watch_rewarded_ad"),
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isLoadingAd) "Loading Ad..." else "Watch Ad • Free 24h")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onOpenProInfo) {
                    Text("Pro Info")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

