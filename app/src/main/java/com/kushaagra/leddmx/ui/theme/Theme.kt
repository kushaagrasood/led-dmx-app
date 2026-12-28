package com.kushaagra.leddmx.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.data.AppColorScheme

@Immutable
data class LedExtendedColors(
    val bleOnline: Color,
    val onBleOnline: Color,
    val bleOnlineContainer: Color,
    val onBleOnlineContainer: Color,
    val bleAmber: Color,
    val onBleAmber: Color,
    val bleAmberContainer: Color,
    val onBleAmberContainer: Color,
    val ledCyan: Color,
    val ledViolet: Color,
    val ledSunset: Color,
    val ledWarmWhite: Color,
    val ledCoolBlue: Color,
    val thumbFill: Color,
)

private val DarkExtendedColors = LedExtendedColors(
    bleOnline = BleOnlineDark,
    onBleOnline = OnBleOnlineDark,
    bleOnlineContainer = BleOnlineContainerDark,
    onBleOnlineContainer = OnBleOnlineContainerDark,
    bleAmber = BleAmberDark,
    onBleAmber = OnBleAmberDark,
    bleAmberContainer = BleAmberContainerDark,
    onBleAmberContainer = OnBleAmberContainerDark,
    ledCyan = LedCyan,
    ledViolet = LedViolet,
    ledSunset = LedSunset,
    ledWarmWhite = LedWarmWhite,
    ledCoolBlue = LedCoolBlue,
    thumbFill = LedThumbFill,
)

private val LightExtendedColors = LedExtendedColors(
    bleOnline = BleOnlineLight,
    onBleOnline = OnBleOnlineLight,
    bleOnlineContainer = BleOnlineContainerLight,
    onBleOnlineContainer = OnBleOnlineContainerLight,
    bleAmber = BleAmberLight,
    onBleAmber = OnBleAmberLight,
    bleAmberContainer = BleAmberContainerLight,
    onBleAmberContainer = OnBleAmberContainerLight,
    ledCyan = LedCyan,
    ledViolet = LedViolet,
    ledSunset = LedSunset,
    ledWarmWhite = LedWarmWhite,
    ledCoolBlue = LedCoolBlue,
    thumbFill = LedThumbFill,
)

val LocalLedExtendedColors = staticCompositionLocalOf { DarkExtendedColors }

object LedDmxThemeTokens {
    val extendedColors: LedExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLedExtendedColors.current
}

private val PastelCharcoalScheme = darkColorScheme(
    primary = PcPrimary,
    onPrimary = PcOnPrimary,
    primaryContainer = PcPrimaryContainer,
    onPrimaryContainer = PcOnPrimaryContainer,
    secondary = PcSecondary,
    onSecondary = PcOnSecondary,
    secondaryContainer = PcSecondaryContainer,
    onSecondaryContainer = PcOnSecondaryContainer,
    tertiary = PcTertiary,
    onTertiary = PcOnTertiary,
    tertiaryContainer = PcTertiaryContainer,
    onTertiaryContainer = PcOnTertiaryContainer,
    error = PcError,
    onError = PcOnError,
    errorContainer = PcErrorContainer,
    onErrorContainer = PcOnErrorContainer,
    background = PcBackground,
    onBackground = PcOnBackground,
    surface = PcSurface,
    surfaceDim = PcSurfaceDim,
    surfaceBright = PcSurfaceBright,
    surfaceContainerLowest = PcSurfaceContainerLowest,
    surfaceContainerLow = PcSurfaceContainerLow,
    surfaceContainer = PcSurfaceContainer,
    surfaceContainerHigh = PcSurfaceContainerHigh,
    surfaceContainerHighest = PcSurfaceContainerHighest,
    onSurface = PcOnSurface,
    surfaceVariant = PcSurfaceVariant,
    onSurfaceVariant = PcOnSurfaceVariant,
    outline = PcOutline,
    outlineVariant = PcOutlineVariant,
    inverseSurface = PcInverseSurface,
    inverseOnSurface = PcInverseOnSurface,
    inversePrimary = PcInversePrimary,
    scrim = PcScrim,
)

private val MidnightIndigoScheme = darkColorScheme(
    primary = MiPrimary,
    onPrimary = MiOnPrimary,
    primaryContainer = MiPrimaryContainer,
    onPrimaryContainer = MiOnPrimaryContainer,
    secondary = MiSecondary,
    onSecondary = MiOnSecondary,
    secondaryContainer = MiSecondaryContainer,
    onSecondaryContainer = MiOnSecondaryContainer,
    tertiary = MiTertiary,
    onTertiary = MiOnTertiary,
    tertiaryContainer = MiTertiaryContainer,
    onTertiaryContainer = MiOnTertiaryContainer,
    error = MiError,
    onError = MiOnError,
    errorContainer = MiErrorContainer,
    onErrorContainer = MiOnErrorContainer,
    background = MiBackground,
    onBackground = MiOnBackground,
    surface = MiSurface,
    surfaceDim = MiSurfaceDim,
    surfaceBright = MiSurfaceBright,
    surfaceContainerLowest = MiSurfaceContainerLowest,
    surfaceContainerLow = MiSurfaceContainerLow,
    surfaceContainer = MiSurfaceContainer,
    surfaceContainerHigh = MiSurfaceContainerHigh,
    surfaceContainerHighest = MiSurfaceContainerHighest,
    onSurface = MiOnSurface,
    surfaceVariant = MiSurfaceVariant,
    onSurfaceVariant = MiOnSurfaceVariant,
    outline = MiOutline,
    outlineVariant = MiOutlineVariant,
    inverseSurface = MiInverseSurface,
    inverseOnSurface = MiInverseOnSurface,
    inversePrimary = MiInversePrimary,
    scrim = MiScrim,
)

private val WarmCreamScheme = lightColorScheme(
    primary = WcPrimary,
    onPrimary = WcOnPrimary,
    primaryContainer = WcPrimaryContainer,
    onPrimaryContainer = WcOnPrimaryContainer,
    secondary = WcSecondary,
    onSecondary = WcOnSecondary,
    secondaryContainer = WcSecondaryContainer,
    onSecondaryContainer = WcOnSecondaryContainer,
    tertiary = WcTertiary,
    onTertiary = WcOnTertiary,
    tertiaryContainer = WcTertiaryContainer,
    onTertiaryContainer = WcOnTertiaryContainer,
    error = WcError,
    onError = WcOnError,
    errorContainer = WcErrorContainer,
    onErrorContainer = WcOnErrorContainer,
    background = WcBackground,
    onBackground = WcOnBackground,
    surface = WcSurface,
    surfaceDim = WcSurfaceDim,
    surfaceBright = WcSurfaceBright,
    surfaceContainerLowest = WcSurfaceContainerLowest,
    surfaceContainerLow = WcSurfaceContainerLow,
    surfaceContainer = WcSurfaceContainer,
    surfaceContainerHigh = WcSurfaceContainerHigh,
    surfaceContainerHighest = WcSurfaceContainerHighest,
    onSurface = WcOnSurface,
    surfaceVariant = WcSurfaceVariant,
    onSurfaceVariant = WcOnSurfaceVariant,
    outline = WcOutline,
    outlineVariant = WcOutlineVariant,
    inverseSurface = WcInverseSurface,
    inverseOnSurface = WcInverseOnSurface,
    inversePrimary = WcInversePrimary,
    scrim = WcScrim,
)

private val CrispDaylightScheme = lightColorScheme(
    primary = CdPrimary,
    onPrimary = CdOnPrimary,
    primaryContainer = CdPrimaryContainer,
    onPrimaryContainer = CdOnPrimaryContainer,
    secondary = CdSecondary,
    onSecondary = CdOnSecondary,
    secondaryContainer = CdSecondaryContainer,
    onSecondaryContainer = CdOnSecondaryContainer,
    tertiary = CdTertiary,
    onTertiary = CdOnTertiary,
    tertiaryContainer = CdTertiaryContainer,
    onTertiaryContainer = CdOnTertiaryContainer,
    error = CdError,
    onError = CdOnError,
    errorContainer = CdErrorContainer,
    onErrorContainer = CdOnErrorContainer,
    background = CdBackground,
    onBackground = CdOnBackground,
    surface = CdSurface,
    surfaceDim = CdSurfaceDim,
    surfaceBright = CdSurfaceBright,
    surfaceContainerLowest = CdSurfaceContainerLowest,
    surfaceContainerLow = CdSurfaceContainerLow,
    surfaceContainer = CdSurfaceContainer,
    surfaceContainerHigh = CdSurfaceContainerHigh,
    surfaceContainerHighest = CdSurfaceContainerHighest,
    onSurface = CdOnSurface,
    surfaceVariant = CdSurfaceVariant,
    onSurfaceVariant = CdOnSurfaceVariant,
    outline = CdOutline,
    outlineVariant = CdOutlineVariant,
    inverseSurface = CdInverseSurface,
    inverseOnSurface = CdInverseOnSurface,
    inversePrimary = CdInversePrimary,
    scrim = CdScrim,
)

val LedDmxShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

fun colorSchemeFor(appColorScheme: AppColorScheme): ColorScheme = when (appColorScheme) {
    AppColorScheme.PASTEL_CHARCOAL -> PastelCharcoalScheme
    AppColorScheme.MIDNIGHT_INDIGO -> MidnightIndigoScheme
    AppColorScheme.WARM_CREAM -> WarmCreamScheme
    AppColorScheme.CRISP_DAYLIGHT -> CrispDaylightScheme
}

@Composable
fun LedDmxTheme(
    appColorScheme: AppColorScheme = AppColorScheme.PASTEL_CHARCOAL,
    content: @Composable () -> Unit,
) {
    val colorScheme = colorSchemeFor(appColorScheme)
    val extendedColors = if (appColorScheme.isDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalLedExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LedDmxTypography,
            shapes = LedDmxShapes,
            content = content,
        )
    }
}
