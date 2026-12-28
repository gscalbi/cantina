package ar.com.cfbc.cantina.core.designsystem

import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val CantinaColorScheme =
    lightColorScheme(
        primary = Teal,
        onPrimary = Dish,
        primaryContainer = Pale,
        onPrimaryContainer = Ink,
        secondary = Sky,
        onSecondary = Ink,
        tertiary = Good,
        onTertiary = Dish,
        error = Bad,
        onError = Dish,
        errorContainer = BadPale,
        onErrorContainer = Bad,
        background = Dish,
        onBackground = Ink,
        surface = Dish,
        onSurface = Ink,
        surfaceContainerLow = ClothBase,
        surfaceVariant = Control,
        onSurfaceVariant = Muted,
        surfaceContainerHighest = Disabled,
        outline = OutlineBorder,
        outlineVariant = Line,
    )

/** Tema de la app. Solo claro: el diseño elegido no tiene modo oscuro. */
@Composable
fun CantinaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CantinaColorScheme,
        typography = cantinaTypography(),
    ) {
        CompositionLocalProvider(LocalRippleConfiguration provides TouchMarkConfiguration, content = content)
    }
}
