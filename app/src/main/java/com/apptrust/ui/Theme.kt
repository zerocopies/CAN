package com.apptrust.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AppPalette {
    val Ink = Color(0xFF12161C)
    val InkSoft = Color(0xFF565D66)
    val Paper = Color(0xFFF7F6F2)
    val Card = Color(0xFFFFFFFF)
    val Navy = Color(0xFF122A44)
    val Track = Color(0xFFE7E4DD)
    val Good = Color(0xFF1E7D46)
    val Fair = Color(0xFFB7791F)
    val Over = Color(0xFFDD5F13)
    val Worst = Color(0xFFB3261E)
}

object AppType {
    val display = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp, letterSpacing = (-0.5).sp)
    val headline = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp, letterSpacing = (-0.3).sp)
    val title = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 24.sp)
    val small = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    val muted = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = AppPalette.InkSoft)
    val label = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp, letterSpacing = 0.3.sp)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = AppPalette.Navy,
            onPrimary = Color.White,
            background = AppPalette.Paper,
            onBackground = AppPalette.Ink,
            surface = AppPalette.Card,
            onSurface = AppPalette.Ink,
            surfaceVariant = Color(0xFFEDEBE5),
            onSurfaceVariant = AppPalette.InkSoft,
            error = AppPalette.Worst
        ),
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp)
        ),
        content = content
    )
}
