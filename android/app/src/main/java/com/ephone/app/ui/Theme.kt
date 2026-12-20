package com.ephone.app.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
class IosColors(
    val bg: Color,
    val card: Color,
    val label: Color,
    val secondary: Color,
    val separator: Color,
    val blue: Color,
    val red: Color,
    val dark: Boolean,
)

val lightIos = IosColors(
    bg = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    label = Color(0xFF000000),
    secondary = Color(0xFF8E8E93),
    separator = Color(0xFFC6C6C8),
    blue = Color(0xFF007AFF),
    red = Color(0xFFFF3B30),
    dark = false,
)

val darkIos = IosColors(
    bg = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    label = Color(0xFFFFFFFF),
    secondary = Color(0xFF8E8E93),
    separator = Color(0xFF38383A),
    blue = Color(0xFF0A84FF),
    red = Color(0xFFFF453A),
    dark = true,
)

val LocalIos = staticCompositionLocalOf { lightIos }

object Ios {
    val c: IosColors
        @Composable get() = LocalIos.current
}

// mode: 0 跟随系统, 1 日间, 2 夜间
@Composable
fun EPhoneTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val c = if (dark) darkIos else lightIos
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !dark
            ctrl.isAppearanceLightNavigationBars = !dark
        }
    }
    val scheme = if (dark) {
        darkColorScheme(primary = c.blue, background = c.bg, surface = c.card, onSurface = c.label, onBackground = c.label)
    } else {
        lightColorScheme(primary = c.blue, background = c.bg, surface = c.card, onSurface = c.label, onBackground = c.label)
    }
    CompositionLocalProvider(LocalIos provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
