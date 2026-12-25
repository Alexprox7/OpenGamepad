package org.opengamepad.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import org.opengamepad.ui.look.LocalTokens
import org.opengamepad.ui.look.Tokens
import org.opengamepad.ui.look.color

/** Neutral colours for the editors and dialogs, taken from the current theme. */
@Immutable
class Palette(
    /** Screen background. */
    val background: Color,
    /** Cards and panels. */
    val surface: Color,
    /** Controls inside a card (fields, chips, list rows). */
    val surfaceHigh: Color,
    /** Borders and separators. */
    val outline: Color,
    val text: Color,
    val muted: Color,
    val faint: Color,
    /** Navigation rail and bottom bar. */
    val bar: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color,
    val danger: Color,
)

/** Anthracite surfaces, slightly lighter for each level: the wheel over the controller, whatever its theme. */
val DarkPalette = Palette(
    background = Color(0xFF131519),
    surface = Color(0xFF1B1E24),
    surfaceHigh = Color(0xFF252932),
    outline = Color(0xFF2F343E),
    text = Color(0xFFECEEF2),
    muted = Color(0xFF9BA2AF),
    faint = Color(0xFF6E7582),
    bar = Color(0xFF1B1E24),
    accent = Color(0xFF7C9CFF),
    onAccent = Color(0xFF0B1230),
    success = Color(0xFF4ADE80),
    danger = Color(0xFFF87171),
)

private fun Tokens.palette(): Palette {
    val ink = ink.color
    val card = card.color
    // The accent is also written on cards: a pale one, like Poster's yellow, gives way to the ink.
    val (low, high) = listOf(on.color.luminance(), card.luminance()).sorted()
    val readable = (high + .05f) / (low + .05f) >= 3f
    return Palette(
        background = plain.color,
        surface = card,
        surfaceHigh = lerp(card, ink, 0.09f),
        outline = lerp(card, ink, 0.24f),
        text = ink,
        muted = lerp(ink, card, 0.18f),
        faint = lerp(ink, card, 0.28f),
        bar = card,
        accent = if (readable) on.color else ink,
        onAccent = if (readable) onInk.color else card,
        success = if (light) Color(0xFF0B6B37) else Color(0xFF6EE7A0),
        danger = if (light) Color(0xFFB3141E) else Color(0xFFFF9B94),
    )
}

val LocalPalette = staticCompositionLocalOf { DarkPalette }

// Shorthands for the current theme, read where they are drawn.
val Ink: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.text
val Muted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
val Faint: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.faint
val Accent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
val Success: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.success
val Danger: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.danger

@Composable
fun OpenGamepadTheme(tokens: Tokens, content: @Composable () -> Unit) {
    val p = tokens.palette()
    val base = if (tokens.light) lightColorScheme() else darkColorScheme()
    val soft = lerp(p.surface, p.accent, 0.3f)
    val font = tokens.noteFont
    CompositionLocalProvider(LocalPalette provides p, LocalTokens provides tokens) {
        MaterialTheme(
            colorScheme = base.copy(
                primary = p.accent,
                onPrimary = p.onAccent,
                primaryContainer = soft,
                onPrimaryContainer = p.text,
                secondaryContainer = soft,
                onSecondaryContainer = p.text,
                background = p.background,
                onBackground = p.text,
                surface = p.background,
                onSurface = p.text,
                onSurfaceVariant = p.muted,
                surfaceContainerLowest = p.background,
                surfaceContainerLow = p.surface,
                surfaceContainer = p.surface,
                surfaceContainerHigh = p.surface,
                surfaceContainerHighest = p.surfaceHigh,
                outline = p.outline,
                outlineVariant = p.outline,
                error = p.danger,
            ),
            typography = Typography().run {
                copy(
                    bodyLarge = bodyLarge.copy(fontFamily = font), bodyMedium = bodyMedium.copy(fontFamily = font), bodySmall = bodySmall.copy(fontFamily = font),
                    labelLarge = labelLarge.copy(fontFamily = font), labelMedium = labelMedium.copy(fontFamily = font), labelSmall = labelSmall.copy(fontFamily = font),
                    headlineSmall = headlineSmall.copy(fontFamily = tokens.titleFont), titleLarge = titleLarge.copy(fontFamily = tokens.titleFont),
                )
            },
            content = content,
        )
    }
}
