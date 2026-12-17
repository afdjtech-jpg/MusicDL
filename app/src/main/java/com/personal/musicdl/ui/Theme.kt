package com.personal.musicdl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Paleta con modo noche (AMOLED, acento malva) y modo día (claro, malva oscuro) + brasas del dragón.
 * [dark] lo fija MusicTheme; al cambiar se recompone toda la UI.
 */
object Pal {
    var dark: Boolean = true
    private fun c(night: Long, day: Long) = Color(if (dark) night else day)

    val Black get() = c(0xFF000000, 0xFFFAF7FA)          // fondo
    val Surface get() = c(0xFF0D0C0F, 0xFFFFFFFF)
    val Card get() = c(0xFF18161B, 0xFFF1EBF0)
    val CardHi get() = c(0xFF221F26, 0xFFE7DEE6)
    val MiniBg get() = c(0xFF1B181E, 0xFFEFE6EE)
    val Outline get() = c(0xFF3A353E, 0xFFD5CBD4)
    val Mauve get() = c(0xFFC9A3C4, 0xFF7E5579)
    val MauveDeep get() = c(0xFF8C6A88, 0xFF8C5F86)
    val MauveDark get() = c(0xFF4A3A48, 0xFFEBD3E6)
    val OnMauve get() = c(0xFFF6DDF1, 0xFF3A1F36)
    val Text get() = c(0xFFF2ECF1, 0xFF1D1A1D)
    val TextDim get() = c(0xFFA79FA6, 0xFF6E646C)
    val Good get() = c(0xFF8FD19E, 0xFF2E7D45)
    fun tint(i: Int) = when (i % 4) {
        0 -> c(0xFF2A2A2E, 0xFFECECF0)
        1 -> c(0xFF1E2B22, 0xFFE2F0E5)
        2 -> c(0xFF2E1D20, 0xFFF6E1E4)
        else -> c(0xFF1C2333, 0xFFE1E7F5)
    }
    val Ember1 = Color(0xFFFFB347)
    val Ember2 = Color(0xFFFF4F6D)
    val Ember3 = Color(0xFFA45CFF)
    val Fire = Brush.linearGradient(listOf(Ember1, Ember2, Ember3))
    val FireH = Brush.horizontalGradient(listOf(Ember1, Ember2, Ember3))
    val Playing get() = Brush.horizontalGradient(listOf(c(0xFF5B4358, 0xFFE9D2E5), Color(0x00000000)))
}

private fun scheme(dark: Boolean) = if (dark) darkColorScheme(
    primary = Pal.Mauve, onPrimary = Color(0xFF2A1C28),
    primaryContainer = Pal.MauveDark, onPrimaryContainer = Pal.OnMauve,
    secondary = Pal.Ember2, secondaryContainer = Pal.CardHi, onSecondaryContainer = Pal.Text,
    background = Pal.Black, onBackground = Pal.Text, surface = Pal.Black, onSurface = Pal.Text,
    surfaceVariant = Pal.Card, onSurfaceVariant = Pal.TextDim,
    surfaceContainer = Pal.Card, surfaceContainerHigh = Pal.CardHi, surfaceContainerHighest = Color(0xFF2A262E),
    surfaceContainerLow = Pal.Surface, outline = Pal.Outline, outlineVariant = Color(0xFF2A262E),
) else lightColorScheme(
    primary = Pal.Mauve, onPrimary = Color.White,
    primaryContainer = Pal.MauveDark, onPrimaryContainer = Pal.OnMauve,
    secondary = Pal.Ember2, secondaryContainer = Pal.CardHi, onSecondaryContainer = Pal.Text,
    background = Pal.Black, onBackground = Pal.Text, surface = Pal.Black, onSurface = Pal.Text,
    surfaceVariant = Pal.Card, onSurfaceVariant = Pal.TextDim,
    surfaceContainer = Pal.Card, surfaceContainerHigh = Pal.CardHi, surfaceContainerHighest = Color(0xFFDDD2DB),
    surfaceContainerLow = Pal.Surface, outline = Pal.Outline, outlineVariant = Color(0xFFE3DAE2),
)

private val base = Typography()
private fun TextStyle.b(w: FontWeight = FontWeight.Bold) = copy(fontWeight = w)

private val typography = Typography(
    displaySmall = base.displaySmall.b(FontWeight.ExtraBold),
    headlineLarge = base.headlineLarge.b(FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.b(FontWeight.ExtraBold),
    headlineSmall = base.headlineSmall.b(FontWeight.ExtraBold),
    titleLarge = base.titleLarge.b(),
    titleMedium = base.titleMedium.b(),
    titleSmall = base.titleSmall.b(),
    bodyLarge = base.bodyLarge.b(FontWeight.SemiBold),
    bodyMedium = base.bodyMedium.b(FontWeight.SemiBold),
    bodySmall = base.bodySmall.b(FontWeight.Medium).copy(fontSize = 12.5.sp),
    labelLarge = base.labelLarge.b(),
    labelMedium = base.labelMedium.b(),
    labelSmall = base.labelSmall.b(),
)

@Composable
fun MusicTheme(dark: Boolean, content: @Composable () -> Unit) {
    Pal.dark = dark
    key(dark) {
        MaterialTheme(colorScheme = scheme(dark), typography = typography, content = content)
    }
}
