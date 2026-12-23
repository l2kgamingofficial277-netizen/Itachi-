package com.example.ui.theme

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
data class ItachiExtendedColors(
    val verified: Color = EmeraldTelemetry,
    val verifiedContainer: Color = EmeraldContainer,
    val warning: Color = AmberSignal,
    val warningContainer: Color = AmberContainer,
    val fastPath: Color = SteelCyan,
    val fastPathContainer: Color = SteelCyanContainer,
    val hairline: Color = HairlineDark,
    val surfaceElevated: Color = ElevatedGraphite,
    val textMuted: Color = TextMutedDark
)

val LocalItachiColors = staticCompositionLocalOf { ItachiExtendedColors() }

private val ItachiDarkScheme = darkColorScheme(
    primary = VermilionCore,
    onPrimary = Color.White,
    primaryContainer = VermilionContainer,
    onPrimaryContainer = VermilionBright,
    secondary = SteelCyan,
    onSecondary = Color(0xFF041A29),
    secondaryContainer = SteelCyanContainer,
    onSecondaryContainer = Color(0xFFB5E0FF),
    tertiary = AmberSignal,
    onTertiary = Color(0xFF231600),
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = Color(0xFFFFD89B),
    background = ObsidianCanvas,
    onBackground = TextPrimaryDark,
    surface = CarbonSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ElevatedGraphite,
    onSurfaceVariant = TextSecondaryDark,
    outline = HairlineDark,
    outlineVariant = GraphiteVariant,
    error = VermilionBright,
    onError = Color.White,
    errorContainer = VermilionContainer,
    onErrorContainer = Color(0xFFFFB4AB)
)

private val ItachiLightScheme = lightColorScheme(
    primary = VermilionLightPrimary,
    onPrimary = Color.White,
    primaryContainer = VermilionLightContainer,
    onPrimaryContainer = Color(0xFF7D150F),
    secondary = Color(0xFF126E9F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6EEF9),
    onSecondaryContainer = Color(0xFF063752),
    tertiary = Color(0xFFB36F00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFECC9),
    onTertiaryContainer = Color(0xFF563400),
    background = AlabasterCanvas,
    onBackground = TextPrimaryLight,
    surface = WhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = TextSecondaryLight,
    outline = HairlineLight,
    outlineVariant = Color(0xFFC5CDD9),
    error = VermilionLightPrimary,
    onError = Color.White,
    errorContainer = VermilionLightContainer,
    onErrorContainer = Color(0xFF7D150F)
)

private val ItachiShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun ItachiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val scheme = if (darkTheme) ItachiDarkScheme else ItachiLightScheme
    val extended = if (darkTheme) {
        ItachiExtendedColors()
    } else {
        ItachiExtendedColors(
            verified = Color(0xFF158055),
            verifiedContainer = Color(0xFFD8F5E8),
            warning = Color(0xFFB36F00),
            warningContainer = Color(0xFFFFECC9),
            fastPath = Color(0xFF126E9F),
            fastPathContainer = Color(0xFFD6EEF9),
            hairline = HairlineLight,
            surfaceElevated = SoftSlateSurface,
            textMuted = Color(0xFF737C91)
        )
    }
    CompositionLocalProvider(LocalItachiColors provides extended) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ItachiTypography,
            shapes = ItachiShapes,
            content = content
        )
    }
}

object ItachiTokens {
    val colors: ItachiExtendedColors
        @Composable get() = LocalItachiColors.current
}
