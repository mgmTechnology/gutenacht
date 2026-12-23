package de.gutenacht.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

val Navy = Color(0xFF0F1E36)
val NavyTop = Color(0xFF2A4365)
val CardBlue = Color(0xFF1C355E)
val CardBorder = Color(0xFF2F5288)
val Cyan = Color(0xFF00D2D3)
val PillBorder = Color(0xFF3DA9F5)
val Secondary = Color(0xFFB0C4DE)

private val scheme = darkColorScheme(
    primary = Cyan,
    onPrimary = Navy,
    secondaryContainer = Color(0xFF13709A),
    onSecondaryContainer = Color.White,
    background = Navy,
    onBackground = Color.White,
    surface = CardBlue,
    onSurface = Color.White,
    onSurfaceVariant = Secondary,
    surfaceContainerHigh = CardBlue,
    surfaceContainerHighest = Navy,
    outline = PillBorder,
)

/** AA-Schalter: zusätzlich zur System-Schriftgröße um 20 % vergrößern. */
@Composable
fun GuteNachtTheme(textLarge: Boolean, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scaled = Density(density.density, density.fontScale * if (textLarge) 1.2f else 1f)
    CompositionLocalProvider(LocalDensity provides scaled) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
