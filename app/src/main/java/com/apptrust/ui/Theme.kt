package com.apptrust.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AppPalette {
    val Good = Color(0xFF1E7D46)
    val Fair = Color(0xFFB7791F)
    val Over = Color(0xFFDD5F13)
    val Worst = Color(0xFFB3261E)
    val Navy = Color(0xFF122A44)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF122A44),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E2F5),
    onPrimaryContainer = Color(0xFF0A1A2E),
    background = Color(0xFFF7F6F2),
    onBackground = Color(0xFF12161C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF12161C),
    surfaceVariant = Color(0xFFEDEBE5),
    onSurfaceVariant = Color(0xFF565D66),
    outline = Color(0xFFC9C5BC),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF0A1A2E),
    primaryContainer = Color(0xFF1E3A5C),
    onPrimaryContainer = Color(0xFFD8E2F5),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE4E4E8),
    surface = Color(0xFF191C21),
    onSurface = Color(0xFFE4E4E8),
    surfaceVariant = Color(0xFF2A2E34),
    onSurfaceVariant = Color(0xFFA8ADB5),
    outline = Color(0xFF4A5058),
    error = Color(0xFFF2B8B5)
)

object AppType {
    val display = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp, letterSpacing = (-0.5).sp)
    val headline = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp, letterSpacing = (-0.3).sp)
    val title = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 24.sp)
    val small = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    val muted = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    val label = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp, letterSpacing = 0.3.sp)
}

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = AppShapes,
        content = content
    )
}
