package os.selenite.shell.ui.theme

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
import os.selenite.core.memory.ThemeMode
import os.selenite.core.safety.SafetyZone

@Immutable
data class SeleniteZoneColors(
    val greenBg: Color,
    val greenFg: Color,
    val greenBorder: Color,
    val yellowBg: Color,
    val yellowFg: Color,
    val yellowBorder: Color,
    val redBg: Color,
    val redFg: Color,
    val redBorder: Color,
    val crystalSurface: Color,
    val crystalBorder: Color,
    val subtleCard: Color,
)

private val LightZoneColors = SeleniteZoneColors(
    greenBg = Color(0xFFE6F6EE),
    greenFg = Color(0xFF0E6E47),
    greenBorder = Color(0xFFA7DFC2),
    yellowBg = Color(0xFFFFF4DE),
    yellowFg = Color(0xFF945B00),
    yellowBorder = Color(0xFFF3D28E),
    redBg = Color(0xFFFDEBEB),
    redFg = Color(0xFFA62626),
    redBorder = Color(0xFFF2B6B6),
    crystalSurface = Color(0xFFF1F3FC),
    crystalBorder = Color(0xFFC8D0F4),
    subtleCard = Color(0xFFFFFFFF),
)

private val DarkZoneColors = SeleniteZoneColors(
    greenBg = Color(0xFF123026),
    greenFg = Color(0xFF6FE0AC),
    greenBorder = Color(0xFF215B44),
    yellowBg = Color(0xFF332711),
    yellowFg = Color(0xFFF6C66A),
    yellowBorder = Color(0xFF5D461C),
    redBg = Color(0xFF351618),
    redFg = Color(0xFFF68B8B),
    redBorder = Color(0xFF63282C),
    crystalSurface = Color(0xFF1D2238),
    crystalBorder = Color(0xFF3A4478),
    subtleCard = Color(0xFF151926),
)

val LocalSeleniteZoneColors = staticCompositionLocalOf { LightZoneColors }

private val SeleniteLightScheme = lightColorScheme(
    primary = Color(0xFF4F56B8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE5E8FA),
    onPrimaryContainer = Color(0xFF22276E),
    secondary = Color(0xFF5F6887),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF181D2A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181D2A),
    surfaceVariant = Color(0xFFECEFF6),
    onSurfaceVariant = Color(0xFF596279),
    outline = Color(0xFFD5DAE8),
    outlineVariant = Color(0xFFE5E8F2),
    error = Color(0xFFC63636),
)

private val SeleniteDarkScheme = darkColorScheme(
    primary = Color(0xFF9AA3FF),
    onPrimary = Color(0xFF171C4B),
    primaryContainer = Color(0xFF2A316B),
    onPrimaryContainer = Color(0xFFE4E7FF),
    secondary = Color(0xFFA8B0CC),
    onSecondary = Color(0xFF1D2233),
    background = Color(0xFF0E111B),
    onBackground = Color(0xFFEEF1F8),
    surface = Color(0xFF151926),
    onSurface = Color(0xFFEEF1F8),
    surfaceVariant = Color(0xFF1F2436),
    onSurfaceVariant = Color(0xFFA5AEC6),
    outline = Color(0xFF323952),
    outlineVariant = Color(0xFF242A3E),
    error = Color(0xFFF28B8B),
)

@Composable
fun SeleniteTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) SeleniteDarkScheme else SeleniteLightScheme
    val zoneColors = if (dark) DarkZoneColors else LightZoneColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalSeleniteZoneColors provides zoneColors) {
        MaterialTheme(
            colorScheme = colors,
            content = content,
        )
    }
}

@Composable
fun zoneStyle(zone: SafetyZone): Triple<Color, Color, Color> {
    val z = LocalSeleniteZoneColors.current
    return when (zone) {
        SafetyZone.GREEN -> Triple(z.greenBg, z.greenFg, z.greenBorder)
        SafetyZone.YELLOW -> Triple(z.yellowBg, z.yellowFg, z.yellowBorder)
        SafetyZone.RED -> Triple(z.redBg, z.redFg, z.redBorder)
    }
}
