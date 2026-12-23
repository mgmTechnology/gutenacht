package de.gutenacht.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import de.gutenacht.data.model.AppTheme

/** Farbschema und Verlauf eines Themes. Farbwerte außer "Nacht" stammen aus chronofolio. */
data class Palette(val dark: Boolean, val top: Color, val scheme: ColorScheme)

private fun palette(
    dark: Boolean,
    top: Long,
    background: Long,
    surface: Long,
    onSurface: Long,
    muted: Long,
    primary: Long,
    onPrimary: Long,
    container: Long,
    onContainer: Long,
    outline: Long,
    border: Long,
): Palette {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return Palette(
        dark,
        Color(top),
        base.copy(
            primary = Color(primary),
            onPrimary = Color(onPrimary),
            secondaryContainer = Color(container),
            onSecondaryContainer = Color(onContainer),
            background = Color(background),
            onBackground = Color(onSurface),
            surface = Color(surface),
            onSurface = Color(onSurface),
            onSurfaceVariant = Color(muted),
            surfaceContainerHigh = Color(surface),
            surfaceContainerHighest = Color(background),
            outline = Color(outline),
            outlineVariant = Color(border),
        ),
    )
}

fun paletteFor(theme: AppTheme): Palette = when (theme) {
    AppTheme.NIGHT -> palette(
        dark = true, top = 0xFF2A4365, background = 0xFF0F1E36, surface = 0xFF1C355E, onSurface = 0xFFFFFFFF,
        muted = 0xFFB0C4DE, primary = 0xFF00D2D3, onPrimary = 0xFF0F1E36, container = 0xFF13709A, onContainer = 0xFFFFFFFF,
        outline = 0xFF3DA9F5, border = 0xFF2F5288,
    )
    AppTheme.MIDNIGHT -> palette(
        dark = true, top = 0xFF161C2E, background = 0xFF161C2E, surface = 0xFF222A42, onSurface = 0xFFE3E5EC,
        muted = 0xFFB9C0D0, primary = 0xFFF2B84B, onPrimary = 0xFF2A2004, container = 0xFF2E3A5C, onContainer = 0xFFDDE4F8,
        outline = 0xFF8A8D99, border = 0xFF333A4E,
    )
    AppTheme.IVORY -> palette(
        dark = false, top = 0xFFFAF6EC, background = 0xFFFAF6EC, surface = 0xFFF2ECDD, onSurface = 0xFF221F19,
        muted = 0xFF54503F, primary = 0xFF8A5B12, onPrimary = 0xFFFFFFFF, container = 0xFFEFE6CE, onContainer = 0xFF4A4430,
        outline = 0xFF7C7669, border = 0xFFDDD6C6,
    )
    AppTheme.BRITISH_RACING -> palette(
        dark = true, top = 0xFF0A1712, background = 0xFF0A1712, surface = 0xFF142A22, onSurface = 0xFFECE7DA,
        muted = 0xFFB3C4B8, primary = 0xFFC79E52, onPrimary = 0xFF0A1712, container = 0xFF1E332B, onContainer = 0xFFECE7DA,
        outline = 0xFF62796D, border = 0xFF2C4238,
    )
    AppTheme.STEEL_ICE -> palette(
        dark = false, top = 0xFFE8ECEE, background = 0xFFE8ECEE, surface = 0xFFF5F7F7, onSurface = 0xFF172126,
        muted = 0xFF59686F, primary = 0xFF28647A, onPrimary = 0xFFECF1F3, container = 0xFFCED7DA, onContainer = 0xFF172126,
        outline = 0xFFAEBBC0, border = 0xFFD3DBDE,
    )
    AppTheme.CRIMSON_HERITAGE -> palette(
        dark = true, top = 0xFF3D110F, background = 0xFF3D110F, surface = 0xFF4D1614, onSurface = 0xFFF7EDE8,
        muted = 0xFFDEBCBA, primary = 0xFFF97371, onPrimary = 0xFF2A0403, container = 0xFF632927, onContainer = 0xFFF7EDE8,
        outline = 0xFFAE736F, border = 0xFF70302E,
    )
    AppTheme.ARCTIC_BLUE -> palette(
        dark = true, top = 0xFF071319, background = 0xFF071319, surface = 0xFF0E212B, onSurface = 0xFFD3E4EC,
        muted = 0xFF9FBAC8, primary = 0xFF45B0D9, onPrimary = 0xFF04121A, container = 0xFF1B3140, onContainer = 0xFFD3E4EC,
        outline = 0xFF52717F, border = 0xFF274150,
    )
}

/** "Große Schrift": zusätzlich zur System-Schriftgröße um 20 % vergrößern. */
@Composable
fun GuteNachtTheme(textLarge: Boolean, theme: AppTheme, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val scaled = Density(density.density, density.fontScale * if (textLarge) 1.2f else 1f)
    CompositionLocalProvider(LocalDensity provides scaled) {
        MaterialTheme(colorScheme = paletteFor(theme).scheme, content = content)
    }
}
