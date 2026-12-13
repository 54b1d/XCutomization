package com.sabid.xcustomization.ui.theme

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
import com.sabid.xcustomization.BuildConfig

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

// Odd but Elegant Debug Color Palette (Cyberpunk Velvet & Electric Teal/Amber)
private val DebugColorScheme = darkColorScheme(
    primary = DebugPrimary,
    secondary = DebugSecondary,
    tertiary = DebugTertiary,
    background = DebugBackground,
    surface = DebugSurface,
    surfaceVariant = Color(0xFF28133C),
    onSurfaceVariant = Color(0xFFE2D6EE),
    surfaceContainerHigh = DebugSurfaceContainer,
    primaryContainer = DebugPrimaryContainer,
    onPrimaryContainer = DebugOnPrimaryContainer,
    onPrimary = Color(0xFF00201A),
    onSurface = Color(0xFFF3EAFA)
)

@Composable
fun XCutomizationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        BuildConfig.DEBUG -> DebugColorScheme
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
