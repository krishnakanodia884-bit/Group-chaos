package com.groupchaos.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.groupchaos.app.R

val InstrumentSans = FontFamily(
    Font(R.font.instrument_sans_semibold, FontWeight.SemiBold),
    Font(R.font.instrument_sans_bold, FontWeight.Bold)
)

val SourceSans3 = FontFamily(
    Font(R.font.source_sans_3_regular, FontWeight.Normal),
    Font(R.font.source_sans_3_medium, FontWeight.Medium),
    Font(R.font.source_sans_3_semibold, FontWeight.SemiBold)
)

val IbmPlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal)
)

@Immutable
data class GroupChaosExtendedColors(
    val okRail: Color,
    val okContainer: Color,
    val onOkContainer: Color,
    val shiftRail: Color,
    val shiftContainer: Color,
    val onShiftContainer: Color,
    val primaryText: Color,
    val border: Color,
    val borderStrong: Color,
    val surfaceSubtle: Color,
    val headerContainer: Color,
    val cardTint: Color
)

private val LightExtendedColors = GroupChaosExtendedColors(
    okRail = Color(0xFF166534),
    okContainer = Color(0xFFE7F6EC),
    onOkContainer = Color(0xFF14532D),
    shiftRail = Color(0xFFB8560A),
    shiftContainer = Color(0xFFFEF3E2),
    onShiftContainer = Color(0xFF8A3F06),
    primaryText = Color(0xFF1745B5),
    border = Color(0xFFC2D8F7),
    borderStrong = Color(0xFF647B9C),
    surfaceSubtle = Color(0xFFE2EEFF),
    headerContainer = Color(0xFFDCEBFF),
    cardTint = Color(0xFFECF4FF)
)

private val DarkExtendedColors = GroupChaosExtendedColors(
    okRail = Color(0xFF4ADE80),
    okContainer = Color(0xFF0E291A),
    onOkContainer = Color(0xFF86EFAC),
    shiftRail = Color(0xFFF59E0B),
    shiftContainer = Color(0xFF2B1D0E),
    onShiftContainer = Color(0xFFFDBA74),
    primaryText = Color(0xFF82C8FF),
    border = Color(0xFF223754),
    borderStrong = Color(0xFF5D7AA1),
    surfaceSubtle = Color(0xFF142238),
    headerContainer = Color(0xFF0B1424),
    cardTint = Color(0xFF111D30)
)

val LocalGroupChaosColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4E6FF),
    onPrimaryContainer = Color(0xFF0D3885),
    secondary = Color(0xFF0284C7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    background = Color(0xFFEDF4FF),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2EEFF),
    onSurfaceVariant = Color(0xFF43536B),
    outline = Color(0xFF647B9C),
    outlineVariant = Color(0xFFC2D8F7),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF991B1B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F9FF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE2EEFF),
    surfaceContainerHighest = Color(0xFFD4E6FF)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7CC4FF),
    onPrimary = Color(0xFF051024),
    primaryContainer = Color(0xFF17345E),
    onPrimaryContainer = Color(0xFFCBE4FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF041423),
    secondaryContainer = Color(0xFF0E2A47),
    onSecondaryContainer = Color(0xFFBAE6FD),
    background = Color(0xFF04070D),
    onBackground = Color(0xFFEEF4FF),
    surface = Color(0xFF0C1422),
    onSurface = Color(0xFFEEF4FF),
    surfaceVariant = Color(0xFF142238),
    onSurfaceVariant = Color(0xFF99ADC9),
    outline = Color(0xFF5D7AA1),
    outlineVariant = Color(0xFF223754),
    error = Color(0xFFF87171),
    onError = Color(0xFF2B0B0E),
    errorContainer = Color(0xFF321417),
    onErrorContainer = Color(0xFFFCA5A5),
    surfaceContainerLowest = Color(0xFF04070D),
    surfaceContainerLow = Color(0xFF09101C),
    surfaceContainer = Color(0xFF0C1422),
    surfaceContainerHigh = Color(0xFF142238),
    surfaceContainerHighest = Color(0xFF1B2E4B)
)

val GroupChaosTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = InstrumentSans,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.48).sp
    ),
    titleLarge = TextStyle(
        fontFamily = InstrumentSans,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.42).sp
    ),
    titleMedium = TextStyle(
        fontFamily = InstrumentSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.16).sp
    ),
    titleSmall = TextStyle(
        fontFamily = SourceSans3,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = SourceSans3,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = SourceSans3,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = SourceSans3,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = SourceSans3,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = SourceSans3,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = SourceSans3,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    )
)

val GroupChaosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

val CodeTextStyle = TextStyle(
    fontFamily = IbmPlexMono,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp
)

object GroupChaosThemeTokens {
    val colors: GroupChaosExtendedColors
        @Composable get() = LocalGroupChaosColors.current
}

@Composable
fun GroupChaosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val baseSemantic = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val extendedColors = if (useDynamic) {
        baseSemantic.copy(
            primaryText = colorScheme.primary,
            border = colorScheme.outlineVariant,
            borderStrong = colorScheme.outline,
            surfaceSubtle = colorScheme.surfaceVariant,
            headerContainer = colorScheme.surfaceContainerHigh,
            cardTint = colorScheme.surfaceContainerLow
        )
    } else {
        baseSemantic
    }

    CompositionLocalProvider(LocalGroupChaosColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GroupChaosTypography,
            shapes = GroupChaosShapes,
            content = content
        )
    }
}
