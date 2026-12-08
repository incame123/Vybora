package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentColorStyle
import com.example.data.model.AppThemeMode

private fun buildColorScheme(
    themeMode: AppThemeMode,
    accentStyle: AccentColorStyle,
) = when (accentStyle) {
    AccentColorStyle.VYBORA_PURPLE -> Triple(VyboraViolet, VyboraDeepPurple, VyboraVioletContainer)
    AccentColorStyle.NEON_VIOLET -> Triple(VyboraNeonViolet, VyboraNeonVioletDeep, Color(0xFF2F184B))
    AccentColorStyle.STUDIO_CYAN -> Triple(VyboraCyan, VyboraCyanDeep, VyboraCyanContainer)
    AccentColorStyle.FILM_AMBER -> Triple(VyboraAmber, VyboraAmberDeep, Color(0xFF3A280A))
}.let { (primary, tertiary, primaryContainer) ->
    val bg = if (themeMode == AppThemeMode.AMOLED_BLACK) VyboraAmoledBlack else VyboraNearBlack
    val surface = if (themeMode == AppThemeMode.AMOLED_BLACK) Color(0xFF0A0A0E) else VyboraSurfaceDark
    val surfaceVariant = if (themeMode == AppThemeMode.AMOLED_BLACK) Color(0xFF13141C) else VyboraGraphite
    val elevated = if (themeMode == AppThemeMode.AMOLED_BLACK) Color(0xFF1A1B26) else VyboraGraphiteElevated

    darkColorScheme(
        primary = primary,
        onPrimary = VyboraWhite,
        primaryContainer = primaryContainer,
        onPrimaryContainer = VyboraWhite,
        secondary = VyboraCyan,
        onSecondary = VyboraNearBlack,
        secondaryContainer = VyboraCyanContainer,
        onSecondaryContainer = VyboraWhite,
        tertiary = tertiary,
        onTertiary = VyboraWhite,
        background = bg,
        onBackground = VyboraWhite,
        surface = surface,
        onSurface = VyboraWhite,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = VyboraMutedGray,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surface,
        surfaceContainer = surfaceVariant,
        surfaceContainerHigh = elevated,
        surfaceContainerHighest = VyboraBorderSubtle,
        outline = VyboraBorderSubtle,
        outlineVariant = elevated,
        error = VyboraErrorRed,
        onError = VyboraNearBlack,
    )
}

val VyboraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun VyboraTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_CHARCOAL,
    accentStyle: AccentColorStyle = AccentColorStyle.VYBORA_PURPLE,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = buildColorScheme(themeMode, accentStyle),
        typography = VyboraTypography,
        shapes = VyboraShapes,
        content = content,
    )
}
