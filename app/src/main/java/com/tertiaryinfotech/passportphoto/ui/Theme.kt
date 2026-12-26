package com.tertiaryinfotech.passportphoto.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * LahLah Ember: warm paper, dark ink, white cards and one ember accent, with a warm dark version
 * (mirrors the iOS Theme).
 */
object Brand {
    /** For fills. The same in light and dark. */
    val Ember = Color(0xFFE8743B)
    /** Text and icons on an ember fill. */
    val OnEmber = Color(0xFF1C1B19)
    val Pass = Color(0xFF2E9E4F)

    /** Ember for text, icons and controls: a deeper shade that stays readable at small sizes. */
    val Accent @Composable get() = MaterialTheme.colorScheme.tertiary
    val Surface @Composable get() = MaterialTheme.colorScheme.surface
    val Hairline @Composable get() = MaterialTheme.colorScheme.outlineVariant
    val Warning @Composable get() = MaterialTheme.colorScheme.tertiary
    val Fail @Composable get() = MaterialTheme.colorScheme.error

    val CardShape = RoundedCornerShape(16.dp)
    val ButtonShape = RoundedCornerShape(14.dp)
}

private val Ink = Color(0xFF1C1B19)
private val Paper = Color(0xFFF3F1EB)

private val LightColors = lightColorScheme(
    primary = Brand.Ember,
    onPrimary = Brand.OnEmber,
    primaryContainer = Color(0xFFFBE3D7),
    onPrimaryContainer = Ink,
    secondary = Color(0xFFB24A18),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE3D7),
    onSecondaryContainer = Color(0xFF8A3510),
    tertiary = Color(0xFFB24A18),
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFECE9E0),
    onSurfaceVariant = Color(0xFF6B6961),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF9F4),
    surfaceContainer = Color(0xFFFBF9F4),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFECE9E0),
    outline = Color(0xFF9A968B),
    outlineVariant = Color(0xFFE4E0D6),
    error = Color(0xFFC62828),
)

private val DarkColors = darkColorScheme(
    primary = Brand.Ember,
    onPrimary = Brand.OnEmber,
    primaryContainer = Color(0xFF5A3420),
    onPrimaryContainer = Paper,
    secondary = Color(0xFFF2935F),
    onSecondary = Ink,
    secondaryContainer = Color(0xFF5A3420),
    onSecondaryContainer = Color(0xFFFFD9C6),
    tertiary = Color(0xFFF2935F),
    onTertiary = Ink,
    background = Ink,
    onBackground = Paper,
    surface = Color(0xFF2D2B28),
    onSurface = Paper,
    surfaceVariant = Color(0xFF3A3834),
    onSurfaceVariant = Color(0xFFB3AFA5),
    surfaceContainerLowest = Ink,
    surfaceContainerLow = Color(0xFF24231F),
    surfaceContainer = Color(0xFF24231F),
    surfaceContainerHigh = Color(0xFF2D2B28),
    surfaceContainerHighest = Color(0xFF3A3834),
    outline = Color(0xFF7D7A71),
    outlineVariant = Color(0xFF45423D),
    error = Color(0xFFFF8A80),
)

@Composable
fun PassportPhotoTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
