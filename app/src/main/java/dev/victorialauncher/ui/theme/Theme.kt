// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.lerp
import dev.victorialauncher.VictoriaApp
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import dev.victorialauncher.data.AppFont

fun AppFont.toFontFamily(): FontFamily = when (this) {
    AppFont.SYSTEM -> FontFamily.Default
    AppFont.SANS_SERIF -> FontFamily.SansSerif
    AppFont.SERIF -> FontFamily.Serif
    AppFont.MONOSPACE -> FontFamily.Monospace
    // Without the file this cannot be resolved here; callers that have it use fontFamilyOf.
    AppFont.CUSTOM -> FontFamily.Default
}

/**
 * The typeface to draw with, including one the user supplied.
 *
 * The file is loaded once per path rather than per text: Typeface.createFromFile parses the
 * whole font, and the app list asks for this on every row. A file that will not parse falls
 * back to the default rather than failing — a font picked months ago may since have gone.
 */
fun fontFamilyOf(font: AppFont, fontFile: String?): FontFamily {
    if (font != AppFont.CUSTOM) return font.toFontFamily()
    val path = fontFile ?: return FontFamily.Default
    return customFontCache.getOrPut(path) {
        runCatching { FontFamily(Typeface.createFromFile(File(path))) }.getOrDefault(FontFamily.Default)
    }
}

private val customFontCache = mutableMapOf<String, FontFamily>()

/** The same choice as a platform typeface, for the views a widget is drawn with. */
fun widgetTypeface(font: AppFont, fontFile: String?): Typeface = when (font) {
    AppFont.SYSTEM -> Typeface.DEFAULT
    AppFont.SANS_SERIF -> Typeface.SANS_SERIF
    AppFont.SERIF -> Typeface.SERIF
    AppFont.MONOSPACE -> Typeface.MONOSPACE
    AppFont.CUSTOM -> fontFile?.let { path ->
        customTypefaceCache.getOrPut(path) {
            runCatching { Typeface.createFromFile(File(path)) }.getOrDefault(Typeface.DEFAULT)
        }
    } ?: Typeface.DEFAULT
}

private val customTypefaceCache = mutableMapOf<String, Typeface>()

internal val ForestAccent = Color(0xFF506D3E)

private fun quickHomeColors(accent: Color, dark: Boolean): androidx.compose.material3.ColorScheme {
    val surface = if (dark) Color(0xFF19241D) else Color(0xFFF4F6EE)
    val ink = if (dark) Color(0xFFE4ECD9) else Color(0xFF1B2A1F)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    // Keep the selected hue legible both as a control and as text on a panel.
    var primary = accent
    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
    val toward = if (dark) Color.White else Color.Black
    while (contrast(primary, surface) < 4.5f) primary = lerp(primary, toward, 0.12f)
    val onPrimary = if (contrast(primary, Color.White) >= contrast(primary, Color.Black)) Color.White else Color.Black
    val container = lerp(surface, accent, if (dark) 0.33f else 0.17f)
    return base.copy(
        primary = primary, onPrimary = onPrimary, primaryContainer = container, onPrimaryContainer = ink,
        secondary = primary, onSecondary = onPrimary, secondaryContainer = container, onSecondaryContainer = ink,
        tertiary = primary, onTertiary = onPrimary, tertiaryContainer = container, onTertiaryContainer = ink,
        background = Color.Transparent, onBackground = ink, surface = surface, onSurface = ink,
        surfaceTint = primary, surfaceVariant = lerp(surface, accent, 0.13f),
        onSurfaceVariant = lerp(ink, surface, 0.18f), outline = lerp(ink, surface, 0.43f),
        outlineVariant = lerp(ink, surface, 0.75f),
    )
}

/**
 * Corners, so a menu is as round as the things it opens over.
 *
 * Material gives a menu its extraSmall shape, which is 4dp — against rows and cards drawn here
 * at 18 to 22dp it read as a different app's menu. Everything the app draws by hand sits in
 * that range, so the scale is set to meet it rather than each menu being told separately.
 */
private val VictoriaShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(20.dp),
)

@Composable
fun VictoriaTheme(
    font: AppFont = AppFont.SYSTEM,
    fontFile: String? = null,
    content: @Composable () -> Unit,
) {
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current
    val prefs = (context.applicationContext as VictoriaApp).prefs
    val accent by prefs.quickHomeAccent.collectAsState(initial = null)
    val colors = androidx.compose.runtime.remember(accent, darkTheme) {
        quickHomeColors(accent?.let { Color(it) } ?: ForestAccent, darkTheme)
    }
    val baseTypography = MaterialTheme.typography
    val fontFamily = fontFamilyOf(font, fontFile)
    val typography = baseTypography.copy(
        bodyLarge = baseTypography.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = baseTypography.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = baseTypography.bodySmall.copy(fontFamily = fontFamily),
        titleLarge = baseTypography.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = baseTypography.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = baseTypography.titleSmall.copy(fontFamily = fontFamily),
        labelLarge = baseTypography.labelLarge.copy(fontFamily = fontFamily),
    )
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = VictoriaShapes,
        content = content,
    )
}

/**
 * The shadow to put behind the launcher's own text, or null for none.
 *
 * Only behind light text: a shadow under dark text on a pale wallpaper muddies the letters
 * instead of separating them. The setting asks for contrast, and this is where it is decided
 * whether a shadow would actually gain any.
 */
@Composable
internal fun launcherTextShadow(enabled: Boolean, textColor: Color, strength: Int = DEFAULT_SHADOW_STRENGTH): Shadow? {
    if (!enabled) return null
    if (textColor.luminance() < 0.5f) return null
    // One number moving darkness and spread together. Five is what it always was, so the
    // default reads exactly as before; either side of it is darker and wider, or lighter and
    // tighter, which is the one thing anyone adjusting it is after.
    val k = strength.coerceIn(SHADOW_STRENGTH_RANGE) / DEFAULT_SHADOW_STRENGTH.toFloat()
    return Shadow(
        color = Color.Black.copy(alpha = (0.55f * k).coerceIn(0.1f, 0.95f)),
        offset = Offset(0f, 1f),
        blurRadius = 4f * k,
    )
}

const val DEFAULT_SHADOW_STRENGTH = 5
val SHADOW_STRENGTH_RANGE = 1..10
