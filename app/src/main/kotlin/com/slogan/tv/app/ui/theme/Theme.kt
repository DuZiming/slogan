package com.slogan.tv.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// spec §5.1: 纯黑底、Netflix 红主按钮、白主字/浅灰辅字
val SloganBlack = Color(0xFF000000)
val SloganRed = Color(0xFFE50914)
val SloganWhite = Color(0xFFFFFFFF)
val SloganGray = Color(0xFFB3B3B3)
val SloganDarkGray = Color(0xFF333333)
val SloganFocusGlow = Color(0x66E50914)

private val SloganColorScheme = darkColorScheme(
    primary = SloganRed,
    onPrimary = SloganWhite,
    background = SloganBlack,
    onBackground = SloganWhite,
    surface = SloganBlack,
    onSurface = SloganWhite,
    secondary = SloganGray,
    onSecondary = SloganBlack,
)

@Composable
fun SloganTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SloganColorScheme,
        content = content,
    )
}
