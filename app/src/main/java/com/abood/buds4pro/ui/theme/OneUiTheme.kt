package com.abood.buds4pro.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class OneUiColors(
    val background: Color,
    val cardSurface: Color,
    val cardElevated: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val sectionTitle: Color,
    val accentBlue: Color,
    val headerAccent: Color,
    val switchCheckedTrack: Color,
    val switchUncheckedTrack: Color,
    val switchThumb: Color,
    val activeCircleBg: Color,
    val activeCircleIcon: Color,
    val inactiveCircleBg: Color,
    val inactiveCircleIcon: Color,
    val spotlightTop: Color,
    val isDark: Boolean
)

val DarkOneUiColors = OneUiColors(
    background = Color(0xFF010101),
    cardSurface = Color(0xFF17171A),
    cardElevated = Color(0xFF222227),
    divider = Color(0xFF2B2B30),
    textPrimary = Color(0xFFF6F6F8),
    textSecondary = Color(0xFF9EA2AB),
    sectionTitle = Color(0xFF8C9099),
    accentBlue = Color(0xFF3E91FF),
    headerAccent = Color(0xFFA7CEFF),
    switchCheckedTrack = Color(0xFF3E91FF),
    switchUncheckedTrack = Color(0xFF47484E),
    switchThumb = Color(0xFFFDFDFE),
    activeCircleBg = Color(0xFFF4F5F7),
    activeCircleIcon = Color(0xFF111215),
    inactiveCircleBg = Color(0xFF33343A),
    inactiveCircleIcon = Color(0xFFB3B7C0),
    spotlightTop = Color(0xFF162A30),
    isDark = true
)

val LightOneUiColors = OneUiColors(
    background = Color(0xFFF1F1F3),
    cardSurface = Color(0xFFFCFCFF),
    cardElevated = Color(0xFFECEEF3),
    divider = Color(0xFFE2E4E9),
    textPrimary = Color(0xFF101215),
    textSecondary = Color(0xFF636872),
    sectionTitle = Color(0xFF6B707B),
    accentBlue = Color(0xFF0381FE),
    headerAccent = Color(0xFF0381FE),
    switchCheckedTrack = Color(0xFF0381FE),
    switchUncheckedTrack = Color(0xFFC7C9D1),
    switchThumb = Color(0xFFFFFFFF),
    activeCircleBg = Color(0xFF0381FE),
    activeCircleIcon = Color(0xFFFFFFFF),
    inactiveCircleBg = Color(0xFFE4E6EC),
    inactiveCircleIcon = Color(0xFF5A5F69),
    spotlightTop = Color(0xFFDDE8F0),
    isDark = false
)

val LocalOneUiColors = staticCompositionLocalOf { DarkOneUiColors }

private val OneUiTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun OneUiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val oneUi = if (darkTheme) DarkOneUiColors else LightOneUiColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = oneUi.accentBlue,
            background = oneUi.background,
            surface = oneUi.cardSurface,
            surfaceContainer = oneUi.cardSurface,
            surfaceContainerHigh = oneUi.cardElevated,
            surfaceContainerHighest = oneUi.cardElevated,
            onBackground = oneUi.textPrimary,
            onSurface = oneUi.textPrimary
        )
    } else {
        lightColorScheme(
            primary = oneUi.accentBlue,
            background = oneUi.background,
            surface = oneUi.cardSurface,
            surfaceContainer = oneUi.cardSurface,
            surfaceContainerHigh = oneUi.cardElevated,
            surfaceContainerHighest = oneUi.cardElevated,
            onBackground = oneUi.textPrimary,
            onSurface = oneUi.textPrimary
        )
    }

    CompositionLocalProvider(LocalOneUiColors provides oneUi) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = OneUiTypography,
            content = content
        )
    }
}
