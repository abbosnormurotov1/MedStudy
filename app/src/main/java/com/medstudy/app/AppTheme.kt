package com.medstudy.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

@Composable
fun MedStudyTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "DARK" -> true; "LIGHT" -> false; else -> isSystemInDarkTheme() }
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF6ED9CB), onPrimary = Color(0xFF003730),
        primaryContainer = Color(0xFF164E48), onPrimaryContainer = Color(0xFFB4F4E9),
        secondary = Color(0xFFB5CCC6), secondaryContainer = Color(0xFF264C4B), onSecondaryContainer = Color(0xFFBCF0E4),
        tertiaryContainer = Color(0xFF574A25), onTertiaryContainer = Color(0xFFF8E7B5),
        surfaceDim = Color(0xFF0C1821), surfaceBright = Color(0xFF263B45), surfaceContainer = Color(0xFF192D36), surfaceContainerHigh = Color(0xFF223640), surfaceContainerLowest = Color(0xFF0C1821), outline = Color(0xFF849E9D), onBackground = Color(0xFFE0EEEB), onSecondary = Color(0xFF153C37), tertiary = Color(0xFFE5CF91), onTertiary = Color(0xFF3B2F09), surfaceTint = Color(0xFF6ED9CB), surfaceContainerHighest = Color(0xFF2A3C46), surfaceVariant = Color(0xFF31434C), outlineVariant = Color(0xFF314A56), background = Color(0xFF0C1821),
        surface = Color(0xFF14232D), surfaceContainerLow = Color(0xFF1A2C36),
        onSurface = Color(0xFFE0EEEB), onSurfaceVariant = Color(0xFFAECCC6)
    ) else lightColorScheme(
        primary = Color(0xFF08776E), onPrimary = Color.White,
        primaryContainer = Color(0xFFD8F3EB), onPrimaryContainer = Color(0xFF064E43),
        secondary = Color(0xFF527973), secondaryContainer = Color(0xFFDDEFE9), onSecondaryContainer = Color(0xFF123B43),
        tertiaryContainer = Color(0xFFF3E8B9), onTertiaryContainer = Color(0xFF574B1A),
        surfaceDim = Color(0xFFDFE8E7), surfaceBright = Color.White, surfaceContainer = Color(0xFFEDF3F1), surfaceContainerHigh = Color(0xFFE7EFEC), surfaceContainerLowest = Color.White, onBackground = Color(0xFF16323C), onSecondary = Color.White, tertiary = Color(0xFF75602E), onTertiary = Color.White, surfaceTint = Color(0xFF08776E), surfaceContainerHighest = Color(0xFFE3ECEE), surfaceVariant = Color(0xFFE5ECEE), outline = Color(0xFF738B90), background = Color(0xFFF3F6F8), surface = Color.White,
        surfaceContainerLow = Color.White, onSurface = Color(0xFF16323C),
        onSurfaceVariant = Color(0xFF5C706A), outlineVariant = Color(0xFFDFE9E5)
    )
    MaterialTheme(colorScheme = colors, shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
        large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp)), typography = Typography(
        headlineLarge = androidx.compose.ui.text.TextStyle(fontSize = 32.sp, lineHeight = 39.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        headlineMedium = androidx.compose.ui.text.TextStyle(fontSize = 28.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold),
        titleLarge = androidx.compose.ui.text.TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
        bodyMedium = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
        bodySmall = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
        titleSmall = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        labelLarge = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = androidx.compose.ui.text.TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        labelSmall = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
    ), content = content)
}
