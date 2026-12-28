package com.example.ui.theme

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
    primary = AstraCyan,
    onPrimary = Color(0xFF003549),
    primaryContainer = Color(0xFF004D68),
    onPrimaryContainer = Color(0xFFBDE9FF),
    secondary = AstraViolet,
    onSecondary = Color(0xFF1E215C),
    secondaryContainer = Color(0xFF333878),
    onSecondaryContainer = Color(0xFFE0E0FF),
    tertiary = AstraMagenta,
    onTertiary = Color(0xFF56113A),
    background = DeepSpace,
    onBackground = TextPrimaryDark,
    surface = SpaceSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = SpaceSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = SpaceCardBorder,
    outlineVariant = Color(0xFF1E293B)
)

private val LightColorScheme = lightColorScheme(
    primary = AstraCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC7E7FF),
    onPrimaryContainer = Color(0xFF001E2E),
    secondary = AstraVioletDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E0FF),
    onSecondaryContainer = Color(0xFF0D0C54),
    tertiary = AstraMagenta,
    onTertiary = Color.White,
    background = SpaceLightBg,
    onBackground = TextPrimaryLight,
    surface = SpaceLightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SpaceLightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

@Composable
fun AstraAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Keep distinctive Astra AI brand identity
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
        content = content
    )
}
