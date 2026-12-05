package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.data.AppSettings
import com.example.qvaApp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF0A192F),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = DarkSecondary,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkSecondary,
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF1C1200),
    tertiaryContainer = Color(0xFF4A3410),
    onTertiaryContainer = Color(0xFFFCD34D),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = Color(0xFF23354E)
)

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = AccentCyan,
    onSecondary = Color.White,
    secondaryContainer = AccentCyanContainer,
    onSecondaryContainer = OnAccentCyanContainer,
    tertiary = AccentAmber,
    onTertiary = Color.White,
    tertiaryContainer = AccentAmberContainer,
    onTertiaryContainer = OnAccentAmberContainer,
    background = BackgroundClean,
    onBackground = TextPrimary,
    surface = SurfaceClean,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantClean,
    onSurfaceVariant = TextSecondary,
    outline = BorderSlate,
    outlineVariant = BorderSlate
)

/** Pares fondo/icono para las tarjetas de colores; cambian entre tema claro y oscuro. */
@Immutable
class AccentColors(
    val blueBg: Color, val blueFg: Color,
    val greenBg: Color, val greenFg: Color,
    val purpleBg: Color, val purpleFg: Color,
    val amberBg: Color, val amberFg: Color
)

private val LightAccents = AccentColors(
    blueBg = Color(0xFFEFF6FF), blueFg = Color(0xFF1A365D),
    greenBg = Color(0xFFF0FDF4), greenFg = Color(0xFF2D6A4F),
    purpleBg = Color(0xFFF5F3FF), purpleFg = Color(0xFF6D28D9),
    amberBg = Color(0xFFFEF3C7), amberFg = Color(0xFFB45309)
)

private val DarkAccents = AccentColors(
    blueBg = Color(0xFF1E3A5F), blueFg = Color(0xFFBFDBFE),
    greenBg = Color(0xFF14352A), greenFg = Color(0xFF86EFAC),
    purpleBg = Color(0xFF2E2255), purpleFg = Color(0xFFC4B5FD),
    amberBg = Color(0xFF4A3410), amberFg = Color(0xFFFCD34D)
)

val LocalAccents = staticCompositionLocalOf { LightAccents }

@Composable
fun QvaUtilsTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val mode by context.qvaApp.settings.themeMode.flow.collectAsState()
    val darkTheme = when (mode) {
        AppSettings.THEME_LIGHT -> false
        AppSettings.THEME_DARK -> true
        else -> isSystemInDarkTheme()
    }
    val fontId by context.qvaApp.settings.fontStyle.flow.collectAsState()
    val typography = remember(fontId) { typographyFor(AppFont.fromId(fontId)) }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var c: Context? = view.context
            while (c is ContextWrapper && c !is Activity) c = c.baseContext
            (c as? Activity)?.window?.let { w ->
                val controller = WindowCompat.getInsetsController(w, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(LocalAccents provides if (darkTheme) DarkAccents else LightAccents) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = typography,
            content = content
        )
    }
}
