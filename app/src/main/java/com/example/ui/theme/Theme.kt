package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val GalleryDarkScheme = darkColorScheme(
    primary = IrisPrimary,
    onPrimary = Color(0xFF0A1026),
    primaryContainer = IrisContainerDark,
    onPrimaryContainer = IrisOnContainerDark,
    secondary = RoseAccent,
    onSecondary = Color.White,
    secondaryContainer = RoseContainerDark,
    onSecondaryContainer = Color(0xFFFFD6DF),
    tertiary = EmeraldSuccess,
    onTertiary = Color(0xFF052B1E),
    background = ObsidianBackground,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceVariant,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    surfaceContainerHighest = Color(0xFF282D3B),
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF202430),
    error = CoralError,
    onError = Color(0xFF2D0608),
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFFD4D2)
)

private val GalleryLightScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = CobaltOnContainerLight,
    secondary = RoseAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE4EB),
    onSecondaryContainer = Color(0xFF5D1229),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = StudioBackground,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = StudioTextSecondary,
    surfaceContainerLowest = StudioSurface,
    surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = StudioSurfaceVariant,
    surfaceContainerHigh = StudioSurfaceElevated,
    surfaceContainerHighest = Color(0xFFD9DEEC),
    outline = StudioOutline,
    outlineVariant = Color(0xFFE5E9F3),
    error = CoralErrorLight,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF7A271A)
)

val GalleryShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyGalleryTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) GalleryDarkScheme else GalleryLightScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = GalleryTypography,
        shapes = GalleryShapes,
        content = content
    )
}
