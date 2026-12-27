package com.starboyzind.metaforgepro.ui.theme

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starboyzind.metaforgepro.security.StudioThemeMode

data class StudioTokens(
    val bgDeep: Color,
    val surfacePanel: Color,
    val surfaceElevated: Color,
    val borderHairline: Color,
    val accentCyan: Color,
    val accentAmber: Color,
    val signalEmerald: Color,
    val signalCrimson: Color,
    val textPrimary: Color,
    val textMuted: Color
)

val AmoledTokens = StudioTokens(
    bgDeep = Color(0xFF050608),
    surfacePanel = Color(0xFF0D1017),
    surfaceElevated = Color(0xFF151B26),
    borderHairline = Color(0xFF222B3A),
    accentCyan = Color(0xFF00E5FF),
    accentAmber = Color(0xFFFFB300),
    signalEmerald = Color(0xFF10B981),
    signalCrimson = Color(0xFFFF4D6A),
    textPrimary = Color(0xFFF3F6FA),
    textMuted = Color(0xFF8A95A8)
)

val CrispLightTokens = StudioTokens(
    bgDeep = Color(0xFFF5F7FA),
    surfacePanel = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEDF1F7),
    borderHairline = Color(0xFFD5DCE6),
    accentCyan = Color(0xFF0077B6),
    accentAmber = Color(0xFFD97706),
    signalEmerald = Color(0xFF059669),
    signalCrimson = Color(0xFFDC2626),
    textPrimary = Color(0xFF0F172A),
    textMuted = Color(0xFF64748B)
)

val LocalStudioTokens = staticCompositionLocalOf { AmoledTokens }

private val AmoledColorScheme = darkColorScheme(
    primary = AmoledTokens.accentCyan,
    onPrimary = Color(0xFF031016),
    secondary = AmoledTokens.accentAmber,
    onSecondary = Color(0xFF1A1000),
    tertiary = AmoledTokens.signalEmerald,
    background = AmoledTokens.bgDeep,
    onBackground = AmoledTokens.textPrimary,
    surface = AmoledTokens.surfacePanel,
    onSurface = AmoledTokens.textPrimary,
    surfaceVariant = AmoledTokens.surfaceElevated,
    onSurfaceVariant = AmoledTokens.textMuted,
    outline = AmoledTokens.borderHairline,
    error = AmoledTokens.signalCrimson
)

private val CrispLightColorScheme = lightColorScheme(
    primary = CrispLightTokens.accentCyan,
    onPrimary = Color.White,
    secondary = CrispLightTokens.accentAmber,
    onSecondary = Color.White,
    tertiary = CrispLightTokens.signalEmerald,
    background = CrispLightTokens.bgDeep,
    onBackground = CrispLightTokens.textPrimary,
    surface = CrispLightTokens.surfacePanel,
    onSurface = CrispLightTokens.textPrimary,
    surfaceVariant = CrispLightTokens.surfaceElevated,
    onSurfaceVariant = CrispLightTokens.textMuted,
    outline = CrispLightTokens.borderHairline,
    error = CrispLightTokens.signalCrimson
)

private val StudioTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp
    )
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun MetaForgeStudioTheme(
    mode: StudioThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val colorScheme = when (mode) {
        StudioThemeMode.AMOLED -> AmoledColorScheme
        StudioThemeMode.LIGHT -> CrispLightColorScheme
        StudioThemeMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (systemDark) AmoledColorScheme else CrispLightColorScheme
            }
        }
    }

    val tokens = when (mode) {
        StudioThemeMode.AMOLED -> AmoledTokens
        StudioThemeMode.LIGHT -> CrispLightTokens
        StudioThemeMode.DYNAMIC -> if (systemDark) {
            AmoledTokens.copy(
                accentCyan = colorScheme.primary,
                accentAmber = colorScheme.secondary
            )
        } else {
            CrispLightTokens.copy(
                accentCyan = colorScheme.primary,
                accentAmber = colorScheme.secondary
            )
        }
    }

    CompositionLocalProvider(LocalStudioTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudioTypography,
            shapes = StudioShapes,
            content = content
        )
    }
}
