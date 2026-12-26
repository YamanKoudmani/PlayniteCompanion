package dev.knour.playnitecompanion.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = BrandIndigoLight,
    onPrimary = Color(0xFF23137F),
    primaryContainer = Color(0xFF4334B8),
    onPrimaryContainer = Color(0xFFE5E0FF),
    secondary = BrandTealLight,
    onSecondary = Color(0xFF00363A),
    secondaryContainer = Color(0xFF005058),
    onSecondaryContainer = Color(0xFFA8F4F8),
    tertiary = BrandBlueLight,
    onTertiary = Color(0xFF002F61),
    tertiaryContainer = Color(0xFF194CA8),
    onTertiaryContainer = Color(0xFFD7E6FF),
    background = Color(0xFF121318),
    onBackground = Color(0xFFE4E2E8),
    surface = Color(0xFF121318),
    onSurface = Color(0xFFE4E2E8),
    surfaceVariant = Color(0xFF2C2D36),
    onSurfaceVariant = Color(0xFFC7C5D0),
    outlineVariant = Color(0xFF45464F),
)

private val LightColorScheme = lightColorScheme(
    primary = BrandIndigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DEFF),
    onPrimaryContainer = Color(0xFF1A0B6B),
    secondary = Color(0xFF007E87),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB8F1F5),
    onSecondaryContainer = Color(0xFF002022),
    tertiary = Color(0xFF2D6FE0),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD7E6FF),
    onTertiaryContainer = Color(0xFF001A41),
    surfaceVariant = Color(0xFFE6E2EC),
    onSurfaceVariant = Color(0xFF48454F),
    outlineVariant = Color(0xFFC9C5D0),
)

@Composable
fun PlayniteCompanionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic wallpaper colors are opt-in so the Playnite Companion brand palette stays consistent.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}