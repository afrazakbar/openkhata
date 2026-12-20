package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FinancialColors(
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val limeAccent: Color,
    val onLimeAccent: Color,
    val cardBorder: Color,
)

private val LightFinancialColors = FinancialColors(
    positive = PositiveLight,
    positiveContainer = PositiveContainerLight,
    warning = WarningLight,
    warningContainer = WarningContainerLight,
    danger = DangerLight,
    dangerContainer = DangerContainerLight,
    info = TealInfoLight,
    infoContainer = TealInfoContainerLight,
    limeAccent = Lime400,
    onLimeAccent = Lime900,
    cardBorder = WarmBorder,
)

private val DarkFinancialColors = FinancialColors(
    positive = PositiveDark,
    positiveContainer = PositiveContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    danger = DangerDark,
    dangerContainer = DangerContainerDark,
    info = TealInfoDark,
    infoContainer = TealInfoContainerDark,
    limeAccent = Lime400,
    onLimeAccent = Lime900,
    cardBorder = CharcoalBorder,
)

val LocalFinancialColors = staticCompositionLocalOf { LightFinancialColors }

private val LightColorScheme = lightColorScheme(
    primary = Forest800,
    onPrimary = CrispWhite,
    primaryContainer = Forest100,
    onPrimaryContainer = Forest900,
    secondary = Forest600,
    onSecondary = CrispWhite,
    secondaryContainer = Lime200,
    onSecondaryContainer = Lime900,
    tertiary = TealInfoLight,
    onTertiary = CrispWhite,
    tertiaryContainer = TealInfoContainerLight,
    onTertiaryContainer = Forest900,
    background = WarmWhite,
    onBackground = InkDark,
    surface = CrispWhite,
    onSurface = InkDark,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = WarmBorder,
    outlineVariant = WarmSurfaceVariant,
    error = DangerLight,
    onError = CrispWhite,
    errorContainer = DangerContainerLight,
    onErrorContainer = DangerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = Mint300,
    onPrimary = Forest900,
    primaryContainer = Forest800,
    onPrimaryContainer = CreamText,
    secondary = Lime400,
    onSecondary = Lime900,
    secondaryContainer = Lime900,
    onSecondaryContainer = Lime200,
    tertiary = TealInfoDark,
    onTertiary = Charcoal950,
    tertiaryContainer = TealInfoContainerDark,
    onTertiaryContainer = CreamText,
    background = Charcoal950,
    onBackground = CreamText,
    surface = Charcoal900,
    onSurface = CreamText,
    surfaceVariant = Charcoal850,
    onSurfaceVariant = MutedCreamText,
    outline = CharcoalBorder,
    outlineVariant = Charcoal800,
    error = DangerDark,
    onError = Charcoal950,
    errorContainer = DangerContainerDark,
    onErrorContainer = DangerDark,
)

val OpenKhataShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

enum class AppThemeMode(val storageKey: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

@Composable
fun OpenKhataTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financialColors = if (darkTheme) DarkFinancialColors else LightFinancialColors

    CompositionLocalProvider(LocalFinancialColors provides financialColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OpenKhataTypography,
            shapes = OpenKhataShapes,
            content = content,
        )
    }
}
