package com.ihab.goals3d

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

object C {
    val bg = Color(0xFF0B1410)
    val card = Color(0xFF132019)
    val card2 = Color(0xFF1A2B22)
    val line = Color(0xFF26402F)
    val ink = Color(0xFFE8F5EC)
    val soft = Color(0xFF9FB8A8)
    val lime = Color(0xFFA3E635)
    val limeInk = Color(0xFF132006)
    val red = Color(0xFFFF6B57)
    val gold = Color(0xFFF5C542)
    val sky = Color(0xFF7DD3FC)
}

private val scheme = darkColorScheme(
    primary = C.lime, onPrimary = C.limeInk,
    primaryContainer = C.card2, onPrimaryContainer = C.ink,
    secondary = C.gold, onSecondary = C.limeInk,
    background = C.bg, onBackground = C.ink,
    surface = C.card, onSurface = C.ink,
    surfaceVariant = C.card2, onSurfaceVariant = C.soft,
    surfaceContainer = C.card, surfaceContainerHigh = C.card2, surfaceContainerLow = C.card,
    outline = C.line, outlineVariant = C.line,
    error = C.red, onError = Color.White,
    inverseSurface = C.lime, inverseOnSurface = C.limeInk, inversePrimary = C.limeInk
)

private val type = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 26.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 21.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp)
)

@Composable
fun GoalsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = type) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, androidx.compose.material3.LocalContentColor provides C.ink, content = content)
    }
}
